package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.social.application.FavoriteService;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;

/** One favourite of the user in the path: the pair of that user and one listing. */
@Controller
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/favorites")
class FavoriteController {

  private static final List<MediaType> REPRESENTATIONS =
      List.of(MediaTypes.HAL_FORMS_JSON, MediaTypes.HAL_JSON, MediaType.APPLICATION_JSON);

  private final FavoriteService favorites;
  private final FavoriteModelAssembler assembler;
  private final Representations representations;

  FavoriteController(
      FavoriteService favorites,
      FavoriteModelAssembler assembler,
      Representations representations) {
    this.favorites = favorites;
    this.assembler = assembler;
    this.representations = representations;
  }

  /** The owner can always remove the favourite, so HAL-FORMS always holds its template. */
  @GetMapping(
      path = "/{listingId:" + PathPatterns.UUID + "}",
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<FavoriteView>> show(
      @PathVariable UUID id,
      @PathVariable UUID listingId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of());
    EntityModel<FavoriteView> model =
        assembler.toModel(FavoriteRefusals.lookUp(() -> favorites.find(user, id, listingId)));
    return ResponseEntity.ok()
        .contentType(selected)
        .header(HttpHeaders.CACHE_CONTROL, Credentials.PRIVATE_POLICY)
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .header(HttpHeaders.LINK, alternatesBeside(model.getContent().self(), selected))
        .body(model);
  }

  /**
   * The pair is the whole state, so the handler reads no body. A HAL-FORMS client may still send
   * the empty object of the template, so an optional JSON body is taken and ignored.
   *
   * @param ignored optional, so that a request with no body still matches the {@code consumes}
   *     condition, which Spring MVC relaxes only for an optional {@code @RequestBody}; an {@code
   *     InputStreamResource}, whose converter takes every type and wraps the stream without reading
   *     it, so that an empty body of any type counts as no body (RFC 9110, section 8.6) and a large
   *     body is never held in memory
   */
  @PutMapping(
      path = "/{listingId:" + PathPatterns.UUID + "}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<FavoriteView>> add(
      @PathVariable UUID id,
      @PathVariable UUID listingId,
      @RequestBody(required = false) InputStreamResource ignored,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of());
    FavoriteService.Added added = FavoriteRefusals.lookUp(() -> favorites.add(user, id, listingId));
    EntityModel<FavoriteView> model = assembler.toModel(added.favorite());
    URI self = URI.create(model.getContent().self());
    ResponseEntity.BodyBuilder answer =
        added.created()
            ? ResponseEntity.created(self)
            : ResponseEntity.ok().header(HttpHeaders.CONTENT_LOCATION, self.toString());
    return answer
        .contentType(selected)
        .header(HttpHeaders.CACHE_CONTROL, Credentials.PRIVATE_POLICY)
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .header(HttpHeaders.LINK, alternatesBeside(self.toString(), selected))
        .body(model);
  }

  /** Each representation names the others with the relation "alternate" (RFC 8288). */
  private static String[] alternatesBeside(String self, MediaType selected) {
    return REPRESENTATIONS.stream()
        .filter(type -> !type.equalsTypeAndSubtype(selected))
        .map(
            type -> Link.of(self, IanaLinkRelations.ALTERNATE).withType(type.toString()).toString())
        .toArray(String[]::new);
  }

  @DeleteMapping(path = "/{listingId:" + PathPatterns.UUID + "}")
  ResponseEntity<Void> remove(
      @PathVariable UUID id,
      @PathVariable UUID listingId,
      @AuthenticationPrincipal CurrentUser user) {
    FavoriteRefusals.perform(() -> favorites.remove(user, id, listingId));
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }
}
