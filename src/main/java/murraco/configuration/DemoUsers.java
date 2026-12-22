package murraco.configuration;

import java.util.ArrayList;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import murraco.model.AppUser;
import murraco.model.AppUserRole;
import murraco.repository.UserRepository;
import murraco.service.UserService;

/** Creates the demo users of the dev profile on startup, unless they already exist. */
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DemoUsers implements CommandLineRunner {

  private final UserService userService;
  private final UserRepository userRepository;

  @Override
  public void run(String... args) {
    create("admin", "admin123456", "admin@email.com", AppUserRole.ROLE_ADMIN);
    create("client", "client123456", "client@email.com", AppUserRole.ROLE_CLIENT);
  }

  private void create(String username, String password, String email, AppUserRole role) {
    if (userRepository.existsByUsername(username)) {
      return;
    }
    AppUser user = new AppUser();
    user.setUsername(username);
    user.setPassword(password);
    user.setEmail(email);
    user.setAppUserRoles(new ArrayList<>(List.of(role)));
    userService.register(user);
  }

}
