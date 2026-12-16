package fr.uca.dons.shared.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Problem documents with a type of this application. The type is the URL of the page that explains
 * it (RFC 9457, section 3.1.1), and the title is the title of that page.
 */
@Component
public class ProblemTypes {

  static final String VALIDATION = "validation";

  private final MessageSource messages;

  ProblemTypes(MessageSource messages) {
    this.messages = messages;
  }

  public ProblemDetail of(HttpStatusCode status, String code, Locale locale) {
    ProblemDetail problem = ProblemDetail.forStatus(status);
    problem.setType(
        linkTo(methodOn(ProblemTypeController.class).page(code, null, null, null)).toUri());
    problem.setTitle(messages.getMessage("problem." + code + ".title", null, locale));
    return problem;
  }
}
