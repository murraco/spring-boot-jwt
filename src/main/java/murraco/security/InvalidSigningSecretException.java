package murraco.security;

/** Thrown on startup when the signing secret cannot be used; its text becomes Boot's failure report. */
public class InvalidSigningSecretException extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  /** The key is a SHA-256 digest of the secret, so it is always 32 bytes; a shorter secret is only easier to guess. */
  static final int MIN_BYTES = 32;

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
        "Set the JWT_SECRET environment variable to a random value of at least " + MIN_BYTES
            + " bytes, or run with the dev profile.");
  }

  public static InvalidSigningSecretException blank() {
    return new InvalidSigningSecretException(
        "JWT_SECRET is set but empty or blank.",
        "Set JWT_SECRET to a random value of at least " + MIN_BYTES + " bytes. Only the dev profile falls back "
            + "to a built-in secret, and only when the variable is not set at all.");
  }

  public static InvalidSigningSecretException tooShort(int bytes) {
    return new InvalidSigningSecretException(
        "The JWT signing secret is " + bytes + " bytes long, and at least " + MIN_BYTES + " bytes are required.",
        "Set JWT_SECRET to a random value of at least " + MIN_BYTES
            + " bytes, for example the output of 'openssl rand -base64 48'.");
  }

  public String getDescription() {
    return description;
  }

  public String getAction() {
    return action;
  }

}
