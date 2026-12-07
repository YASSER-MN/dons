package fr.uca.dons.shared.web;

import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.http.HttpMethod;

/** The methods of a resource, as the Allow header of a 405 lists them. */
final class AllowedMethods {

  private AllowedMethods() {}

  /**
   * Completes the methods that have a handler with the methods that Spring MVC answers by itself:
   * HEAD where GET exists, and OPTIONS everywhere. The answer to OPTIONS gives the same list.
   */
  static Set<HttpMethod> complete(Set<HttpMethod> handled) {
    Set<HttpMethod> methods = new LinkedHashSet<>(handled);
    if (methods.contains(HttpMethod.GET)) {
      methods.add(HttpMethod.HEAD);
    }
    methods.add(HttpMethod.OPTIONS);
    return methods;
  }
}
