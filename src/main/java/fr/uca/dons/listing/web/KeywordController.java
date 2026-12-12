package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Keywords;
import java.util.List;
import java.util.Locale;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/keywords")
class KeywordController {

  static final String NAME = "keywords";

  private final ListingService listings;
  private final VocabularyResources resources;

  KeywordController(ListingService listings, VocabularyResources resources) {
    this.listings = listings;
    this.resources = resources;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(Locale locale, NativeWebRequest request) {
    return resources.page(
        "listing/keywords", keywords(), ListingsController.CACHE_POLICY, locale, request);
  }

  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<CollectionModel<EntityModel<KeywordView>>> list(
      Locale locale, NativeWebRequest request) {
    return resources.list(keywords(), ListingsController.CACHE_POLICY, locale, request);
  }

  @GetMapping(path = "/{slug:" + Keywords.SLUG_RULE + "}", produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView slugPage(@PathVariable String slug, Locale locale, NativeWebRequest request) {
    return resources.page(
        "listing/keyword", item(slug), ListingsController.CACHE_POLICY, locale, request);
  }

  @GetMapping(
      path = "/{slug:" + Keywords.SLUG_RULE + "}",
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<KeywordItemView>> show(
      @PathVariable String slug, Locale locale, NativeWebRequest request) {
    return resources.item(item(slug), ListingsController.CACHE_POLICY, locale, request);
  }

  /** A keyword exists while a live listing carries it. */
  private KeywordItemView item(String slug) {
    if (!listings.isKeywordOfALiveListing(slug)) {
      throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    }
    SearchCriteria filter = new SearchCriteria(null, null, null, null, List.of(slug), null);
    return new KeywordItemView(
        self(slug), collection(), ListingModelAssembler.searchOf(filter, null), slug);
  }

  private static String collection() {
    return linkTo(KeywordController.class).toUri().toString();
  }

  private KeywordListView keywords() {
    return new KeywordListView(
        collection(),
        listings.keywords().stream().map(slug -> new KeywordView(self(slug), slug)).toList());
  }

  private static String self(String slug) {
    return linkTo(methodOn(KeywordController.class).show(slug, null, null)).toUri().toString();
  }
}
