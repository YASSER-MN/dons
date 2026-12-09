package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@Controller
class ProblemTypeController {

  static final String VALIDATION = "validation";

  private final MessageSource messages;

  ProblemTypeController(MessageSource messages) {
    this.messages = messages;
  }

  // Not a view name: the link builder records a call on a proxy of the return type, and String is
  // final.
  @GetMapping(path = "/problems/{code}", produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable String code,
      Locale locale,
      HttpServletRequest request,
      HttpServletResponse response) {
    String title = messages.getMessage("problem." + code + ".title", null, null, locale);
    String text = messages.getMessage("problem." + code + ".text", null, null, locale);
    if (title == null || text == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    response.setHeader(
        HttpHeaders.CACHE_CONTROL, Credentials.cachePolicy(request, "public, max-age=86400"));
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView("problem/show", "page", new ProblemTypeView(title, text));
  }
}
