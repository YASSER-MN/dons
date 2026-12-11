package fr.uca.dons.shared.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * Answers TRACE through the handler mappings, like any method that a resource does not list. The
 * servlet default writes an echo of the request headers into the body, all but the credential
 * headers (Servlet 6.1, {@code HttpServlet.isSensitiveHeader}).
 */
class NoEchoDispatcherServlet extends DispatcherServlet {

  @Override
  protected void doTrace(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    processRequest(request, response);
  }
}
