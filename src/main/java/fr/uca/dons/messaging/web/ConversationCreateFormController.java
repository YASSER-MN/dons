package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationRefusal;
import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.application.ConversationStart;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.SeeOther;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.CONVERSATIONS)
@RequestMapping("/conversations/form")
class ConversationCreateFormController {

  private final ConversationService conversations;
  private final ConversationModelAssembler assembler;
  private final ConversationRefusals refusals;
  private final InputValidation inputValidation;
  private final BrokenRules brokenRules;

  ConversationCreateFormController(
      ConversationService conversations,
      ConversationModelAssembler assembler,
      ConversationRefusals refusals,
      InputValidation inputValidation,
      BrokenRules brokenRules) {
    this.conversations = conversations;
    this.assembler = assembler;
    this.refusals = refusals;
    this.inputValidation = inputValidation;
    this.brokenRules = brokenRules;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @RequestParam(required = false) UUID listing,
      @RequestParam(required = false) UUID lot,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    NamedSubject named = new NamedSubject(listing, lot);
    if (named.isNone()) {
      return page(HttpStatus.OK, assembler.toPageWithNoForm(), locale, response);
    }
    Subject subject = requireOne(named);
    return refusals.translateForm(() -> show(user, subject, locale, response), locale);
  }

  /** The subject stays in the query of the form URL, so the body holds the text alone. */
  @PostMapping(
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @RequestParam(required = false) UUID listing,
      @RequestParam(required = false) UUID lot,
      MessageInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    Subject subject = requireOne(new NamedSubject(listing, lot));
    return refusals.translateForm(() -> start(user, subject, input, locale, response), locale);
  }

  private ModelAndView show(
      CurrentUser user, Subject subject, Locale locale, HttpServletResponse response) {
    try {
      ConversationStart start = conversations.findNewStart(user, subject);
      ConversationFormView view = assembler.toForm(subject, start, "", Optional.empty(), List.of());
      return page(HttpStatus.OK, view, locale, response);
    } catch (ConversationRefusal.AlreadyExists exists) {
      String existing =
          refusals.findExisting(user, subject).orElseThrow(ConversationRefusal.NotFound::new);
      return redirect(existing, response);
    }
  }

  /** A subject that the user cannot write about is refused before the text is judged. */
  private ModelAndView start(
      CurrentUser user,
      Subject subject,
      MessageInput input,
      Locale locale,
      HttpServletResponse response) {
    ConversationStart start = conversations.findStart(user, subject);
    String text = Objects.requireNonNullElse(input.text(), "");
    BindingResult binding = inputValidation.validate(input);
    if (binding.hasErrors()) {
      List<String> errors = brokenRules.messagesOf(binding, locale);
      ConversationFormView view = assembler.toForm(subject, start, text, Optional.empty(), errors);
      return page(HttpStatus.UNPROCESSABLE_CONTENT, view, locale, response);
    }
    try {
      ListedConversation started = conversations.create(user, subject, text);
      return redirect(
          ConversationFeatureLinks.conversationOf(started.conversation().id()), response);
    } catch (ConversationRefusal.Conflict conflict) {
      ConversationFormView view =
          assembler.toForm(
              subject,
              start,
              text,
              refusals.findExisting(user, subject),
              List.of(refusals.textOf(conflict, locale)));
      return page(HttpStatus.CONFLICT, view, locale, response);
    }
  }

  private static Subject requireOne(NamedSubject named) {
    if (!named.isOne()) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    return named.toSubject();
  }

  private static ModelAndView redirect(String location, HttpServletResponse response) {
    SeeOther.write(location, response);
    // No view: the redirect has no body.
    return null;
  }

  private static ModelAndView page(
      HttpStatus status, ConversationFormView view, Locale locale, HttpServletResponse response) {
    response.setStatus(status.value());
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView("messaging/conversation-create-form", Map.of("page", view));
  }
}
