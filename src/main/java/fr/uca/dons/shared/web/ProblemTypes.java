package fr.uca.dons.shared.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.Locale;
import java.util.Optional;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

/**
 * Problem documents with a type of this application. The type is the URL of the page that explains
 * it (RFC 9457, section 3.1.1), and the title is the title of that page.
 */
@Component
public class ProblemTypes {

  public static final String GIVEN_LISTING = "given-listing";
  static final String VALIDATION = "validation";

  private final MessageSource messages;

  ProblemTypes(MessageSource messages) {
    this.messages = messages;
  }

  public ErrorResponseException conflict(String code, Locale locale) {
    return new ErrorResponseException(
        HttpStatus.CONFLICT, of(HttpStatus.CONFLICT, code, locale), null);
  }

  ProblemDetail of(HttpStatusCode status, String code, Locale locale) {
    ProblemDetail problem = ProblemDetail.forStatus(status);
    problem.setType(
        linkTo(methodOn(ProblemTypeController.class).page(code, null, null, null)).toUri());
    problem.setTitle(messages.getMessage(titleKey(code), null, locale));
    return problem;
  }

  /** The text of the page of the type, for a form that shows itself again in place of the page. */
  public String textOf(String code, Locale locale) {
    return messages.getMessage(textKey(code), null, locale);
  }

  /** Empty for a code that no type has: the code comes from the URL of the page. */
  Optional<ProblemTypeView> findPage(String code, Locale locale) {
    String title = messages.getMessage(titleKey(code), null, null, locale);
    String text = messages.getMessage(textKey(code), null, null, locale);
    if (title == null || text == null) {
      return Optional.empty();
    }
    return Optional.of(new ProblemTypeView(title, text));
  }

  private static String titleKey(String code) {
    return "problem." + code + ".title";
  }

  private static String textKey(String code) {
    return "problem." + code + ".text";
  }
}
