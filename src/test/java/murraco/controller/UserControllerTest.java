package murraco.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerTest {

  private static final String ADMIN_USER = "admin";
  private static final String ADMIN_PASSWORD = "admin123456";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private ApplicationContext context;

  /** Signs in and returns the token pair as {accessToken, refreshToken, ...}. */
  private JsonNode signin() throws Exception {
    String body = mockMvc.perform(post("/users/signin")
            .contentType(MediaType.APPLICATION_JSON)
            .content(credentials(ADMIN_USER, ADMIN_PASSWORD)))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
    return objectMapper.readTree(body);
  }

  private static String credentials(String username, String password) {
    return "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
  }

  private String refreshBody(String refreshToken) throws Exception {
    return objectMapper.writeValueAsString(java.util.Map.of("refreshToken", refreshToken));
  }

  @Test
  void openSessionInView_isOff() {
    assertFalse(context.containsBean("openEntityManagerInViewInterceptor"));
  }

  @Test
  void devProfile_registersH2Console() {
    assertTrue(context.containsBean("h2Console"));
  }

  @Test
  void apiDocs_arePublicAsJsonAndYaml() throws Exception {
    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.info.title").value("JSON Web Token Authentication API"));

    mockMvc.perform(get("/v3/api-docs.yaml"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("title: JSON Web Token Authentication API")));
  }

  @Test
  void signin_withValidCredentials_returnsTokenPair() throws Exception {
    JsonNode tokens = signin();
    assertTrue(tokens.get("accessToken").asString().length() > 20, "Expected a JWT access token");
    assertTrue(tokens.get("refreshToken").asString().length() > 20, "Expected a refresh token");
    assertTrue(tokens.get("expiresIn").asLong() > 0, "Expected a positive access token lifetime");
  }

  @Test
  void signin_withBadCredentials_returns422() throws Exception {
    mockMvc.perform(post("/users/signin")
            .contentType(MediaType.APPLICATION_JSON)
            .content(credentials(ADMIN_USER, "wrong-password")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(status().reason("Invalid username/password supplied"));
  }

  @Test
  void signin_withoutBody_returns400() throws Exception {
    mockMvc.perform(post("/users/signin")
            .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest())
        .andExpect(status().reason("Malformed request body"));
  }

  @Test
  void signin_withBlankPassword_returns400() throws Exception {
    mockMvc.perform(post("/users/signin")
            .contentType(MediaType.APPLICATION_JSON)
            .content(credentials(ADMIN_USER, "")))
        .andExpect(status().isBadRequest())
        .andExpect(status().reason("password: must not be blank"));
  }

  @Test
  void signin_withCredentialsInTheQueryString_isNotAccepted() throws Exception {
    mockMvc.perform(post("/users/signin")
            .queryParam("username", ADMIN_USER)
            .queryParam("password", ADMIN_PASSWORD))
        .andExpect(status().isBadRequest());
  }

  @Test
  void me_withWrongMethod_returns405() throws Exception {
    String accessToken = signin().get("accessToken").asString();

    mockMvc.perform(put("/users/me")
            .header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isMethodNotAllowed());
  }

  @Test
  void signup_withMalformedBody_returns400() throws Exception {
    mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":"))
        .andExpect(status().isBadRequest())
        .andExpect(status().reason("Malformed request body"));
  }

  @Test
  void unknownPath_returns404() throws Exception {
    String accessToken = signin().get("accessToken").asString();

    mockMvc.perform(get("/no-such-endpoint")
            .header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isNotFound());
  }

  @Test
  void me_withoutToken_returns401WithBearerChallenge() throws Exception {
    mockMvc.perform(get("/users/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(status().reason("Authentication required"))
        .andExpect(header().string("WWW-Authenticate", "Bearer"));
  }

  @Test
  void me_withValidToken_returnsUserData() throws Exception {
    String accessToken = signin().get("accessToken").asString();

    mockMvc.perform(get("/users/me")
            .header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value(ADMIN_USER))
        .andExpect(jsonPath("$.email").value("admin@email.com"))
        .andExpect(jsonPath("$.appUserRoles").isArray());
  }

  @Test
  void refresh_withValidRefreshToken_returnsNewPair() throws Exception {
    JsonNode tokens = signin();
    String refreshToken = tokens.get("refreshToken").asString();

    String body = mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();

    JsonNode refreshed = objectMapper.readTree(body);
    assertTrue(refreshed.get("accessToken").asString().length() > 20, "Expected a new access token");
    assertNotEquals(refreshToken, refreshed.get("refreshToken").asString(), "Refresh token should rotate");

    // The new access token must actually work.
    mockMvc.perform(get("/users/me")
            .header("Authorization", "Bearer " + refreshed.get("accessToken").asString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value(ADMIN_USER));
  }

  @Test
  void refresh_worksWithoutAccessToken() throws Exception {
    // The whole point of a refresh token: it works when the access token is expired or bogus.
    String refreshToken = signin().get("refreshToken").asString();

    mockMvc.perform(post("/users/refresh")
            .header("Authorization", "Bearer expired-and-invalid")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isOk());
  }

  @Test
  void refresh_reusingRotatedToken_returns401() throws Exception {
    String refreshToken = signin().get("refreshToken").asString();

    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isOk());

    // Second use of the same token is a reuse attempt and must be rejected.
    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_afterReuseDetection_revokesRemainingTokens() throws Exception {
    String refreshToken = signin().get("refreshToken").asString();

    String body = mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
    String rotated = objectMapper.readTree(body).get("refreshToken").asString();

    // Replaying the consumed token signals theft, which invalidates the whole family.
    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isUnauthorized());

    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(rotated)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_withUnknownToken_returns401() throws Exception {
    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody("not-a-real-refresh-token")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_withBlankToken_returns400() throws Exception {
    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody("")))
        .andExpect(status().isBadRequest());
  }

  @Test
  void logout_revokesRefreshToken() throws Exception {
    String refreshToken = signin().get("refreshToken").asString();

    mockMvc.perform(post("/users/logout")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isNoContent());

    mockMvc.perform(post("/users/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void logout_withUnknownToken_isIdempotent() throws Exception {
    mockMvc.perform(post("/users/logout")
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody("never-issued")))
        .andExpect(status().isNoContent());
  }

  @Test
  void signup_returnsTokenPair() throws Exception {
    String body = """
        {"username":"newuser","email":"newuser@example.com","password":"password12"}
        """;
    String response = mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();

    JsonNode tokens = objectMapper.readTree(response);
    assertTrue(tokens.get("accessToken").asString().length() > 20, "Expected a JWT access token");
    assertTrue(tokens.get("refreshToken").asString().length() > 20, "Expected a refresh token");
  }

  @Test
  void signup_duplicateUsername_returns422() throws Exception {
    String body = """
        {"username":"admin","email":"other@example.com","password":"password12"}
        """;
    mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isUnprocessableContent());
  }

  @Test
  void signup_duplicateEmail_returns422() throws Exception {
    String body = """
        {"username":"other","email":"admin@email.com","password":"password12"}
        """;
    mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isUnprocessableContent())
        .andExpect(status().reason("Email is already in use"));
  }

  @Test
  void signup_ignoresRolesInTheRequest() throws Exception {
    String body = """
        {"username":"mallory","email":"mallory@example.com","password":"password12","appUserRoles":["ROLE_ADMIN"]}
        """;
    String response = mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
    String accessToken = objectMapper.readTree(response).get("accessToken").asString();

    mockMvc.perform(get("/users/me")
            .header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.appUserRoles", contains("ROLE_CLIENT")));

    mockMvc.perform(get("/users/admin")
            .header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void signup_withGetAndWithoutToken_returns401WithBearerChallenge() throws Exception {
    mockMvc.perform(get("/users/signup"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Bearer"));
  }

  @Test
  void signup_withDeleteAndWithoutToken_returns401WithBearerChallenge() throws Exception {
    mockMvc.perform(delete("/users/signup"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Bearer"));
  }

  @Test
  void signin_withGetAndClientToken_returns403() throws Exception {
    String body = """
        {"username":"plainclient","email":"plainclient@example.com","password":"password12"}
        """;
    String response = mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
    String clientToken = objectMapper.readTree(response).get("accessToken").asString();

    // GET /users/signin is GET /users/{username}, which is admin only
    mockMvc.perform(get("/users/signin")
            .header("Authorization", "Bearer " + clientToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void signin_withGetAndAdminToken_returns404() throws Exception {
    String adminToken = signin().get("accessToken").asString();

    mockMvc.perform(get("/users/signin")
            .header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isNotFound())
        .andExpect(status().reason("The user doesn't exist"));
  }

  @Test
  void delete_unknownUser_returns404() throws Exception {
    String admin = signin().get("accessToken").asString();

    mockMvc.perform(delete("/users/nobody")
            .header("Authorization", "Bearer " + admin))
        .andExpect(status().isNotFound())
        .andExpect(status().reason("The user doesn't exist"));
  }

  @Test
  void me_withTokenOfDeletedUser_returns401() throws Exception {
    String body = """
        {"username":"goner","email":"goner@example.com","password":"password12"}
        """;
    String response = mockMvc.perform(post("/users/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
    String goner = objectMapper.readTree(response).get("accessToken").asString();
    String admin = signin().get("accessToken").asString();

    mockMvc.perform(delete("/users/goner")
            .header("Authorization", "Bearer " + admin))
        .andExpect(status().isOk());

    mockMvc.perform(get("/users/me")
            .header("Authorization", "Bearer " + goner))
        .andExpect(status().isUnauthorized())
        .andExpect(status().reason("Expired or invalid JWT token"))
        .andExpect(header().string("WWW-Authenticate", "Bearer"));
  }

  @Test
  void me_withMalformedToken_returns401WithBearerChallenge() throws Exception {
    mockMvc.perform(get("/users/me")
            .header("Authorization", "Bearer not-a-valid-jwt"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Bearer"));
  }
}
