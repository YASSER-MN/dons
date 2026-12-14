package fr.uca.dons.shared.web;

import java.util.List;
import java.util.stream.Stream;

/** One option of a select: the page takes the label of the code from the bundle. */
public record Choice(String code, boolean selected) {

  public static List<Choice> of(Stream<String> codes, String selected) {
    return codes.map(code -> new Choice(code, code.equals(selected))).toList();
  }
}
