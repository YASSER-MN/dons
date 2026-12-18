package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.PathPatterns;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/deliveries")
class DeliveryController {

  static final String NAME = "deliveries";

  private static final String LABEL_KEY_PREFIX = "delivery";

  private final VocabularyResources resources;

  DeliveryController(VocabularyResources resources) {
    this.resources = resources;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @AuthenticationPrincipal CurrentUser reader, Locale locale, NativeWebRequest request) {
    return resources.page(
        "listing/codes", codes(locale), VocabularyResources.CODES_POLICY, reader, locale, request);
  }

  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<CollectionModel<EntityModel<CodeView>>> list(
      Locale locale, NativeWebRequest request) {
    return resources.list(
        codes(locale), List.of(), VocabularyResources.CODES_POLICY, locale, request);
  }

  @GetMapping(path = "/{code:" + PathPatterns.WORD_CODE + "}", produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView codePage(
      @PathVariable String code,
      @AuthenticationPrincipal CurrentUser reader,
      Locale locale,
      NativeWebRequest request) {
    return resources.page(
        "listing/code",
        item(find(code), locale),
        VocabularyResources.CODES_POLICY,
        reader,
        locale,
        request);
  }

  @GetMapping(
      path = "/{code:" + PathPatterns.WORD_CODE + "}",
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<CodeItemView>> show(
      @PathVariable String code, Locale locale, NativeWebRequest request) {
    return resources.item(
        item(find(code), locale), VocabularyResources.CODES_POLICY, locale, request);
  }

  private CodeListView codes(Locale locale) {
    return new CodeListView(
        NAME,
        collection(),
        Arrays.stream(Delivery.values())
            .map(delivery ->
                resources.code(LABEL_KEY_PREFIX, delivery.code(), self(delivery), locale))
            .toList());
  }

  private CodeItemView item(Delivery delivery, Locale locale) {
    SearchCriteria filter = new SearchCriteria(null, null, null, delivery, List.of(), null);
    return resources.codeItem(
        LABEL_KEY_PREFIX,
        NAME,
        delivery.code(),
        self(delivery),
        collection(),
        ListingModelAssembler.searchOf(filter, null),
        locale);
  }

  private static String self(Delivery delivery) {
    return linkTo(methodOn(DeliveryController.class).show(delivery.code(), null, null))
        .toUri()
        .toString();
  }

  private static String collection() {
    return linkTo(DeliveryController.class).toUri().toString();
  }

  private static Delivery find(String code) {
    return Arrays.stream(Delivery.values())
        .filter(delivery -> delivery.code().equals(code))
        .findFirst()
        .orElseThrow(() -> new ErrorResponseException(HttpStatus.NOT_FOUND));
  }
}
