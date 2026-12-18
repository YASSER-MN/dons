package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.application.ListedMessage;
import fr.uca.dons.messaging.application.MessageCursor;
import fr.uca.dons.messaging.application.MessagePage;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.Created;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.InputRecordMetadata;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.PageLinks;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.CONVERSATIONS)
@RequestMapping("/conversations/{conversationId:" + PathPatterns.UUID + "}/messages")
class MessagesController {

  private final ConversationService conversations;
  private final ConversationRefusals refusals;
  private final MessageModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final InputValidation inputValidation;

  MessagesController(
      ConversationService conversations,
      ConversationRefusals refusals,
      MessageModelAssembler assembler,
      Representations representations,
      Validators validators,
      InputValidation inputValidation) {
    this.conversations = conversations;
    this.refusals = refusals;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
    this.inputValidation = inputValidation;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID conversationId,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    MessageCursor cursor = MessageCursorToken.read(after, before);
    MessagePage page =
        refusals.translateRead(
            () -> conversations.listMessages(user, conversationId, cursor, Pagination.PAGE_SIZE));
    String self = MessageLinks.messagesOf(conversationId, cursor);
    MessagesPageView view =
        new MessagesPageView(
            self,
            ConversationFeatureLinks.conversationOf(conversationId),
            MessageLinks.formOf(conversationId),
            pagination(conversationId, page),
            page.messages().stream().map(assembler::toPageView).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_FORMS_JSON_VALUE);
    if (request.checkNotModified(validators.page(0, view, locale, user))) {
      return null;
    }
    return new ModelAndView("messaging/messages", Map.of("page", view));
  }

  /** A collection carries no version of its own: its tag holds 0. */
  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<CollectionModel<EntityModel<MessageView>>> list(
      @PathVariable UUID conversationId,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    MessageCursor cursor = MessageCursorToken.read(after, before);
    MessagePage page =
        refusals.translateRead(
            () -> conversations.listMessages(user, conversationId, cursor, Pagination.PAGE_SIZE));
    String self = MessageLinks.messagesOf(conversationId, cursor);
    MessagesView view =
        new MessagesView(
            self,
            pagination(conversationId, page),
            page.messages().stream().map(assembler::toView).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(0, view, selected, locale))) {
      return null;
    }
    List<Link> links =
        new ArrayList<>(
            List.of(
                withTheSendTemplate(Link.of(self), MessageLinks.messagesOf(conversationId, null))));
    links.addAll(view.pagination().links());
    return ResponseEntity.ok()
        .contentType(selected)
        .body(CollectionModel.of(view.items().stream().map(assembler::toModel).toList(), links));
  }

  /** The lookup comes before the validation: a 422 would tell a third user that the id exists. */
  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<MessageView>> create(
      @PathVariable UUID conversationId,
      @RequestBody MessageInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    MediaType selected = representations.selectBeside(request, false, List.of(MediaType.TEXT_HTML));
    refusals.translateRead(() -> conversations.find(user, conversationId));
    inputValidation.requireValid(input, request);
    MessageView view =
        assembler.toView(
            refusals.translateRead(() -> conversations.send(user, conversationId, input.text())));
    return Created.of(
            URI.create(view.self()), selected, validators.strong(0, view, selected, locale), locale)
        .body(assembler.toModel(view));
  }

  private static Link withTheSendTemplate(Link self, String firstPage) {
    return Affordances.of(self)
        .afford(HttpMethod.POST)
        .withInput(InputRecordMetadata.of(MessageInput.class))
        .withInputMediaType(MediaType.APPLICATION_JSON)
        .withTarget(Link.of(firstPage))
        .toLink();
  }

  private static Pagination pagination(UUID conversationId, MessagePage page) {
    return PageLinks.beside(
        page.messages(),
        page.hasNext(),
        page.hasPrevious(),
        (listed, direction) -> MessageLinks.messagesOf(conversationId, edge(listed, direction)));
  }

  /** The values come from the database, so the next query compares with the stored instant. */
  private static MessageCursor edge(ListedMessage listed, PageDirection direction) {
    return new MessageCursor(listed.message().createdAt(), listed.message().id(), direction);
  }
}
