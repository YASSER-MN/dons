package fr.uca.dons.search.web;

import fr.uca.dons.search.application.NotificationService;
import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;

@Controller
@RequestMapping(
    "/users/{id:"
        + PathPatterns.UUID
        + "}/notifications/{searchId:"
        + PathPatterns.UUID
        + "}/{listingId:"
        + PathPatterns.UUID
        + "}")
class NotificationController {

  private final NotificationService notifications;
  private final NotificationModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  NotificationController(
      NotificationService notifications,
      NotificationModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.notifications = notifications;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
  }

  /**
   * A notification has no version, so its tag holds 0 and the hash of its representation, which
   * changes with the title of its listing. It has no HTML page, so its headers name no alternate.
   */
  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<NotificationView>> show(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      @PathVariable UUID listingId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, false, List.of());
    Notification notification =
        SearchRefusals.lookUp(() -> notifications.find(user, id, searchId, listingId));
    EntityModel<NotificationView> model = assembler.toModel(id, notification);
    response.setHeader(HttpHeaders.CACHE_CONTROL, Credentials.PRIVATE_POLICY);
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    if (request.checkNotModified(validators.strong(0, model.getContent(), selected, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(model);
  }
}
