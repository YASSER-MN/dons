package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.web.ListingLinks;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.TemplateVariable;
import org.springframework.hateoas.TemplateVariables;
import org.springframework.hateoas.UriTemplate;
import org.springframework.stereotype.Component;

@Component
class ListingFeatureLinks implements ListingLinks {

  @Override
  public Link toTheListings() {
    return linkTo(ListingsController.class).withRel(ListingsController.NAME);
  }

  /** The explode modifier on `keyword` repeats the parameter for each keyword (RFC 6570, 3.2.8). */
  @Override
  public Link toTheSearch() {
    return Link.of(
        UriTemplate.of(
            linkTo(ListingsController.class).toUri().toString(),
            new TemplateVariables(
                TemplateVariable.requestParameter(SearchParameters.TEXT),
                TemplateVariable.requestParameter(SearchParameters.ZONE),
                TemplateVariable.requestParameter(SearchParameters.KEYWORD).composite(),
                TemplateVariable.requestParameter(SearchParameters.CONDITION),
                TemplateVariable.requestParameter(SearchParameters.DELIVERY))),
        IanaLinkRelations.SEARCH);
  }

  /** A variable that the map leaves out is absent from the expanded link (RFC 6570, 3.2.1). */
  @Override
  public Link toTheResults(
      String text, String zone, String condition, String delivery, List<String> keywords) {
    Map<String, Object> values = new HashMap<>();
    putPresent(values, SearchParameters.TEXT, text);
    putPresent(values, SearchParameters.ZONE, zone);
    putPresent(values, SearchParameters.CONDITION, condition);
    putPresent(values, SearchParameters.DELIVERY, delivery);
    if (!keywords.isEmpty()) {
      values.put(SearchParameters.KEYWORD, keywords);
    }
    return toTheSearch().expand(values);
  }

  private static void putPresent(Map<String, Object> values, String name, String value) {
    if (value != null) {
      values.put(name, value);
    }
  }

  @Override
  public List<Link> toTheVocabularies() {
    return List.of(
        linkTo(KeywordController.class).withRel(KeywordController.NAME),
        linkTo(ZoneController.class).withRel(ZoneController.NAME),
        linkTo(ConditionController.class).withRel(ConditionController.NAME),
        linkTo(DeliveryController.class).withRel(DeliveryController.NAME));
  }

  @Override
  public Link toTheListing(UUID id, LinkRelation relation) {
    return linkTo(methodOn(ListingController.class).page(id, null, null, null, null, null))
        .withRel(relation);
  }

  @Override
  public URI ofTheCreateForm() {
    return ListingCreateFormController.url();
  }
}
