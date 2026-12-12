package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.uca.dons.shared.web.ListingLinks;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.TemplateVariable;
import org.springframework.hateoas.TemplateVariables;
import org.springframework.hateoas.UriTemplate;
import org.springframework.stereotype.Component;

@Component
class SearchLinks implements ListingLinks {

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

  @Override
  public List<Link> toTheVocabularies() {
    return List.of(
        linkTo(KeywordController.class).withRel(KeywordController.NAME),
        linkTo(ZoneController.class).withRel(ZoneController.NAME),
        linkTo(ConditionController.class).withRel(ConditionController.NAME),
        linkTo(DeliveryController.class).withRel(DeliveryController.NAME));
  }
}
