package fr.uca.dons.shared.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import com.samskivert.mustache.Escapers;
import com.samskivert.mustache.Mustache;
import fr.uca.dons.shared.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Gives each template its language tag, the link to the stylesheet, the links of the page header,
 * the lambda "t" (a message key becomes its text) and the lambda "date" (an ISO instant becomes a
 * date in the language and the time zone of the site).
 */
@ControllerAdvice
class TemplateLambdas {

  private final MessageSource messages;
  private final ZoneId zone;
  private final Headers headers;

  TemplateLambdas(
      MessageSource messages, @Value("${dons.time-zone}") ZoneId zone, Headers headers) {
    this.messages = messages;
    this.zone = zone;
    this.headers = headers;
  }

  @ModelAttribute
  void addTo(
      Model model,
      Locale locale,
      HttpServletRequest request,
      @AuthenticationPrincipal CurrentUser reader) {
    model.addAllAttributes(forPage(locale, headers.of(request, reader)));
  }

  Map<String, Object> forPage(Locale locale, HeaderView header) {
    DateTimeFormatter dates =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).withZone(zone);
    Mustache.Lambda text =
        (fragment, out) ->
            out.write(
                Escapers.HTML.escape(messages.getMessage(fragment.execute().trim(), null, locale)));
    Mustache.Lambda date =
        (fragment, out) ->
            out.write(Escapers.HTML.escape(dates.format(Instant.parse(fragment.execute().trim()))));
    String stylesheet =
        linkTo(methodOn(StyleController.class).stylesheet(null, null, null, null))
            .toUri()
            .toString();
    return Map.of(
        "lang",
        locale.toLanguageTag(),
        "stylesheet",
        stylesheet,
        "header",
        header,
        "t",
        text,
        "date",
        date);
  }
}
