package murraco.security;

/** Thrown on startup when the signing secret cannot be used; its text becomes Boot's failure report. */
public class InvalidSigningSecretException extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  private final String description;
  private final String action;

  private InvalidSigningSecretException(String description, String action) {
    super(description + " " + action);
    this.description = description;
    this.action = action;
  }

  public static InvalidSigningSecretException missing() {
    return new InvalidSigningSecretException(
        "No JWT signing secret is configured, and the dev profile is not active.",
        "Set the JWT_SECRET environment variable to a long random value, or run with the dev profile.");
  }

  public static InvalidSigningSecretException blank() {
    return new InvalidSigningSecretException(
        "JWT_SECRET is set but empty or blank.",
        "Set JWT_SECRET to a long random value. Only the dev profile falls back to a built-in secret, "
            + "and only when the variable is not set at all.");
  }

  public String getDescription() {
    return description;
  }

  public String getAction() {
    return action;
  }

}
