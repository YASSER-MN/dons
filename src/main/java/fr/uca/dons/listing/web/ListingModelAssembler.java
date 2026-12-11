package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.Cursor;
import fr.uca.dons.listing.application.Cursor.Direction;
import fr.uca.dons.listing.application.ResultPage;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.web.AccountLinks;
import fr.uca.dons.shared.web.InputRecordMetadata;
import fr.uca.dons.shared.web.Representations;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
class ListingModelAssembler {

  private final AccountLinks accountLinks;

  ListingModelAssembler(AccountLinks accountLinks) {
    this.accountLinks = accountLinks;
  }

  String pageOf(UUID id) {
    return linkTo(methodOn(ListingController.class).page(id, null, null, null, null, null))
        .toUri()
        .toString();
  }

  ListingView toView(Listing listing, boolean isDonor) {
    return new ListingView(
        pageOf(listing.id()),
        Representations.pageAlternate(isDonor).toString(),
        accountLinks.ofTheProfile(listing.donorId()).toString(),
        collection(),
        isDonor,
        formOf(listing.id()),
        listing.title(),
        listing.description(),
        listing.condition().code(),
        listing.zone().code(),
        listing.delivery().code(),
        listing.keywords().slugs(),
        listing.publishedAt(),
        listing.given());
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
        listing.version(),
        !listing.given(),
        Objects.requireNonNullElse(values.title(), ""),
        ListingInput.TITLE_MAX_LENGTH,
        Objects.requireNonNullElse(values.description(), ""),
        ListingInput.DESCRIPTION_MAX_LENGTH,
        choices(Arrays.stream(Condition.values()).map(Condition::code), values.condition()),
        choices(Arrays.stream(Zone.values()).map(Zone::code), values.zone()),
        choices(Arrays.stream(Delivery.values()).map(Delivery::code), values.delivery()),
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
        createForm(),
        Objects.requireNonNullElse(values.title(), ""),
        ListingInput.TITLE_MAX_LENGTH,
        Objects.requireNonNullElse(values.description(), ""),
        ListingInput.DESCRIPTION_MAX_LENGTH,
        choices(Arrays.stream(Condition.values()).map(Condition::code), values.condition()),
        choices(Arrays.stream(Zone.values()).map(Zone::code), values.zone()),
        choices(Arrays.stream(Delivery.values()).map(Delivery::code), values.delivery()),
        Objects.requireNonNullElse(values.keywords(), ""),
        !errors.isEmpty(),
        errors);
  }

  /**
   * An empty page has no edge, so it links to no page beside it. Only an authenticated user can
   * publish, so only such a user gets the link to the create form, and the page names HAL-FORMS,
   * where the create template is.
   */
  ListingSearchView toSearchView(
      SearchCriteria criteria, ResultPage page, List<ListingView> listings, boolean canPublish) {
    List<String> next =
        page.hasNext()
            ? List.of(
                searchOf(criteria, new Cursor(page.listings().getLast().id(), Direction.AFTER)))
            : List.of();
    List<String> prev =
        page.hasPrevious()
            ? List.of(
                searchOf(criteria, new Cursor(page.listings().getFirst().id(), Direction.BEFORE)))
            : List.of();
    return new ListingSearchView(
        searchOf(criteria, criteria.cursor()),
        Representations.pageAlternate(canPublish).toString(),
        collection(),
        Objects.requireNonNullElse(criteria.text(), ""),
        SearchParameters.TEXT_MAX_LENGTH,
        choices(
            Arrays.stream(Zone.values()).map(Zone::code),
            criteria.zone() == null ? null : criteria.zone().code()),
        choices(
            Arrays.stream(Condition.values()).map(Condition::code),
            criteria.condition() == null ? null : criteria.condition().code()),
        choices(
            Arrays.stream(Delivery.values()).map(Delivery::code),
            criteria.delivery() == null ? null : criteria.delivery().code()),
        String.join(" ", criteria.keywords()),
        listings,
        next,
        prev,
        canPublish ? List.of(createForm()) : List.of());
  }

  private static String searchOf(SearchCriteria criteria, Cursor cursor) {
    return linkTo(
            methodOn(ListingsController.class)
                .page(SearchParameters.query(criteria, cursor), null, null, null, null, null))
        .toUri()
        .toString();
  }

  private static String collection() {
    return linkTo(ListingsController.class).toUri().toString();
  }

  private static String formOf(UUID id) {
    return linkTo(methodOn(ListingFormController.class).form(id, null, null, null))
        .toUri()
        .toString();
  }

  private static String createForm() {
    return linkTo(methodOn(ListingCreateFormController.class).form(null, null)).toUri().toString();
  }

  private static List<ListingFormView.Choice> choices(Stream<String> codes, String selected) {
    return codes.map(code -> new ListingFormView.Choice(code, code.equals(selected))).toList();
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

  EntityModel<ListingView> toModel(Listing listing, boolean isDonor) {
    ListingView view = toView(listing, isDonor);
    Link self = Link.of(view.self(), IanaLinkRelations.SELF);
    if (isDonor && listing.given()) {
      self = Affordances.of(self).afford(HttpMethod.DELETE).toLink();
    } else if (isDonor) {
      self =
          Affordances.of(self)
              .afford(HttpMethod.PUT)
              .withInput(InputRecordMetadata.of(ListingInput.class))
              .withInputMediaType(MediaType.APPLICATION_JSON)
              .andAfford(HttpMethod.DELETE)
              .withName("delete")
              .toLink();
    }
    return EntityModel.of(
        view,
        self,
        Link.of(view.author(), IanaLinkRelations.AUTHOR),
        Link.of(view.collection(), IanaLinkRelations.COLLECTION));
  }
}
