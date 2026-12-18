package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.NodeList;

class ReportTest {

  private static final Path REPORT = Path.of("docs", "report", "rapport.adoc");
  private static final Path DATA_MODEL = Path.of("docs", "report", "modele-donnees.svg");
  private static final Path COMMON_MIGRATIONS =
      Path.of("src", "main", "resources", "db", "migration", "common");
  private static final Pattern CREATE_TABLE = Pattern.compile("(?m)^create table (\\w+) \\(");

  @Test
  @Req("L-05")
  void namesTheAuthor() throws IOException {
    List<String> lines = Files.readAllLines(REPORT);

    assertThat(lines.get(0)).startsWith("= ");
    assertThat(lines.get(1)).isEqualTo("Yasser Mounim");
  }

  @Test
  @Req("L-05")
  void includesTheResourceTable() throws IOException {
    assertThat(Files.readAllLines(REPORT)).contains("include::ressources.adoc[]");
  }

  @Test
  void dataModelNamesEveryTable() throws Exception {
    List<String> tables = createdTables();

    assertThat(tables).isNotEmpty();
    assertThat(textsOfDataModel()).containsAll(tables);
  }

  private static List<String> createdTables() throws IOException {
    List<String> tables = new ArrayList<>();
    try (Stream<Path> files = Files.list(COMMON_MIGRATIONS)) {
      for (Path file : files.toList()) {
        Matcher match = CREATE_TABLE.matcher(Files.readString(file));
        while (match.find()) {
          tables.add(match.group(1));
        }
      }
    }
    return tables;
  }

  private static Set<String> textsOfDataModel() throws Exception {
    NodeList texts =
        DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(DATA_MODEL.toFile())
            .getElementsByTagName("text");
    Set<String> contents = new HashSet<>();
    for (int index = 0; index < texts.getLength(); index++) {
      contents.add(texts.item(index).getTextContent());
    }
    return contents;
  }
}
