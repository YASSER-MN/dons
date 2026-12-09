package fr.uca.dons.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.filter.OncePerRequestFilter;

/** A servlet filter that fails on one path: the exception reaches the server outside Spring MVC. */
@TestComponent
public class FailingFilter extends OncePerRequestFilter {

  static final String PATH = "/failing-filter";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (PATH.equals(request.getServletPath())) {
      throw new IllegalStateException(FailingController.SECRET);
    }
    chain.doFilter(request, response);
  }
}
