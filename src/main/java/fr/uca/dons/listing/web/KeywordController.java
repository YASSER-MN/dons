package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.KeywordCursor;
import fr.uca.dons.listing.application.KeywordPage;
import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.Pagination;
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
import org.springframework.web.bind.annotation.RequestParam;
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
  ModelAndView page(
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      Locale locale,
      NativeWebRequest request) {
    return resources.page(
        "listing/keywords",
        keywords(cursor(after, before)),
        ListingsController.CACHE_POLICY,
        locale,
        request);
  }

  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<CollectionModel<EntityModel<KeywordView>>> list(
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      Locale locale,
      NativeWebRequest request) {
    KeywordListView view = keywords(cursor(after, before));
    return resources.list(
        view, view.pagination().links(), ListingsController.CACHE_POLICY, locale, request);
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

  private static KeywordCursor cursor(String after, String before) {
    if (after != null && before != null) {
      throw SearchParameters.invalid();
    }
    if (before != null) {
      return new KeywordCursor(keyword(before), PageDirection.BEFORE);
    }
    return after == null ? null : new KeywordCursor(keyword(after), PageDirection.AFTER);
  }

  /** The domain type holds the slug rule, so it lives in one place. */
  private static String keyword(String value) {
    try {
      return new Keywords(List.of(value)).slugs().getFirst();
    } catch (IllegalArgumentException broken) {
      throw SearchParameters.invalid();
    }
  }

  private KeywordListView keywords(KeywordCursor cursor) {
    KeywordPage page = listings.keywords(cursor, Pagination.PAGE_SIZE);
    List<String> prev =
        page.hasPrevious()
            ? List.of(pageOf(new KeywordCursor(page.keywords().getFirst(), PageDirection.BEFORE)))
            : List.of();
    List<String> next =
        page.hasNext()
            ? List.of(pageOf(new KeywordCursor(page.keywords().getLast(), PageDirection.AFTER)))
            : List.of();
    return new KeywordListView(
        pageOf(cursor),
        Pagination.of(prev, next),
        page.keywords().stream().map(slug -> new KeywordView(self(slug), slug)).toList());
  }

  /** An absent cursor adds no query parameter, so the first page is the collection itself. */
  private static String pageOf(KeywordCursor cursor) {
    String after = null;
    String before = null;
    if (cursor != null && cursor.direction() == PageDirection.AFTER) {
      after = cursor.keyword();
    } else if (cursor != null) {
      before = cursor.keyword();
    }
    return linkTo(methodOn(KeywordController.class).list(after, before, null, null))
        .toUri()
        .toString();
  }

  private static String self(String slug) {
    return linkTo(methodOn(KeywordController.class).show(slug, null, null)).toUri().toString();
  }
}
