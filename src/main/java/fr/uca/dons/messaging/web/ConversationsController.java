package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationRefusal;
import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.Representations;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;

@Controller
@RequestMapping("/conversations")
class ConversationsController {

  private final ConversationService conversations;
  private final ConversationModelAssembler assembler;
  private final ConversationRefusals refusals;
  private final Representations representations;
  private final InputValidation inputValidation;

  ConversationsController(
      ConversationService conversations,
      ConversationModelAssembler assembler,
      ConversationRefusals refusals,
      Representations representations,
      InputValidation inputValidation) {
    this.conversations = conversations;
    this.assembler = assembler;
    this.refusals = refusals;
    this.representations = representations;
    this.inputValidation = inputValidation;
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<ConversationView>> create(
      @RequestBody ConversationInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    MediaType selected = representations.selectBeside(request, false, List.of());
    BindingResult binding = inputValidation.validate(input);
    NamedSubject named = new NamedSubject(input.listing(), input.lot());
    if (!named.isOne()) {
      binding.rejectValue("listing", "OneSubject");
    }
    inputValidation.requireNoErrors(binding, request);
    Subject subject = named.toSubject();
    ListedConversation started;
    try {
      started =
          refusals.translateStart(
              () -> conversations.create(user, subject, input.text()), user, subject, locale);
    } catch (ConversationRefusal.NotFound | ConversationRefusal.DeletedListing unknown) {
      binding.rejectValue(fieldOf(subject), "Unknown");
      throw inputValidation.refusal(binding, request);
    } catch (ConversationRefusal.OwnSubject own) {
      binding.rejectValue(fieldOf(subject), "Own");
      throw inputValidation.refusal(binding, request);
    }
    ConversationView view = assembler.toView(started, user);
    return ResponseEntity.created(URI.create(view.self()))
        .contentType(selected)
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .body(assembler.toModel(view));
  }

  private static String fieldOf(Subject subject) {
    return switch (subject) {
      case Subject.OfListing about -> "listing";
      case Subject.OfLot about -> "lot";
    };
  }
}
