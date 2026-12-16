package fr.uca.dons.support;

import org.springframework.web.util.UriComponentsBuilder;

public final class Urls {

  private Urls() {}

  /** The id at the end of the URL of a resource. */
  public static String lastSegment(String url) {
    return UriComponentsBuilder.fromUriString(url).build().getPathSegments().getLast();
  }
}
