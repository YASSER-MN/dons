package fr.uca.dons.shared.web;

import java.util.List;

/** The header of each page: the link to the root and the sections that the reader can open. */
record HeaderView(String root, List<Item> items) {

  /**
   * One link of the navigation.
   *
   * @param name the message key of its text
   * @param current the value of {@code aria-current}, or an empty list: a template has no condition
   */
  record Item(String name, String href, List<String> current) {}
}
