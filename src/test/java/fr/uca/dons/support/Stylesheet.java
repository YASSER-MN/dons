package fr.uca.dons.support;

import java.nio.file.Path;
import org.springframework.http.MediaType;

public final class Stylesheet {

  public static final Path FILE = Path.of("src", "main", "resources", "stylesheet", "style.css");
  public static final MediaType MEDIA_TYPE = MediaType.parseMediaType("text/css");

  private Stylesheet() {}
}
