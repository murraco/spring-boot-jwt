package murraco;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.StandardEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class SigningSecretTest {

  private static final String ANY_PORT = "--server.port=0";
  private static final String BLANK_SECRET = "JWT_SECRET is set but empty or blank";
  private static final String SECRET_ADVICE = "Set JWT_SECRET to a random value of at least 32 bytes";

  @Test
  void startup_outsideDevWithoutSecret_fails(CapturedOutput output) {
    SpringApplication app = new SpringApplication(JwtAuthServiceApp.class);
    // A JWT_SECRET set on the machine running the tests would otherwise count as configured.
    ApplicationContextInitializer<ConfigurableApplicationContext> withoutMachineEnvironment = context -> context
        .getEnvironment().getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
    app.addInitializers(withoutMachineEnvironment);

    assertStartupFails(app, output, "the dev profile is not active",
        "Set the JWT_SECRET environment variable to a random value of at least 32 bytes",
        "--spring.profiles.active=prod", ANY_PORT);
  }

  @Test
  void startup_outsideDevWithBlankSecret_fails(CapturedOutput output) {
    // Command-line arguments outrank the environment, so a JWT_SECRET set on the machine does not leak in.
    assertStartupFails(new SpringApplication(JwtAuthServiceApp.class), output, BLANK_SECRET, SECRET_ADVICE,
        "--spring.profiles.active=prod", "--JWT_SECRET=", ANY_PORT);
  }

  @Test
  void startup_inDevWithBlankSecret_fails(CapturedOutput output) {
    assertStartupFails(new SpringApplication(JwtAuthServiceApp.class), output, BLANK_SECRET, SECRET_ADVICE,
        "--spring.profiles.active=dev", "--JWT_SECRET=", ANY_PORT);
  }

  @Test
  void startup_outsideDevWithShortSecret_fails(CapturedOutput output) {
    assertStartupFails(new SpringApplication(JwtAuthServiceApp.class), output, "is 31 bytes long", SECRET_ADVICE,
        "--spring.profiles.active=prod", "--JWT_SECRET=" + "a".repeat(31), ANY_PORT);
  }

  @Test
  void startup_outsideDevCountsTheSecretInBytes() {
    // Sixteen two-byte characters (\u00e9) are 32 bytes.
    try (ConfigurableApplicationContext context = new SpringApplication(JwtAuthServiceApp.class).run(
        "--spring.profiles.active=prod", "--JWT_SECRET=" + "\u00e9".repeat(16), ANY_PORT)) {
      assertTrue(context.isRunning());
    }
  }

  private static void assertStartupFails(SpringApplication app, CapturedOutput output, String expectedCause,
      String expectedFix, String... args) {
    Throwable error = assertThrows(Throwable.class, () -> app.run(args));

    Throwable cause = error;
    while (cause.getCause() != null) {
      cause = cause.getCause();
    }
    assertTrue(cause instanceof IllegalStateException, "Unexpected failure: " + cause);
    assertTrue(cause.getMessage().contains("JWT_SECRET"), cause.getMessage());

    // Boot's failure summary names the cause and the fix; the stack trace is only logged at debug level.
    assertTrue(output.getOut().contains("APPLICATION FAILED TO START"), "Expected Boot's failure summary");
    assertTrue(output.getOut().contains(expectedCause), "Expected the cause in the summary");
    assertTrue(output.getOut().contains(expectedFix), "Expected the fix in the summary");
    assertFalse(output.getOut().contains("Application run failed"), "Expected no stack trace");
  }

}
