package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
class SecurityConfig {

  /** The body types that an HTML form can send to another site with no CORS preflight. */
  private static final List<MediaType> FORM_TYPES =
      List.of(
          MediaType.APPLICATION_FORM_URLENCODED,
          MediaType.MULTIPART_FORM_DATA,
          MediaType.TEXT_PLAIN);

  @Bean
  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        .csrf(csrf ->
            csrf.csrfTokenRepository(new CookieCsrfTokenRepository())
                .ignoringRequestMatchers(csrfExemption()))
        .authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
    return http.build();
  }

  /**
   * A request needs no CSRF token when a browser cannot forge it for a logged-in user: it carries
   * no authentication cookie, and it is not a POST that an HTML form can send. Without a cookie, a
   * forged form POST can still act for nobody, for example register an account, so it keeps the
   * token.
   */
  static RequestMatcher csrfExemption() {
    return request -> !Credentials.hasAuthCookie(request) && !isFormPost(request);
  }

  private static boolean isFormPost(HttpServletRequest request) {
    if (!HttpMethod.POST.matches(request.getMethod())) {
      return false;
    }
    String contentType = request.getContentType();
    if (contentType == null) {
      return true;
    }
    try {
      MediaType type = MediaType.parseMediaType(contentType);
      return FORM_TYPES.stream().anyMatch(form -> form.equalsTypeAndSubtype(type));
    } catch (InvalidMediaTypeException e) {
      return true;
    }
  }
}
