package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Req;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ResourcePathTest {

  /** The fixed segments that name one thing, not a collection (H-14). */
  private static final Set<String> NOUNS = Set.of("me", "form", "login", "logout", "style");

  private final Contract contract = new Contract("");

  @Test
  @Req("H-14")
  void namesEachCollectionOfTheContractWithAPluralNoun() {
    List<String> paths = contract.all().stream().map(Contract::pathPattern).toList();
    Set<String> collections = collectionNames();

    assertThat(paths.stream().flatMap(path -> misnamedSegments(path, collections).stream()))
        .as("fixed segments that are neither a plural collection name nor %s", NOUNS)
        .isEmpty();
  }

  private List<String> misnamedSegments(String path, Set<String> collections) {
    List<String> segments = List.of(path.substring(1).split("/"));
    return IntStream.range(0, segments.size())
        .filter(index -> !segments.get(index).isEmpty() && !isVariable(segments.get(index)))
        .filter(index -> !NOUNS.contains(segments.get(index)))
        .filter(index -> {
          String segment = segments.get(index);
          boolean namesACollection =
              collections.contains(segment)
                  || (index + 1 < segments.size() && isVariable(segments.get(index + 1)));
          return !(namesACollection && segment.endsWith("s"));
        })
        .mapToObj(index -> path + " -> " + segments.get(index))
        .toList();
  }

  /** The rows whose name is the last segment of their own path, such as {@code /zones}. */
  private Set<String> collectionNames() {
    return contract.all().stream()
        .filter(row -> Contract.pathPattern(row).endsWith("/" + row.name()))
        .map(Contract.Resource::name)
        .collect(Collectors.toSet());
  }

  private static boolean isVariable(String segment) {
    return segment.startsWith("{");
  }
}
