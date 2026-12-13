package fr.uca.dons.listing.web;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.application.ResultPage;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.hateoas.CollectionModel;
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
import org.springframework.util.MultiValueMap;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/listings")
class ListingsController {

  // An extension relation (RFC 8288, section 2.1.2): the curie of the site gives it its prefix.
  static final String NAME = "listings";

  private static final int PAGE_SIZE = 20;

  /** The listings change with each publication; the keywords too, so they share this policy. */
  static final String CACHE_POLICY = "public, max-age=30, s-maxage=60, stale-while-revalidate=30";

  private static final String ATOM_UTF_8 = MediaType.APPLICATION_ATOM_XML_VALUE + ";charset=UTF-8";

  private final ListingService listings;
  private final ListingModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final ListingLinks searchLinks;
  private final InputValidation inputValidation;

  ListingsController(
      ListingService listings,
      ListingModelAssembler assembler,
      Representations representations,
      Validators validators,
      ListingLinks searchLinks,
      InputValidation inputValidation) {
    this.listings = listings;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
    this.searchLinks = searchLinks;
    this.inputValidation = inputValidation;
  }

  /**
   * A collection carries no version of its own: its tag holds 0. A ModelAndView: the link builder
   * cannot record a call of a method that returns a String.
   */
  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @RequestParam MultiValueMap<String, String> query,
      @AuthenticationPrincipal CurrentUser user,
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
            page.listings().stream()
                .map(listing -> assembler.toView(listing, false, null))
                .toList(),
            user != null);
    RepresentationHeaders.describe(
        response,
        locale,
        Credentials.cachePolicy(servletRequest, CACHE_POLICY),
        view.self(),
        view.alternateType());
    response.addHeader(
        HttpHeaders.LINK, RepresentationHeaders.alternate(view.self(), view.feedType()));
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("listing/search", Map.of("page", view));
  }

  /**
   * The same page as the search, as an Atom feed. A view sets its own content type only when the
   * response has none, so the handler sets the charset of the feed.
   */
  @GetMapping(produces = MediaType.APPLICATION_ATOM_XML_VALUE)
  ModelAndView feed(
      @RequestParam MultiValueMap<String, String> query,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    SearchCriteria criteria = SearchParameters.ofApi(query);
    ListingFeedView feed = assembler.toFeed(criteria, find(criteria), user != null);
    RepresentationHeaders.describe(
        response,
        locale,
        Credentials.cachePolicy(servletRequest, CACHE_POLICY),
        feed.self(),
        feed.pageType());
    feed.apiTypes()
        .forEach(type ->
            response.addHeader(
                HttpHeaders.LINK, RepresentationHeaders.alternate(feed.self(), type)));
    if (request.checkNotModified(
        validators.weak(0, feed, MediaType.APPLICATION_ATOM_XML, locale))) {
      return null;
    }
    response.setContentType(ATOM_UTF_8);
    return new ModelAndView("listing/feed", Map.of("feed", feed));
  }

  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<CollectionModel<EntityModel<ListingView>>> search(
      @RequestParam MultiValueMap<String, String> query,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    boolean canPublish = user != null;
    MediaType selected =
        representations.selectBeside(
            request, canPublish, List.of(MediaType.TEXT_HTML, MediaType.APPLICATION_ATOM_XML));
    SearchCriteria criteria = SearchParameters.ofApi(query);
    ResultPage page = find(criteria);
    List<EntityModel<ListingView>> items =
        page.listings().stream().map(listing -> assembler.toModel(listing, false, null)).toList();
    ListingSearchView view =
        assembler.toSearchView(
            criteria, page, items.stream().map(EntityModel::getContent).toList(), canPublish);
    RepresentationHeaders.describe(
        response,
        locale,
        Credentials.cachePolicy(servletRequest, CACHE_POLICY),
        view.self(),
        MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.weak(0, view, selected, locale))) {
      return null;
    }
    Link self = Link.of(view.self(), IanaLinkRelations.SELF);
    List<Link> links =
        new ArrayList<>(
            List.of(canPublish ? ListingModelAssembler.withTheCreateTemplate(self) : self));
    view.next().forEach(next -> links.add(Link.of(next, IanaLinkRelations.NEXT)));
    view.prev().forEach(prev -> links.add(Link.of(prev, IanaLinkRelations.PREV)));
    links.add(searchLinks.toTheSearch());
    return ResponseEntity.ok().contentType(selected).body(CollectionModel.of(items, links));
  }

  /**
   * The tag describes the new representation (RFC 9110, sections 8.8 and 15.3.2), so the donor can
   * edit it with If-Match and no read first. No Content-Location: the body is not the collection.
   */
  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<ListingView>> publish(
      @RequestBody PublicationInput input,
      @AuthenticationPrincipal CurrentUser donor,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    // The new listing is the donor's, and the donor's representation holds the edit templates.
    boolean isDonor = true;
    MediaType selected =
        representations.selectBeside(request, isDonor, List.of(MediaType.TEXT_HTML));
    inputValidation.requireValid(input, request);
    Listing published = listings.publish(donor, input.toPublication());
    EntityModel<ListingView> model = assembler.toModel(published, isDonor, donor);
    ListingView view = model.getContent();
    return ResponseEntity.created(URI.create(view.self()))
        .contentType(selected)
        .cacheControl(CacheControl.noStore())
        .eTag(validators.strong(published.version(), view, selected, locale))
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .body(model);
  }

  private ResultPage find(SearchCriteria criteria) {
    return listings.search(criteria, PAGE_SIZE).orElseThrow(SearchParameters::invalid);
  }
}
