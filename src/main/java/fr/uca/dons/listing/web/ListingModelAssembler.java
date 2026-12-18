package fr.uca.dons.listing.web;

import static fr.uca.dons.shared.web.AtomFeeds.xmlText;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.Cursor;
import fr.uca.dons.listing.application.ResultPage;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.AccountLinks;
import fr.uca.dons.shared.web.AtomFeeds;
import fr.uca.dons.shared.web.Choice;
import fr.uca.dons.shared.web.ConversationLinks;
import fr.uca.dons.shared.web.FavoriteLinks;
import fr.uca.dons.shared.web.FavoriteState;
import fr.uca.dons.shared.web.FormActions;
import fr.uca.dons.shared.web.InputRecordMetadata;
import fr.uca.dons.shared.web.LoginPage;
import fr.uca.dons.shared.web.LotLinks;
import fr.uca.dons.shared.web.MergePatch;
import fr.uca.dons.shared.web.PageLinks;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.SearchLinks;
import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
class ListingModelAssembler {

  private final AccountLinks accountLinks;
  private final FavoriteLinks favoriteLinks;
  private final FavoriteState favoriteState;
  private final SearchLinks searchLinks;
  private final LotLinks lotLinks;
  private final ConversationLinks conversationLinks;
  private final LoginPage loginPage;
  private final AtomFeeds atomFeeds;

  ListingModelAssembler(
      AccountLinks accountLinks,
      FavoriteLinks favoriteLinks,
      FavoriteState favoriteState,
      SearchLinks searchLinks,
      LotLinks lotLinks,
      ConversationLinks conversationLinks,
      LoginPage loginPage,
      AtomFeeds atomFeeds) {
    this.accountLinks = accountLinks;
    this.favoriteLinks = favoriteLinks;
    this.favoriteState = favoriteState;
    this.searchLinks = searchLinks;
    this.lotLinks = lotLinks;
    this.conversationLinks = conversationLinks;
    this.loginPage = loginPage;
    this.atomFeeds = atomFeeds;
  }

  String pageOf(UUID id) {
    return linkTo(methodOn(ListingController.class).page(id, null, null, null, null, null))
        .toUri()
        .toString();
  }

  ListingPageView toPageView(Listing listing, boolean isDonor, CurrentUser viewer) {
    return new ListingPageView(
        toView(listing, isDonor, viewer), loginToContactFor(listing, viewer));
  }

  /** After the login, the page of an available listing offers the contact with its donor. */
  private List<String> loginToContactFor(Listing listing, CurrentUser viewer) {
    if (viewer != null || listing.given()) {
      return List.of();
    }
    // The login follows a path of this site only, never an absolute URL (S-06).
    String target = URI.create(pageOf(listing.id())).getRawPath();
    return List.of(loginPage.leadingBackTo(target).toString());
  }

  ListingView toView(Listing listing, boolean isDonor, CurrentUser viewer) {
    return toView(listing, isDonor, viewer, favoriteOf(listing, viewer));
  }

  /** A viewer who does not keep the listing gets the template that adds it. */
  private ListingView toView(
      Listing listing, boolean isDonor, CurrentUser viewer, Optional<Favorite> favorite) {
    boolean hasTemplates = isDonor || favorite.filter(Favorite::isOffered).isPresent();
    return new ListingView(
        pageOf(listing.id()),
        Representations.pageAlternate(hasTemplates).toString(),
        accountLinks.ofTheProfile(listing.donorId()).toString(),
        collection(),
        isDonor,
        formOf(listing.id()),
        hasTemplates,
        favorite.map(mine -> mine.link().getHref()).stream().toList(),
        favorite.map(mine -> mine.form().getHref()).stream().toList(),
        favorite.filter(Favorite::isKept).isPresent(),
        lotCreateFormFor(listing, viewer),
        conversationFormFor(listing, isDonor, viewer),
        viewer == null ? List.of() : lotLinks.toTheOffersOf(listing.id()),
        listing.id(),
        listing.title(),
        listing.description(),
        listing.condition().code(),
        listing.zone().code(),
        listing.delivery().code(),
        listing.keywords().slugs(),
        listing.publishedAt(),
        listing.given());
  }

  private List<String> lotCreateFormFor(Listing listing, CurrentUser viewer) {
    return viewer == null || listing.given()
        ? List.of()
        : List.of(lotLinks.toTheCreateForm(viewer.id(), listing.id()));
  }

  private List<String> conversationFormFor(Listing listing, boolean isDonor, CurrentUser viewer) {
    return viewer == null || isDonor || listing.given()
        ? List.of()
        : List.of(conversationLinks.toTheFormAboutListing(listing.id()));
  }

