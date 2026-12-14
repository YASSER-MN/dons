package fr.uca.dons.search.web;

import fr.uca.dons.search.application.SearchNotFound;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

final class SearchRefusals {

  private SearchRefusals() {}

  static <T> T lookUp(Supplier<T> lookup) {
    try {
      return lookup.get();
    } catch (SearchNotFound notFound) {
      throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    }
  }

  static void lookUp(Runnable check) {
    lookUp(() -> {
      check.run();
      return null;
    });
  }
}
