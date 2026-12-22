package murraco;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.test.web.servlet.MockMvc;

import murraco.repository.UserRepository;

@SpringBootTest(properties = {"spring.profiles.active=prod", "JWT_SECRET=a-test-secret-for-the-prod-profile"})
@AutoConfigureMockMvc
class NonDevProfileTest {

  @Autowired
  private Environment environment;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private MockMvc mockMvc;

  @Test
  void devProfile_isNotActive() {
    assertFalse(environment.acceptsProfiles(Profiles.of("dev")));
  }

  @Test
  void demoUsers_areNotCreated() throws Exception {
    assertEquals(0, userRepository.count());

    mockMvc.perform(post("/users/signin")
            .param("username", "admin")
            .param("password", "admin123456"))
        .andExpect(status().isUnprocessableContent());
  }

}
