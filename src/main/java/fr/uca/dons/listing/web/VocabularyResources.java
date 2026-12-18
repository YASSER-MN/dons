package fr.uca.dons.listing.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

/** The representations of the vocabularies: the lists of codes, the keywords, and their values. */
@Component
class VocabularyResources {

  /** The codes change only with a new release of the application. */
  static final String CODES_POLICY = "public, max-age=86400";

  /** The codes are enums and the keywords come from the listings: no version of their own. */
  private static final long VERSION = 0;

  private final MessageSource messages;
  private final Representations representations;
  private final Validators validators;

  VocabularyResources(
      MessageSource messages, Representations representations, Validators validators) {
    this.messages = messages;
    this.representations = representations;
    this.validators = validators;
  }

  CodeView code(String labelKeyPrefix, String code, String self, Locale locale) {
    return new CodeView(self, code, label(labelKeyPrefix, code, locale));
  }

  /** The label keys are those of the listing pages, which show the same codes. */
  CodeItemView codeItem(
      String labelKeyPrefix,
      String name,
      String code,
      String self,
      String collection,
      String listings,
      Locale locale) {
    return new CodeItemView(
        name, self, collection, listings, code, label(labelKeyPrefix, code, locale));
  }

  ModelAndView page(
      String template,
      VocabularyView view,
      String anonymousPolicy,
      CurrentUser reader,
      Locale locale,
      NativeWebRequest request) {
    describe(request, locale, view.self(), MediaTypes.HAL_JSON, anonymousPolicy);
    if (request.checkNotModified(validators.page(VERSION, view, locale, reader))) {
      return null;
    }
    return new ModelAndView(template, Map.of("page", view));
  }

  <E extends VocabularyView> ResponseEntity<CollectionModel<EntityModel<E>>> list(
      VocabularyListView<E> view,
      List<Link> pageLinks,
      String anonymousPolicy,
      Locale locale,
      NativeWebRequest request) {
    MediaType selected = selected(request);
    describe(request, locale, view.self(), MediaType.TEXT_HTML, anonymousPolicy);
    if (request.checkNotModified(validators.strong(VERSION, view, selected, locale))) {
      return null;
    }
    List<EntityModel<E>> items =
        view.items().stream().map(item -> EntityModel.of(item, Link.of(item.self()))).toList();
    return ResponseEntity.ok()
        .contentType(selected)
        .body(CollectionModel.of(items, Link.of(view.self())).add(pageLinks));
  }

  <V extends VocabularyItemView> ResponseEntity<EntityModel<V>> item(
      V view, String anonymousPolicy, Locale locale, NativeWebRequest request) {
    MediaType selected = selected(request);
    describe(request, locale, view.self(), MediaType.TEXT_HTML, anonymousPolicy);
    if (request.checkNotModified(validators.strong(VERSION, view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok()
        .contentType(selected)
        .body(
            EntityModel.of(
                view,
                Link.of(view.self()),
                Link.of(view.collection(), IanaLinkRelations.COLLECTION),
                Link.of(view.listings(), ListingsController.NAME)));
  }

  private static void describe(
      NativeWebRequest request,
      Locale locale,
      String self,
      MediaType alternate,
      String anonymousPolicy) {
    RepresentationHeaders.describe(
        request.getNativeResponse(HttpServletResponse.class),
        locale,
        Credentials.cachePolicy(
            request.getNativeRequest(HttpServletRequest.class), anonymousPolicy),
        self,
        alternate.toString());
  }

  private String label(String labelKeyPrefix, String code, Locale locale) {
    return messages.getMessage("listing." + labelKeyPrefix + "." + code, null, locale);
  }

  // A vocabulary holds no template, so it has no HAL-FORMS form.
  private MediaType selected(NativeWebRequest request) {
    return representations
        .select(request, false)
        .orElseThrow(() -> new IllegalStateException("The mapping accepted no type."));
  }
}
