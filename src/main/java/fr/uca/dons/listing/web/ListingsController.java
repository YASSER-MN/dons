package fr.uca.dons.listing.web;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.application.ResultPage;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/listings")
class ListingsController {

  private static final int PAGE_SIZE = 20;

  private final ListingService listings;
  private final ListingModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final ListingLinks searchLinks;

  ListingsController(
      ListingService listings,
      ListingModelAssembler assembler,
      Representations representations,
      Validators validators,
      ListingLinks searchLinks) {
    this.listings = listings;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
    this.searchLinks = searchLinks;
  }

  /**
   * A collection carries no version of its own: its tag holds 0. A ModelAndView: the link builder
   * cannot record a call of a method that returns a String.
   */
  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @RequestParam MultiValueMap<String, String> query,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    SearchCriteria criteria = SearchParameters.ofPage(query);
    ResultPage page = find(criteria);
    ListingSearchView view =
        assembler.toSearchView(
            criteria,
            page,
            page.listings().stream().map(listing -> assembler.toView(listing, false)).toList());
    describe(response, servletRequest, locale, view.self(), view.alternateType());
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("listing/search", Map.of("page", view));
  }

  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<CollectionModel<EntityModel<ListingView>>> search(
      @RequestParam MultiValueMap<String, String> query,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBesideThePage(request, false);
    SearchCriteria criteria = SearchParameters.ofApi(query);
    ResultPage page = find(criteria);
    List<EntityModel<ListingView>> items =
        page.listings().stream().map(listing -> assembler.toModel(listing, false)).toList();
    ListingSearchView view =
        assembler.toSearchView(
            criteria, page, items.stream().map(EntityModel::getContent).toList());
    describe(response, servletRequest, locale, view.self(), MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.weak(0, view, selected, locale))) {
      return null;
    }
    List<Link> links = new ArrayList<>(List.of(Link.of(view.self(), IanaLinkRelations.SELF)));
    view.next().forEach(next -> links.add(Link.of(next, IanaLinkRelations.NEXT)));
    view.prev().forEach(prev -> links.add(Link.of(prev, IanaLinkRelations.PREV)));
    links.add(searchLinks.toTheSearch());
    return ResponseEntity.ok().contentType(selected).body(CollectionModel.of(items, links));
  }

  private ResultPage find(SearchCriteria criteria) {
    return listings.search(criteria, PAGE_SIZE).orElseThrow(SearchParameters::invalid);
  }

  // A 304 carries the headers of the 200 (RFC 9110, section 15.4.5): they are set before the check.
  private static void describe(
      HttpServletResponse response,
      HttpServletRequest request,
      Locale locale,
      String self,
      String otherType) {
    response.setHeader(
        HttpHeaders.CACHE_CONTROL,
        Credentials.cachePolicy(
            request, "public, max-age=30, s-maxage=60, stale-while-revalidate=30"));
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(
        HttpHeaders.LINK,
        Link.of(self, IanaLinkRelations.ALTERNATE).withType(otherType).toString());
  }
}
