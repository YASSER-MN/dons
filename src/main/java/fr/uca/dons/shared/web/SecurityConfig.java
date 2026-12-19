package fr.uca.dons.shared.web;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.RememberMeAuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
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
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  AuthenticationManager authenticationManager(
      UserDetailsService accounts, PasswordEncoder encoder, @Value("${dons.auth.key}") String key) {
    DaoAuthenticationProvider byPassword = new DaoAuthenticationProvider(accounts);
    // The form login and HTTP Basic both reach this provider: one place for the bcrypt bound.
    byPassword.setPasswordEncoder(new BoundedPasswordEncoder(encoder));
    return new ProviderManager(byPassword, new RememberMeAuthenticationProvider(key));
  }

  @Bean
  AuthCookieServices authCookie(
      @Value("${dons.auth.key}") String key, UserDetailsService accounts) {
    return new AuthCookieServices(key, accounts);
  }

  /** One repository for the filter and for the login and logout handlers that rotate the token. */
  @Bean
  CsrfTokenRepository csrfTokens() {
    CookieCsrfTokenRepository tokens = new CookieCsrfTokenRepository();
    tokens.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
    return tokens;
  }

  /**
   * The firewall would refuse a method with 400, before the filter that writes the security
   * headers. {@link UnknownMethodFilter} holds the list of the methods; the firewall keeps its
   * other checks.
   */
  @Bean
  HttpFirewall firewall() {
    StrictHttpFirewall firewall = new StrictHttpFirewall();
    firewall.setUnsafeAllowAnyHttpMethod(true);
    return firewall;
  }

  @Bean
  SecurityFilterChain filterChain(
      HttpSecurity http,
      AuthenticationManager authentication,
      AuthCookieServices authCookie,
      CsrfTokenRepository csrfTokens,
      SecurityErrors errors)
      throws Exception {
    http.authenticationManager(authentication)
        .httpBasic(basic -> basic.authenticationEntryPoint(errors))
        .rememberMe(remembered -> remembered.rememberMeServices(authCookie))
        // The logout is a resource of the contract: the default filter would answer in its place.
        .logout(logout -> logout.disable())
        // The CSRF filter takes its access-denied handler from this block.
        .exceptionHandling(
            refusals -> refusals.authenticationEntryPoint(errors).accessDeniedHandler(errors))
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        .csrf(csrf -> requireCsrfTokens(csrf, csrfTokens))
        .headers(SecurityConfig::writeSecurityHeaders)
        // Not a bean: Spring Boot would register it a second time, outside this chain.
        .addFilterBefore(new UnknownMethodFilter(), CsrfFilter.class)
        .authorizeHttpRequests(SecurityConfig::authorize);
    return http.build();
  }

  private static void requireCsrfTokens(
      CsrfConfigurer<HttpSecurity> csrf, CsrfTokenRepository csrfTokens) {
    csrf.csrfTokenRepository(csrfTokens)
        .ignoringRequestMatchers(csrfExemption())
        // The default strategy replaces the token at each authentication. With no
        // session, the cookie authenticates each request: the token of an open form
        // would die at the next request. The login handler replaces the token itself.
        .sessionAuthenticationStrategy((user, request, response) -> {});
  }

  private static void writeSecurityHeaders(HeadersConfigurer<HttpSecurity> headers) {
    // Strict-Transport-Security belongs to the proxy that ends TLS, not to this server.
    headers
        .httpStrictTransportSecurity(hsts -> hsts.disable())
        .frameOptions(frame -> frame.deny())
        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
        .contentSecurityPolicy(policy ->
            policy.policyDirectives(
                "default-src 'self'; img-src 'self' data:; object-src 'none';"
                    + " base-uri 'none'; form-action 'self'; frame-ancestors 'none'"))
        .permissionsPolicyHeader(
            policy -> policy.policy("geolocation=(), camera=(), microphone=()"));
  }

  private static void authorize(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    // The error dispatch of the server carries the status of an answer that is
    // already decided. A rule that refused it would replace that status.
    requests
        .dispatcherTypeMatchers(DispatcherType.ERROR)
        .permitAll()
        // A rule names its method: another method reaches Spring MVC and answers 405.
        .requestMatchers(HttpMethod.GET, "/me")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/me")
        .authenticated();
    authorizeTheListings(requests);
    authorizeTheFavorites(requests);
    authorizeTheSearches(requests);
    authorizeTheNotifications(requests);
    authorizeTheLotCollections(requests);
    authorizeEachLot(requests);
    authorizeTheConversations(requests);
    requests.anyRequest().permitAll();
  }

  private static void authorizeTheConversations(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    requests
        .requestMatchers(HttpMethod.POST, "/conversations", "/conversations/form")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/conversations/*")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/conversations/*")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/conversations/*/messages", "/conversations/*/messages/*")
        .authenticated()
        .requestMatchers(
            HttpMethod.HEAD, "/conversations/*/messages", "/conversations/*/messages/*")
        .authenticated()
        .requestMatchers(
            HttpMethod.POST, "/conversations/*/messages", "/conversations/*/messages/form")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/users/*/conversations")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/conversations")
        .authenticated();
  }

  private static void authorizeTheLotCollections(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    requests
        .requestMatchers(HttpMethod.GET, "/users/*/lots")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/lots")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/users/*/lots")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/users/*/lots/form")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/lots/form")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/users/*/lots/form")
        .authenticated();
  }

  private static void authorizeEachLot(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    requests
        .requestMatchers(HttpMethod.GET, "/lots/*")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/lots/*")
        .authenticated()
        .requestMatchers(HttpMethod.DELETE, "/lots/*")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/lots/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/lots/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/lots/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/lots/*/items/*")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/lots/*/items/*")
        .authenticated()
        .requestMatchers(HttpMethod.PUT, "/lots/*/items/*")
        .authenticated()
        .requestMatchers(HttpMethod.DELETE, "/lots/*/items/*")
        .authenticated();
  }

  private static void authorizeTheNotifications(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    requests
        .requestMatchers(HttpMethod.GET, "/users/*/notifications")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/notifications")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/users/*/notifications/*/*")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/notifications/*/*")
        .authenticated();
  }

  private static void authorizeTheSearches(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    requests
        .requestMatchers(HttpMethod.GET, "/users/*/searches")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/searches")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/users/*/searches")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/users/*/searches/*")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/searches/*")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/users/*/searches/form")
        .authenticated()
        // The create form takes no PATCH or DELETE: these reach Spring MVC and get 405, not 401.
        .requestMatchers(HttpMethod.PATCH, "/users/*/searches/form")
        .permitAll()
        .requestMatchers(HttpMethod.DELETE, "/users/*/searches/form")
        .permitAll()
        .requestMatchers(HttpMethod.GET, "/users/*/searches/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/searches/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/users/*/searches/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.PATCH, "/users/*/searches/*")
        .authenticated()
        .requestMatchers(HttpMethod.DELETE, "/users/*/searches/*")
        .authenticated();
  }

  private static void authorizeTheFavorites(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    requests
        .requestMatchers(HttpMethod.GET, "/users/*/favorites")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/favorites")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/users/*/favorites/*")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/favorites/*")
        .authenticated()
        .requestMatchers(HttpMethod.PUT, "/users/*/favorites/*")
        .authenticated()
        .requestMatchers(HttpMethod.DELETE, "/users/*/favorites/*")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/users/*/favorites/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/users/*/favorites/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/users/*/favorites/*/form")
        .authenticated();
  }

  private static void authorizeTheListings(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests) {
    // The first matching rule decides, and /listings/* also matches the create form: its rules
    // come first, so that another method on the form answers 405 and not 401.
    requests
        .requestMatchers(HttpMethod.GET, "/listings/form")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/listings/form")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/listings/form")
        .authenticated()
        .requestMatchers("/listings/form")
        .permitAll()
        .requestMatchers(HttpMethod.POST, "/listings")
        .authenticated()
        .requestMatchers(HttpMethod.PUT, "/listings/*")
        .authenticated()
        .requestMatchers(HttpMethod.PATCH, "/listings/*")
        .authenticated()
        .requestMatchers(HttpMethod.DELETE, "/listings/*")
        .authenticated()
        .requestMatchers(HttpMethod.GET, "/listings/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.HEAD, "/listings/*/form")
        .authenticated()
        .requestMatchers(HttpMethod.POST, "/listings/*/form")
        .authenticated();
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

  static boolean isFormPost(HttpServletRequest request) {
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
