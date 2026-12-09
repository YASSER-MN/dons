package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** The Link header values that a 406 gives: one for each representation of the resource. */
final class AlternateLinks {

  private AlternateLinks() {}

  /**
   * Spring MVC lists the media types of the resource in the Accept header of the exception that
   * refuses the request.
   */
  static List<String> of(HttpServletRequest request, HttpHeaders ofTheRefusal) {
    String url = ServletUriComponentsBuilder.fromRequestUri(request).toUriString();
    return ofTheRefusal.getAccept().stream()
        .map(type -> Link.of(url, IanaLinkRelations.ALTERNATE).withType(type.toString()).toString())
        .toList();
  }
}
