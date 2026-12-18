package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.messaging.application.ListedMessage;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.SeeOther;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.CONVERSATIONS)
@RequestMapping("/conversations/{conversationId:" + PathPatterns.UUID + "}/messages/form")
class MessageCreateFormController {

  private final ConversationService conversations;
  private final ConversationRefusals refusals;
  private final InputValidation inputValidation;
  private final BrokenRules brokenRules;

  MessageCreateFormController(
      ConversationService conversations,
      ConversationRefusals refusals,
      InputValidation inputValidation,
      BrokenRules brokenRules) {
    this.conversations = conversations;
    this.refusals = refusals;
    this.inputValidation = inputValidation;
    this.brokenRules = brokenRules;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID conversationId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    ListedConversation listed =
        refusals.translateRead(() -> conversations.find(user, conversationId));
    MessageFormView view = formOf(listed, user, UUID.randomUUID(), "", List.of());
    return page(HttpStatus.OK, view, locale, response);
  }

  /** The lookup comes before the validation: a 422 would tell a third user that the id exists. */
  @PostMapping(
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID conversationId,
      MessageFormInput form,
      // Without it, an id that is not a UUID is refused with 422 before this method runs.
      BindingResult conversion,
      MessageInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    ListedConversation listed =
        refusals.translateRead(() -> conversations.find(user, conversationId));
    UUID messageId = Objects.requireNonNullElseGet(form.messageId(), UUID::randomUUID);
    BindingResult binding = inputValidation.validate(input);
    if (binding.hasErrors()) {
      String text = Objects.requireNonNullElse(input.text(), "");
      MessageFormView view =
          formOf(listed, user, messageId, text, brokenRules.messagesOf(binding, locale));
      return page(HttpStatus.UNPROCESSABLE_CONTENT, view, locale, response);
    }
    ListedMessage sent =
        refusals.translateRead(
            () -> conversations.sendOnce(user, conversationId, messageId, input.text()));
    SeeOther.write(MessageLinks.messageOf(conversationId, sent.message().id()), response);
    // No view: the redirect has no body.
    return null;
  }

  private static MessageFormView formOf(
      ListedConversation listed,
      CurrentUser writer,
      UUID messageId,
      String text,
      List<String> errors) {
    UUID conversationId = listed.conversation().id();
    return new MessageFormView(
        MessageLinks.formOf(conversationId),
        ConversationFeatureLinks.conversationOf(conversationId),
        listed.nameOfTheOtherParticipant(writer.id()),
        messageId.toString(),
        text,
        ConversationInput.TEXT_MAX_LENGTH,
        !errors.isEmpty(),
        errors);
  }

  private static ModelAndView page(
      HttpStatus status, MessageFormView view, Locale locale, HttpServletResponse response) {
    response.setStatus(status.value());
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView("messaging/message-create-form", Map.of("page", view));
  }
}
