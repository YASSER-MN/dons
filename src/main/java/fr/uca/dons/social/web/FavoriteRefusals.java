package fr.uca.dons.social.web;

import fr.uca.dons.social.application.FavoriteNotFound;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

final class FavoriteRefusals {

  private FavoriteRefusals() {}

  static <T> T lookUp(Supplier<T> lookup) {
    try {
      return lookup.get();
    } catch (FavoriteNotFound notFound) {
      throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    }
  }

  static void perform(Runnable write) {
    lookUp(() -> {
      write.run();
      return write;
    });
  }
}
