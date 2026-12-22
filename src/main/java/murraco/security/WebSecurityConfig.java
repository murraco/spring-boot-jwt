package murraco.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class WebSecurityConfig {

  private final JwtTokenProvider jwtTokenProvider;

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http,
      @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled) throws Exception {
    http.csrf(csrf -> csrf.disable());
    http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    http.authorizeHttpRequests(auth -> {
      // Errors are sent with sendError and rendered by Boot's /error endpoint in an ERROR dispatch;
      // blocking that dispatch turns every error into an empty 403.
      auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
      // POST only: a GET or DELETE on these paths would otherwise reach the admin-only /users/{username}.
      auth.requestMatchers(HttpMethod.POST, "/users/signin", "/users/signup", "/users/refresh", "/users/logout").permitAll();
      auth.requestMatchers("/v3/api-docs.yaml", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
      if (h2ConsoleEnabled) {
        auth.requestMatchers("/h2-console/**").permitAll();
      }
      auth.anyRequest().authenticated();
    });
    // A request without a valid token is a 401 that names the scheme; 403 is only for a role that is not enough.
    http.exceptionHandling(ex -> ex
        .authenticationEntryPoint((request, response, authException) -> {
          response.setHeader(HttpHeaders.WWW_AUTHENTICATE, JwtTokenFilter.CHALLENGE);
          response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Authentication required");
        })
        .accessDeniedHandler((request, response, accessDeniedException) ->
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied")));
    http.addFilterBefore(new JwtTokenFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class);
    if (h2ConsoleEnabled) {
      // The H2 console renders its pages in frames.
      http.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
    }
    return http.build();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
    return authConfig.getAuthenticationManager();
  }

}
