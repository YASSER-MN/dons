package fr.uca.dons.support;

import fr.uca.dons.support.Contract.Resource;
import java.util.Arrays;
import java.util.SortedSet;
import java.util.TreeSet;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/** The {@code Allow} header (RFC 9110, section 10.2.1) as a sorted set of method names. */
public final class AllowHeader {

  private AllowHeader() {}

  /** The methods that an answer names. The header is a list, so it can come as several fields. */
  public static SortedSet<String> of(Http.Response response) {
    SortedSet<String> methods = new TreeSet<>();
    for (String value : response.headerValues(HttpHeaders.ALLOW)) {
      Arrays.stream(value.split(",")).map(String::trim).forEach(methods::add);
    }
    return methods;
  }

  /** The methods of a row, and OPTIONS, which every resource of the application answers. */
  public static SortedSet<String> of(Resource resource) {
    SortedSet<String> methods = new TreeSet<>();
    resource.methods().forEach(method -> methods.add(method.name()));
    methods.add(HttpMethod.OPTIONS.name());
    return methods;
  }
}
