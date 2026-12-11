package fr.uca.dons.shared.web;

import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;

/**
 * The options of some properties of the HAL-FORMS templates. A feature package declares a bean, so
 * the shared configuration depends on no feature.
 */
public interface TemplateOptions {

  HalFormsConfiguration addTo(HalFormsConfiguration configuration);
}
