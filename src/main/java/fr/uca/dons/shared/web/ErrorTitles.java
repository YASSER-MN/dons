package fr.uca.dons.shared.web;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;

/**
 * The title of an error answer: the same text in the problem document and in the HTML page. With
 * the problem type about:blank, the title is the status phrase (RFC 9457, section 4.2.1), in the
 * language of the answer when a bundle holds it.
 */
@Component
class ErrorTitles {

  private final MessageSource messages;

  ErrorTitles(MessageSource messages) {
    this.messages = messages;
  }

  String of(HttpStatusCode status, Locale locale) {
    String[] codes = {"error." + status.value()};
    return messages.getMessage(
        new DefaultMessageSourceResolvable(codes, null, statusPhrase(status)), locale);
  }

  private static String statusPhrase(HttpStatusCode status) {
    HttpStatus known = HttpStatus.resolve(status.value());
    return known == null ? Integer.toString(status.value()) : known.getReasonPhrase();
  }
}
