package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A handler that gives its error to the server, as a servlet filter does: the answer comes from the
 * error path of the server, not from Spring MVC.
 */
@TestComponent
@RestController
public class ServerErrorSource {

  static final String PATH = "/sent-error";
  static final int STATUS = 409;

  @RequestMapping(PATH)
  void send(HttpServletResponse response) throws IOException {
    response.sendError(STATUS, FailingController.SECRET);
  }
}
