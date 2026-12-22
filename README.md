# Spring Boot JWT

Spring Boot authentication service with short-lived JWT access tokens and rotating refresh tokens

[![CI](https://github.com/murraco/spring-boot-jwt/actions/workflows/ci.yml/badge.svg)](https://github.com/murraco/spring-boot-jwt/actions/workflows/ci.yml)

A small REST API that signs users in and protects endpoints with [JSON Web Tokens](https://jwt.io/introduction). Signing in returns a signed access token that expires after 5 minutes by default and an opaque refresh token that is stored hashed on the server, so it can be revoked. Every refresh consumes the old token and issues a new one.

## Features

- Sign in and sign up return an access token and a refresh token.
- Refresh tokens are random, stored as SHA-256 hashes, single-use and revocable.
- Reuse of a consumed refresh token revokes all of the user's refresh tokens.
- Role-based access with `ROLE_ADMIN` and `ROLE_CLIENT`; sign up always creates a `ROLE_CLIENT` account.
- Every error has its own status code and, for API clients, a JSON body.
- Swagger UI through SpringDoc OpenAPI.
- Runs on an in-memory H2 database out of the box.

## Stack

Java 17, Spring Boot 4.1, Spring Security 7, Spring Data JPA with Hibernate 7, JJWT 0.13, SpringDoc OpenAPI 3.1, H2 and Maven. Exact versions are in [`pom.xml`](pom.xml).

## Architecture

The access token is verified by signature and expiry and is never stored; the user and roles are then read from the database, so a deleted user or a changed role takes effect at once. The refresh token is an opaque random string that is looked up in the database whenever it is used, which is what makes it revocable.

```mermaid
sequenceDiagram
  participant C as Client
  participant A as API
  participant D as Database

  C->>A: POST /users/signin with username and password
  A->>D: store hash of a new refresh token
  A-->>C: access token and refresh token

  C->>A: GET /users/me with Bearer access token
  A-->>C: user data

  C->>A: POST /users/refresh with refresh token
  A->>D: revoke the old hash, store a new one
  A-->>C: new access token and refresh token
```

Only `POST` requests to `/users/signin`, `/users/signup`, `/users/refresh` and `/users/logout` are public and skip the JWT filter, so a client can refresh while it still sends an expired `Authorization` header. Every other `/users` request needs a valid access token, and the admin-only endpoints also need `ROLE_ADMIN`. Swagger UI and the OpenAPI document are public; the H2 console is public in the `dev` profile and does not exist in any other. If a refresh token that was already consumed is presented again, all refresh tokens of that user are revoked.

## File structure

```text
spring-boot-jwt/
├── .github/              # CI workflow and Dependabot
├── .mvn/wrapper/         # Maven wrapper settings
├── src/main/java/murraco/
│   ├── configuration/    # OpenAPI setup, demo users (dev only)
│   ├── controller/       # REST endpoints under /users
│   ├── dto/              # request and response objects
│   ├── exception/        # error handling and JSON error bodies
│   ├── model/            # JPA entities and roles
│   ├── repository/       # Spring Data repositories
│   ├── security/         # JWT filter, token provider, security config, secret check
│   ├── service/          # user and refresh token logic
│   └── JwtAuthServiceApp.java
├── src/main/resources/   # application.yml, application-dev.yml, META-INF/spring.factories
├── src/test/             # five test classes
├── .gitignore
├── Dockerfile
├── LICENSE
├── mvnw, mvnw.cmd        # Maven wrapper
└── pom.xml
```

## Quick start

Requirements: JDK 17 or later.

```bash
git clone https://github.com/murraco/spring-boot-jwt.git
cd spring-boot-jwt
./mvnw spring-boot:run
```

Or with Docker, where the image runs as a non-root user:

```bash
docker build -t spring-boot-jwt .
docker run -p 8080:8080 spring-boot-jwt
```

The API listens on `http://localhost:8080` and Swagger UI is at `http://localhost:8080/swagger-ui.html`; under Authorize, paste the access token without the `Bearer` prefix. In the default `dev` profile, two users are created on startup: `admin` / `admin123456` and `client` / `client123456`.

Sign in, then call a protected endpoint:

```bash
curl -X POST http://localhost:8080/users/signin \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123456"}'
curl http://localhost:8080/users/me -H 'Authorization: Bearer <ACCESS_TOKEN>'
```

The sign-in response has `accessToken`, `refreshToken`, `tokenType` and `expiresIn` (seconds). When the access token expires, send the refresh token to get a new pair. The one you send stops working, so keep the new one:

```bash
curl -X POST http://localhost:8080/users/refresh \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"<REFRESH_TOKEN>"}'
```

`POST /users/logout` with the same body revokes a refresh token and returns `204`.

For API clients, errors carry `timestamp`, `status`, `error`, `message` and `path` in a JSON body (a browser that asks for HTML gets Spring Boot's error page): `400` for invalid input, `401` for a missing, invalid or expired access token (with `WWW-Authenticate: Bearer`) or an invalid refresh token, `403` for a role that is not enough, `404` for an unknown user and `422` for wrong credentials or a username or email already in use. Under `./mvnw spring-boot:run`, Spring Boot DevTools also adds a stack trace.

> [!WARNING]
> The `dev` profile is active by default, also in Docker. It uses a publicly known signing key, creates the two demo users and enables the H2 console at `/h2-console`. Any other profile has none of these and refuses to start without `JWT_SECRET`; see Configuration.

## Configuration

Defaults are in [`application.yml`](src/main/resources/application.yml) and [`application-dev.yml`](src/main/resources/application-dev.yml).

| Environment variable | Default | Purpose |
|---|---|---|
| `JWT_SECRET` | none; required outside `dev` | Secret the access-token signing key is derived from, at least 32 bytes; `dev` falls back to `secret-key` only when the variable is not set |
| `JWT_EXPIRE_MS` | `300000` (5 minutes) | Access token lifetime in milliseconds |
| `JWT_REFRESH_EXPIRE_MS` | `604800000` (7 days) | Refresh token lifetime in milliseconds |
| `SPRING_PROFILES_ACTIVE` | `dev` | Any other value turns the dev settings off |

Outside development, pick another profile and set a long random secret:

```bash
./mvnw -B package -DskipTests
SPRING_PROFILES_ACTIVE=prod JWT_SECRET="$(openssl rand -base64 48)" java -jar target/jwt-auth-service-1.0.0.jar
```

The application stops at startup with a failure report that names the variable when `JWT_SECRET` is set but blank, in every profile, and outside `dev` also when it is missing or shorter than 32 bytes. With Docker, pass the same two variables with `-e`.

The port (`8080`), the in-memory H2 datasource and `ddl-auto: create-drop` are set in `application-dev.yml`; without a datasource, other profiles start an in-memory H2 database too. For another database, set Boot's `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`. Outside `dev`, Hibernate creates the tables on its own only in an in-memory database, so also set `SPRING_JPA_HIBERNATE_DDL_AUTO=update` or create the tables yourself. The MySQL driver is on the runtime classpath and `application-dev.yml` has a commented MySQL URL as a starting point, but the tests and CI use H2 only.

## Testing

```bash
./mvnw test
```

47 tests in five classes: `UserControllerTest` runs `MockMvc` against the full application (sign in, sign up, `/users/me`, admin endpoints, token rotation, reuse detection, logout, the OpenAPI document); `ErrorResponseTest` checks the status code, headers and JSON body of each error on a real server; `ExpiredTokenTest` checks that an expired access token gets a `401`; `NonDevProfileTest` checks that other profiles have no demo users and no H2 console; `SigningSecretTest` checks that the start fails outside dev when the secret is missing, blank or shorter than 32 bytes, and prints Boot's failure report on purpose. CI runs `./mvnw -B test` on JDK 17 and 25 for every push and pull request to `main`.

## Contribution

- Report issues
- Open a pull request with improvements
- Spread the word

## License

Released under the [MIT License](LICENSE).

## Support

Questions or problems? [Open an issue](https://github.com/murraco/spring-boot-jwt/issues).
