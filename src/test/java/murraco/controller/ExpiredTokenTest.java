package murraco.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/** A negative lifetime issues tokens that are already expired. */
@SpringBootTest(properties = {
    "security.jwt.token.expire-length=-1000",
    "spring.datasource.url=jdbc:h2:mem:expired_token_test;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
class ExpiredTokenTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test
  void me_withExpiredToken_returns401WithBearerChallenge() throws Exception {
    String body = mockMvc.perform(post("/users/signin")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"admin\",\"password\":\"admin123456\"}"))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
    String expired = objectMapper.readTree(body).get("accessToken").asString();

    mockMvc.perform(get("/users/me")
            .header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized())
        .andExpect(status().reason("Expired or invalid JWT token"))
        .andExpect(header().string("WWW-Authenticate", "Bearer"));
  }

}
