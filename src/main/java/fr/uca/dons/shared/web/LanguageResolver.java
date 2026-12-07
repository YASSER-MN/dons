package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;

/**
 * Selects French or English from the text of Accept-Language. It never reads the locale of the
 * servlet request: that one falls back to the language of the machine.
 */
@Component(DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
class LanguageResolver implements LocaleResolver {

  private static final List<Locale> SUPPORTED = List.of(Locale.FRENCH, Locale.ENGLISH);

  private final Locale fallback;

  LanguageResolver(@Value("${spring.web.locale}") Locale fallback) {
    this.fallback = fallback;
  }

  @Override
  public Locale resolveLocale(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
    if (header == null) {
      return fallback;
    }
    try {
      List<Locale.LanguageRange> acceptable =
          Locale.LanguageRange.parse(header).stream()
              .filter(range -> range.getWeight() > 0)
              .toList();
      Locale match = Locale.lookup(acceptable, SUPPORTED);
      return match == null ? fallback : match;
    } catch (IllegalArgumentException e) {
      return fallback;
    }
  }

  @Override
  public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
    throw new UnsupportedOperationException("The request header selects the language.");
  }
}
