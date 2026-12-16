package fr.uca.dons.messaging.web;

import static fr.uca.dons.shared.PageDirection.AFTER;
import static fr.uca.dons.shared.PageDirection.BEFORE;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.messaging.application.ConversationPage;
import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.InputRecordMetadata;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/conversations")
class UserConversationsController {

  private static final LinkRelation START = LinkRelation.of("start-conversation");

  private final ConversationService conversations;
  private final ConversationRefusals refusals;
  private final ConversationModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  UserConversationsController(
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
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    ConversationCursor cursor = ConversationCursorToken.read(after, before);
    ConversationPage page =
        refusals.translateRead(() -> conversations.list(user, id, cursor, Pagination.PAGE_SIZE));
    String self = ConversationFeatureLinks.conversationsOf(id, cursor);
    ConversationsPageView view =
        new ConversationsPageView(
            self,
            pagination(id, page),
            page.conversations().stream()
                .map(listed -> assembler.toPageView(listed, user))
                .toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_FORMS_JSON_VALUE);
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("messaging/conversations", Map.of("page", view));
  }

  /** A collection carries no version of its own: its tag holds 0. Only the owner reads it. */
  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<CollectionModel<EntityModel<ConversationView>>> list(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    ConversationCursor cursor = ConversationCursorToken.read(after, before);
    ConversationPage page =
        refusals.translateRead(() -> conversations.list(user, id, cursor, Pagination.PAGE_SIZE));
    String self = ConversationFeatureLinks.conversationsOf(id, cursor);
    ConversationsView view =
        new ConversationsView(
            self,
            pagination(id, page),
            page.conversations().stream().map(listed -> assembler.toView(listed, user)).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(0, view, selected, locale))) {
      return null;
    }
    String start = ConversationFeatureLinks.conversationStart();
    List<Link> links =
        new ArrayList<>(List.of(withTheStartTemplate(Link.of(self), start), Link.of(start, START)));
    links.addAll(view.pagination().links());
    return ResponseEntity.ok()
        .contentType(selected)
        .body(CollectionModel.of(view.items().stream().map(assembler::toModel).toList(), links));
  }

  private static Link withTheStartTemplate(Link self, String start) {
    return Affordances.of(self)
        .afford(HttpMethod.POST)
        .withInput(InputRecordMetadata.of(ConversationInput.class))
        .withInputMediaType(MediaType.APPLICATION_JSON)
        .withTarget(Link.of(start))
        .toLink();
  }

  private static Pagination pagination(UUID id, ConversationPage page) {
    List<String> prev =
        page.hasPrevious()
            ? List.of(
                ConversationFeatureLinks.conversationsOf(
                    id, edge(page.conversations().getFirst(), BEFORE)))
            : List.of();
    List<String> next =
        page.hasNext()
            ? List.of(
                ConversationFeatureLinks.conversationsOf(
                    id, edge(page.conversations().getLast(), AFTER)))
            : List.of();
    return Pagination.of(prev, next);
  }

  /** The values come from the database, so the next query compares with the stored instant. */
  private static ConversationCursor edge(ListedConversation listed, PageDirection direction) {
    return new ConversationCursor(
        listed.conversation().lastMessageAt(), listed.conversation().id(), direction);
  }
}
