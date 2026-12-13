package fr.uca.dons.social.web;

import static fr.uca.dons.shared.PageDirection.AFTER;
import static fr.uca.dons.shared.PageDirection.BEFORE;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import fr.uca.dons.social.application.FavoriteCursor;
import fr.uca.dons.social.application.FavoritePage;
import fr.uca.dons.social.application.FavoriteService;
import fr.uca.dons.social.domain.ListedFavorite;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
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

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    FavoriteCursor cursor = FavoriteCursorToken.read(after, before);
    FavoritePage page = lookUp(user, id, cursor);
    String self = SocialLinks.favoritesOf(id, cursor);
    FavoritesPageView view =
        new FavoritesPageView(
            self,
            pagination(id, page),
            page.favorites().stream().map(assembler::toPageItem).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_JSON_VALUE);
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("social/favorites", Map.of("page", view));
  }

  /** A collection carries no version of its own: its tag holds 0. */
  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<CollectionModel<EntityModel<ListedFavoriteView>>> list(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, false, List.of(MediaType.TEXT_HTML));
    FavoriteCursor cursor = FavoriteCursorToken.read(after, before);
    FavoritePage page = lookUp(user, id, cursor);
    List<EntityModel<ListedFavoriteView>> items =
        page.favorites().stream().map(assembler::toModel).toList();
    String self = SocialLinks.favoritesOf(id, cursor);
    FavoritesView view =
        new FavoritesView(
            self, pagination(id, page), items.stream().map(EntityModel::getContent).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(0, view, selected, locale))) {
      return null;
    }
    List<Link> links = new ArrayList<>(List.of(Link.of(self)));
    links.addAll(view.pagination().links());
    return ResponseEntity.ok().contentType(selected).body(CollectionModel.of(items, links));
  }

  /** The cursor is read before this lookup, so a malformed one gets 400 before the owner check. */
  private FavoritePage lookUp(CurrentUser user, UUID id, FavoriteCursor cursor) {
    return FavoriteRefusals.lookUp(() -> favorites.list(user, id, cursor, Pagination.PAGE_SIZE));
  }

  private static Pagination pagination(UUID id, FavoritePage page) {
    List<String> prev =
        page.hasPrevious()
            ? List.of(SocialLinks.favoritesOf(id, edge(page.favorites().getFirst(), BEFORE)))
            : List.of();
    List<String> next =
        page.hasNext()
            ? List.of(SocialLinks.favoritesOf(id, edge(page.favorites().getLast(), AFTER)))
            : List.of();
    return Pagination.of(prev, next);
  }

  /** The values come from the database, so the next query compares with the stored instant. */
  private static FavoriteCursor edge(ListedFavorite listed, PageDirection direction) {
    return new FavoriteCursor(
        listed.favorite().addedAt(), listed.favorite().listingId(), direction);
  }
}
