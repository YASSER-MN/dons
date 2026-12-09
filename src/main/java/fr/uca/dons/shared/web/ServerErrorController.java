package fr.uca.dons.shared.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Controller;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Answers the error path of the server, where an error that left Spring MVC arrives, and gives its
 * status back to the two error renderers. It reads the status only: the message and the exception
 * of the failure stay on the server.
 */
@Controller
class ServerErrorController implements ErrorController {

  @RequestMapping("${spring.web.error.path:/error}")
  void error(HttpServletRequest request) {
    throw new ErrorResponseException(status(request));
  }

  /**
   * Only the server sets this attribute, on its own error dispatch. A client that asks for the path
   * itself has no error to read: for the client, the path is not a resource.
   */
  private static HttpStatusCode status(HttpServletRequest request) {
    return request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code
        ? HttpStatusCode.valueOf(code)
        : HttpStatus.NOT_FOUND;
  }
}
