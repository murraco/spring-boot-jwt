package murraco.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Error bodies and headers on a real server: MockMvc skips the error dispatch that renders them. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.url=jdbc:h2:mem:error_response_test;DB_CLOSE_DELAY=-1")
class ErrorResponseTest {

  private final HttpClient client = HttpClient.newHttpClient();

  @LocalServerPort
  private int port;

  @Autowired
  private ObjectMapper objectMapper;

  private HttpRequest.Builder request(String path) {
    return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
  }

  private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
    return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  /** Sends the request and returns the JSON error body after checking its status. */
  private JsonNode error(HttpRequest.Builder request, int expectedStatus) throws Exception {
    return error(send(request), expectedStatus);
  }

  private JsonNode error(HttpResponse<String> response, int expectedStatus) throws Exception {
    assertEquals(expectedStatus, response.statusCode(), response.body());
    assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
        "Expected a JSON error body");
    JsonNode body = objectMapper.readTree(response.body());
    assertEquals(expectedStatus, body.get("status").asInt());
    return body;
  }

  private HttpRequest.Builder signin(String username, String password) {
    return request("/users/signin")
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(
            "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
  }

  private String accessToken(String username, String password) throws Exception {
    HttpResponse<String> response = send(signin(username, password));
    return objectMapper.readTree(response.body()).get("accessToken").asString();
  }

  @Test
  void invalidBody_returns400WithMessage() throws Exception {
    JsonNode body = error(request("/users/signup")
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(
            "{\"username\":\"shortpass\",\"email\":\"shortpass@example.com\",\"password\":\"short\"}")), 400);
    assertEquals("password: Minimum password length: 8 characters", body.get("message").asString());
  }

  @Test
  void invalidToken_returns401WithBearerChallenge() throws Exception {
    HttpResponse<String> response = send(request("/users/me").header("Authorization", "Bearer not-a-valid-jwt"));
    JsonNode body = error(response, 401);
    assertEquals("Expired or invalid JWT token", body.get("message").asString());
    assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(null));
  }

  @Test
  void missingToken_returns401WithBearerChallenge() throws Exception {
    HttpResponse<String> response = send(request("/users/me"));
    JsonNode body = error(response, 401);
    assertEquals("Authentication required", body.get("message").asString());
    assertEquals("/users/me", body.get("path").asString());
    assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(null));
  }

  @Test
  void clientOnAdminEndpoint_returns403WithoutChallenge() throws Exception {
    String token = accessToken("client", "client123456");
    HttpResponse<String> response = send(request("/users/admin").header("Authorization", "Bearer " + token));
    JsonNode body = error(response, 403);
    assertEquals("Access denied", body.get("message").asString());
    assertTrue(response.headers().firstValue("WWW-Authenticate").isEmpty(), "A 403 names no scheme");
  }

  @Test
  void unknownUser_returns404WithMessage() throws Exception {
    String token = accessToken("admin", "admin123456");
    JsonNode body = error(request("/users/nobody").header("Authorization", "Bearer " + token), 404);
    assertEquals("The user doesn't exist", body.get("message").asString());
  }

  @Test
  void badCredentials_return422WithMessage() throws Exception {
    JsonNode body = error(signin("admin", "wrong-password"), 422);
    assertEquals("Invalid username/password supplied", body.get("message").asString());
    assertEquals("/users/signin", body.get("path").asString());
  }

}
