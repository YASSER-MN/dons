package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.social.application.FavoriteService;
import fr.uca.dons.social.domain.FavoriteChoice;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;

/** The form that adds one listing to the favourites of the user in the path, or removes it. */
@Controller
class FavoriteFormController {

  private static final String PATH =
      "/users/{id:" + PathPatterns.UUID + "}/favorites/{listingId:" + PathPatterns.UUID + "}/form";

  private final FavoriteService favorites;

  FavoriteFormController(FavoriteService favorites) {
    this.favorites = favorites;
  }

  /** A ModelAndView: the link builder cannot record a call of a method that returns a String. */
  @GetMapping(path = PATH, produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID id,
      @PathVariable UUID listingId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    FavoriteChoice choice = FavoriteRefusals.lookUp(() -> favorites.choice(user, id, listingId));
    String action = SocialLinks.favoriteFormOf(id, listingId);
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "social/form",
        Map.of("page", new FavoriteFormView(action, choice.title(), choice.favorite())));
  }

  /** No view: the redirect has no body. */
  @PostMapping(
      path = PATH,
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID id,
      @PathVariable UUID listingId,
      FavoriteFormInput input,
      @AuthenticationPrincipal CurrentUser user,
      HttpServletResponse response) {
    if (input.action() == null) {
      FavoriteRefusals.lookUp(() -> favorites.add(user, id, listingId));
    } else if (FavoriteFormInput.DELETE_ACTION.equals(input.action())) {
      FavoriteRefusals.perform(() -> favorites.remove(user, id, listingId));
    } else {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    response.setStatus(HttpStatus.SEE_OTHER.value());
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.LOCATION, SocialLinks.favoritesOf(id));
    return null;
  }
}