  ListingFormView toForm(Listing listing) {
    return toForm(listing, ListingFormInput.of(listing), List.of());
  }

  /**
   * The form of the listing with other values in its fields, and the messages of its errors. A
   * field that the request left out shows empty: the template engine refuses to print null.
   */
  ListingFormView toForm(Listing listing, ListingFormInput values, List<String> errors) {
    return new ListingFormView(
        formOf(listing.id()),
        pageOf(listing.id()),
        FormActions.DELETE,
        listing.version(),
        !listing.given(),
        Objects.requireNonNullElse(values.title(), ""),
        ListingInput.TITLE_MAX_LENGTH,
        Objects.requireNonNullElse(values.description(), ""),
        ListingInput.DESCRIPTION_MAX_LENGTH,
        Choice.of(Arrays.stream(Condition.values()).map(Condition::code), values.condition()),
        Choice.of(Arrays.stream(Zone.values()).map(Zone::code), values.zone()),
        Choice.of(Arrays.stream(Delivery.values()).map(Delivery::code), values.delivery()),
        Objects.requireNonNullElse(values.keywords(), ""),
        Boolean.TRUE.equals(values.given()),
        !errors.isEmpty(),
        errors);
  }

  /**
   * The create form with these values in its fields, and the messages of its errors. A field that
   * the request left out shows empty: the template engine refuses to print null.
   */
  ListingCreateFormView toCreateForm(PublicationFormInput values, List<String> errors) {
    return new ListingCreateFormView(
        ListingCreateFormController.url().toString(),
        collection(),
        Objects.requireNonNullElse(values.title(), ""),
        ListingInput.TITLE_MAX_LENGTH,
        Objects.requireNonNullElse(values.description(), ""),
        ListingInput.DESCRIPTION_MAX_LENGTH,
        Choice.of(Arrays.stream(Condition.values()).map(Condition::code), values.condition()),
        Choice.of(Arrays.stream(Zone.values()).map(Zone::code), values.zone()),
        Choice.of(Arrays.stream(Delivery.values()).map(Delivery::code), values.delivery()),
        Objects.requireNonNullElse(values.keywords(), ""),
        !errors.isEmpty(),
        errors);
  }

  /**
   * An empty page has no edge, so it links to no page beside it. Only an authenticated user can
   * publish or save a search, so only such a user gets the links to the create form and to the save
   * form, and the page names HAL-FORMS, where the create template is.
   */
  ListingSearchView toSearchView(
      SearchCriteria criteria, ResultPage page, List<ListingView> listings, CurrentUser viewer) {
    boolean authenticated = viewer != null;
    return new ListingSearchView(
        searchOf(criteria, criteria.cursor()),
        Representations.pageAlternate(authenticated).toString(),
        MediaType.APPLICATION_ATOM_XML_VALUE,
        collection(),
        Objects.requireNonNullElse(criteria.text(), ""),
        SearchCriteria.TEXT_MAX_LENGTH,
        Choice.of(
            Arrays.stream(Zone.values()).map(Zone::code),
            criteria.zone() == null ? null : criteria.zone().code()),
        Choice.of(
            Arrays.stream(Condition.values()).map(Condition::code),
            criteria.condition() == null ? null : criteria.condition().code()),
        Choice.of(
            Arrays.stream(Delivery.values()).map(Delivery::code),
            criteria.delivery() == null ? null : criteria.delivery().code()),
        String.join(" ", criteria.keywords()),
        listings,
        pagination(criteria, page),
        authenticated ? List.of(ListingCreateFormController.url().toString()) : List.of(),
        authenticated
            ? List.of(
                searchLinks.toTheSaveForm(
                    viewer.id(), SearchParameters.query(criteria, null, null)))
            : List.of());
  }

  private static Pagination pagination(SearchCriteria criteria, ResultPage page) {
    return PageLinks.beside(
        page.listings(),
        page.hasNext(),
        page.hasPrevious(),
        (listing, direction) -> searchOf(criteria, new Cursor(listing.id(), direction)));
  }

