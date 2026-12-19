package fr.uca.dons.search.web;

import fr.uca.dons.listing.web.CodeOptions;
import fr.uca.dons.shared.web.TemplateOptions;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;
import org.springframework.stereotype.Component;

/** A saved search filters by the same codes as the listings. */
@Component
class SearchCodeOptions implements TemplateOptions {

  @Override
  public HalFormsConfiguration addTo(HalFormsConfiguration configuration) {
    return CodeOptions.withCodes(configuration, SearchInput.class);
  }
}
