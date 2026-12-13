package fr.uca.dons.social.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import fr.uca.dons.social.application.FavoriteService;
import fr.uca.dons.social.domain.ListedFavorite;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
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
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/favorites")
class FavoritesController {

  private final FavoriteService favorites;
  private final FavoriteModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  FavoritesController(
      FavoriteService favorites,
      FavoriteModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.favorites = favorites;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
  }

  /** A collection carries no version of its own: its tag holds 0. */
  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<CollectionModel<EntityModel<ListedFavoriteView>>> list(
      @PathVariable UUID id,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, false, List.of(MediaType.TEXT_HTML));
    List<ListedFavorite> listed = FavoriteRefusals.lookUp(() -> favorites.list(user, id));
    List<EntityModel<ListedFavoriteView>> items = listed.stream().map(assembler::toModel).toList();
    String self = linkTo(FavoritesController.class, id).toUri().toString();
    FavoritesView view =
        new FavoritesView(self, items.stream().map(EntityModel::getContent).toList());
    response.setHeader(HttpHeaders.CACHE_CONTROL, Credentials.PRIVATE_POLICY);
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(
        HttpHeaders.LINK,
        Link.of(self, IanaLinkRelations.ALTERNATE).withType(MediaType.TEXT_HTML_VALUE).toString());
    if (request.checkNotModified(validators.weak(0, view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(CollectionModel.of(items, Link.of(self)));
  }
}