  /**
   * An entry is named by a URN of its listing id (RFC 4122, section 3), which never changes. The
   * HAL-FORMS representation of the search exists only for a user who can publish.
   */
  ListingFeedView toFeed(SearchCriteria criteria, ResultPage page, boolean canPublish) {
    List<ListingFeedView.Entry> entries =
        page.listings().stream()
            .map(listing ->
                new ListingFeedView.Entry(
                    "urn:uuid:" + listing.id(),
                    xmlText(listing.title()),
                    DateTimeFormatter.ISO_INSTANT.format(listing.updatedAt()),
                    DateTimeFormatter.ISO_INSTANT.format(listing.publishedAt()),
                    pageOf(listing.id()),
                    xmlText(listing.description())))
            .toList();
    Instant updated =
        page.listings().stream()
            .map(Listing::updatedAt)
            .max(Instant::compareTo)
            .orElse(atomFeeds.emptyFeedUpdated());
    Pagination pagination = pagination(criteria, page);
    return new ListingFeedView(
        MediaType.APPLICATION_ATOM_XML_VALUE,
        MediaType.TEXT_HTML_VALUE,
        canPublish
            ? List.of(MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE)
            : List.of(MediaTypes.HAL_JSON_VALUE),
        searchOf(criteria, null),
        searchOf(criteria, criteria.cursor()),
        DateTimeFormatter.ISO_INSTANT.format(updated),
        pagination.next(),
        pagination.prev(),
        entries);
  }

  static String searchOf(SearchCriteria criteria, Cursor cursor) {
    return PageLinks.addressOf(
        cursor,
        Cursor::direction,
        edge -> edge.listingId().toString(),
        (after, before) ->
            linkTo(
                    methodOn(ListingsController.class)
                        .page(
                            SearchParameters.query(criteria, after, before),
                            null,
                            null,
                            null,
                            null,
                            null))
                .toUri()
                .toString());
  }

  private static String collection() {
    return linkTo(ListingsController.class).toUri().toString();
  }

  private static String formOf(UUID id) {
    return linkTo(methodOn(ListingFormController.class).form(id, null, null, null))
        .toUri()
        .toString();
  }

  /**
   * A filtered page has its query in its own URL, so the create template names the collection as
   * its target.
   */
  static Link withTheCreateTemplate(Link self) {
    return Affordances.of(self)
        .afford(HttpMethod.POST)
        .withInput(InputRecordMetadata.of(PublicationInput.class))
        .withInputMediaType(MediaType.APPLICATION_JSON)
        .withTarget(Link.of(collection()))
        .toLink();
  }

  /**
   * Each authenticated user, the donor included, has a favourite of the listing: a link when the
   * user keeps the listing, else a PUT template whose target is the favourite, which answers 404 to
   * a GET until the PUT creates it.
   */
  EntityModel<ListingView> toModel(Listing listing, boolean isDonor, CurrentUser viewer) {
    Optional<Favorite> favorite = favoriteOf(listing, viewer);
    ListingView view = toView(listing, isDonor, viewer, favorite);
    Link self =
        withTheEditTemplates(Link.of(view.self(), IanaLinkRelations.SELF), listing, isDonor);
    Optional<Link> offered = favorite.filter(Favorite::isOffered).map(Favorite::link);
    if (offered.isPresent()) {
      self =
          Affordances.of(self)
              .afford(HttpMethod.PUT)
              .withTarget(offered.get())
              .withName("favorite")
              .toLink();
    }
    EntityModel<ListingView> model =
        EntityModel.of(
            view,
            self,
            Link.of(view.author(), IanaLinkRelations.AUTHOR),
            Link.of(view.collection(), IanaLinkRelations.COLLECTION));
    favorite.filter(Favorite::isKept).map(Favorite::link).ifPresent(model::add);
    view.offers().forEach(offer -> model.add(Link.of(offer, LotLinks.LOT)));
    return model;
  }

  private static Link withTheEditTemplates(Link self, Listing listing, boolean isDonor) {
    if (isDonor && listing.given()) {
      return Affordances.of(self).afford(HttpMethod.DELETE).toLink();
    }
    if (isDonor) {
      return Affordances.of(self)
          .afford(HttpMethod.PUT)
          .withInput(InputRecordMetadata.of(ListingInput.class))
          .withInputMediaType(MediaType.APPLICATION_JSON)
          .andAfford(HttpMethod.PATCH)
          .withInput(InputRecordMetadata.of(ListingInput.class))
          .withInputMediaType(MediaType.parseMediaType(MergePatch.MEDIA_TYPE))
          .withName("patch")
          .andAfford(HttpMethod.DELETE)
          .withName("delete")
          .toLink();
    }
    return self;
  }

  private Optional<Favorite> favoriteOf(Listing listing, CurrentUser viewer) {
    return Optional.ofNullable(viewer)
        .map(user ->
            new Favorite(
                favoriteLinks.toTheFavorite(user.id(), listing.id()),
                favoriteLinks.toTheFavoriteForm(user.id(), listing.id()),
                favoriteState.isFavorite(user.id(), listing.id())));
  }

  private record Favorite(Link link, Link form, boolean isKept) {

    boolean isOffered() {
      return !isKept;
    }
  }
}
