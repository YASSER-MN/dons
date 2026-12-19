package fr.uca.dons.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Answers 501 to a method that no resource of the server has, on every path (RFC 9110, section
 * 9.1). The list is written out, because a method name is case-sensitive and Spring MVC also knows
 * QUERY, which no resource here has.
 */
class UnknownMethodFilter extends OncePerRequestFilter {

  private static final Set<String> KNOWN =
      Set.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE");

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (!KNOWN.contains(request.getMethod())) {
      response.sendError(HttpServletResponse.SC_NOT_IMPLEMENTED);
      return;
    }
    chain.doFilter(request, response);
  }
}
