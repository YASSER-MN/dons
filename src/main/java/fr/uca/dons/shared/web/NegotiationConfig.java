package fr.uca.dons.shared.web;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.hateoas.config.EnableHypermediaSupport.HypermediaType;
import org.springframework.hateoas.mediatype.MessageResolver;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;
import org.springframework.http.MediaType;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.accept.ContentNegotiationStrategy;
import org.springframework.web.accept.HeaderContentNegotiationStrategy;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableHypermediaSupport(type = {HypermediaType.HAL, HypermediaType.HAL_FORMS})
class NegotiationConfig implements WebMvcConfigurer {

  /**
   * The titles and prompts of the form templates, from the bundle `rest-messages`, and the labels
   * of the options, from the bundle `messages` of the pages. A missing language gives the default
   * bundle, never the locale of the machine.
   */
  @Bean
  @Primary
  MessageResolver formTemplateMessages() {
    ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
    messages.setBasenames("rest-messages", "messages");
    messages.setDefaultCharset(StandardCharsets.UTF_8);
    messages.setFallbackToSystemLocale(false);
    return MessageResolver.of(messages);
  }

  /** The first template of a document gets the key `default`. A later one keeps its own name. */
  @Bean
  HalFormsConfiguration formTemplates(List<TemplateOptions> options) {
    HalFormsConfiguration configuration =
        new HalFormsConfiguration().withDefaultSingleTemplate(true);
    for (TemplateOptions each : options) {
      configuration = each.addTo(configuration);
    }
    return configuration;
  }

  @Override
  public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
    configurer.strategies(List.of(new WildcardMeansHypermedia()));
  }

  /**
   * Puts HAL-FORMS and HAL, with the same quality, in front of the best wildcard range. A client
   * that states no preference then gets hypermedia JSON, and a browser still gets HTML.
   */
  static final class WildcardMeansHypermedia implements ContentNegotiationStrategy {

    /** Spring refuses to sort a longer list of media types, and a view resolver sorts this one. */
    private static final int SORT_LIMIT = 50;

    private final HeaderContentNegotiationStrategy header = new HeaderContentNegotiationStrategy();

    @Override
    public List<MediaType> resolveMediaTypes(NativeWebRequest request)
        throws HttpMediaTypeNotAcceptableException {
      List<MediaType> ranges = new ArrayList<>();
      boolean expanded = false;
      for (MediaType range : header.resolveMediaTypes(request)) {
        if (range.isWildcardType() && !expanded) {
          ranges.add(MediaTypes.HAL_FORMS_JSON.copyQualityValue(range));
          ranges.add(MediaTypes.HAL_JSON.copyQualityValue(range));
          expanded = true;
        }
        ranges.add(range);
      }
      if (ranges.size() > SORT_LIMIT) {
        throw new HttpMediaTypeNotAcceptableException("The Accept header holds too many ranges.");
      }
      return ranges;
    }
  }
}
