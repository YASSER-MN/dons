package fr.uca.dons.shared.web;

/**
 * The regular expressions of the path variables. Each mapping with an {@code {id}} variable uses
 * {@link #UUID}, so that a fixed segment such as {@code form} never matches the variable.
 */
public final class PathPatterns {

  /** A UUID in lower case only: each resource keeps one URL. */
  public static final String UUID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

  private PathPatterns() {}
}
