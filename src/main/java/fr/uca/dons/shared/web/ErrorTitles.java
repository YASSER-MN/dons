package fr.uca.dons.shared.web;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;

/** The title of an error answer: the same text in the problem document and in the HTML page. */
@Component
class ErrorTitles {

  private final MessageSource messages;

  ErrorTitles(MessageSource messages) {
    this.messages = messages;
  }

  String of(HttpStatusCode status, Locale locale) {
    String[] codes = {"error." + status.value(), "error.other"};
    return messages.getMessage(new DefaultMessageSourceResolvable(codes), locale);
  }
}
