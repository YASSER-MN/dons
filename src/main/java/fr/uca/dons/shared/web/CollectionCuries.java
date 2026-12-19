package fr.uca.dons.shared.web;

import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

/**
 * Spring HATEOAS writes `curies` only when the collection itself has a prefixed relation. This
 * class adds it when only the items have one.
 */
@Component
class CollectionCuries implements RepresentationModelProcessor<CollectionModel<?>> {

  private final RelationCuries curies;

  CollectionCuries(RelationCuries curies) {
    this.curies = curies;
  }

  @Override
  public CollectionModel<?> process(CollectionModel<?> collection) {
    boolean onlyItemsHaveAPrefix =
        !hasPrefix(collection)
            && collection.getContent().stream()
                .anyMatch(item -> item instanceof RepresentationModel<?> model && hasPrefix(model));
    return onlyItemsHaveAPrefix ? collection.add(curies.definition()) : collection;
  }

  private boolean hasPrefix(RepresentationModel<?> model) {
    return model.getLinks().stream().anyMatch(link -> curies.getNamespacedRelFrom(link).isCuried());
  }
}
