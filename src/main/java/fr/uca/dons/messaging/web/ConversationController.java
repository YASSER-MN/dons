package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.CONVERSATIONS)
@RequestMapping("/conversations/{conversationId:" + PathPatterns.UUID + "}")
class ConversationController {

  private final ConversationService conversations;
  private final ConversationRefusals refusals;
  private final ConversationModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  ConversationController(
      ConversationService conversations,
      ConversationRefusals refusals,
      ConversationModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.conversations = conversations;
    this.refusals = refusals;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID conversationId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    ListedConversation found =
        refusals.translateRead(() -> conversations.find(user, conversationId));
    ConversationPageView view = assembler.toPageView(found, user);
    RepresentationHeaders.describe(
        response,
        locale,
        Credentials.PRIVATE_POLICY,
        view.conversation().self(),
        MediaTypes.HAL_JSON_VALUE);
    if (request.checkNotModified(
        validators.page(found.conversation().version(), view, locale, user))) {
      return null;
    }
    return new ModelAndView("messaging/conversation", Map.of("page", view));
  }

  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<ConversationView>> show(
      @PathVariable UUID conversationId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    ListedConversation found =
        refusals.translateRead(() -> conversations.find(user, conversationId));
    ConversationView view = assembler.toView(found, user);
    MediaType selected = representations.selectBeside(request, false, List.of(MediaType.TEXT_HTML));
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, view.self(), MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(
        validators.strong(found.conversation().version(), view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(assembler.toModel(view));
  }
}
