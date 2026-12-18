package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.PackagedApplication;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.w3c.dom.NodeList;

/**
 * Compares the README with the build, the configuration, the contract and the demo accounts. It
 * reads db/seed, which a test may not depend on otherwise: the README is about that data.
 */
class ReadmeTest {

  private static final Path README = Path.of("README.md");
  private static final Path BUILD = Path.of("pom.xml");
  private static final Path WRAPPER = Path.of("mvnw");
  private static final Path RESOURCES = Path.of("src", "main", "resources");
  private static final Path CONFIGURATION = RESOURCES.resolve("application.yml");
  private static final Path DEMO_USERS = RESOURCES.resolve(Path.of("db", "seed", "R__users.sql"));

  private static final String BUILD_FOLDER = "target";

  private static final Pattern CODE_BLOCK = Pattern.compile("(?ms)^```\\w*\\n(.*?)^```$");
  private static final Pattern INLINE_CODE = Pattern.compile("`([^`\\n]+)`");

  /** PowerShell commands hold backslashes, which only Windows reads as separators. */
  private static final Pattern PATH = Pattern.compile("[\\w./\\\\-]*[./\\\\][\\w./\\\\-]*");

  /** The archive holds this file next to the project folder, so the project cannot show it. */
  private static final String ARCHIVED_REPORT = "rapport.pdf";

  private static final Pattern MAVEN =
      Pattern.compile("\\./mvnw (?<goal>[\\w:-]+)(?: -P(?<profile>\\S+))?");
  private static final Pattern JAVA =
      Pattern.compile(
          "(?:SPRING_PROFILES_ACTIVE=(?<profile>\\S+) )?java -jar (?<jar>\\S+)(?: --server\\.port=\\d+)?");
  private static final Pattern CURL =
      Pattern.compile("curl -H 'Accept: (?<type>[^']+)' (?<url>\\S+)");

  private static final Pattern DEFAULT_PROFILE = Pattern.compile("profil par défaut est `(\\w+)`");
  private static final Pattern VARIABLE = Pattern.compile("\\b(DONS_\\w+)");
  private static final Pattern ACCOUNT_ROWS =
      Pattern.compile("\\| Compte \\| Mot de passe \\|\\n\\|[-|]+\\n((?:\\|.*\\n)+)");
  private static final Pattern ACCOUNT = Pattern.compile("\\| `([^`]+)` \\| `([^`]+)` \\|");

  private static final Pattern CONFIGURED_DEFAULT = Pattern.compile("profiles:\\s+default: (\\w+)");
  private static final Pattern CONFIGURED_PROFILE = Pattern.compile("on-profile: (\\w+)");
  private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{(\\w+)}");
  private static final Pattern SEED_USER =
      Pattern.compile("'(\\w+)', '[^']*',\\s+'(\\{bcrypt}[^']+)'");

  @Test
  void holdsOnlyCommandsOfAKnownForm() throws IOException {
    assertThat(commands())
        .isNotEmpty()
        .allMatch(command ->
            Stream.of(MAVEN, JAVA, CURL).anyMatch(form -> form.matcher(command).matches()));
  }

  @Test
  void theMavenWrapperIsExecutable() {
    assertThat(WRAPPER).isExecutable();
  }

  @Test
  void mavenGoalsBelongToTheBuild() throws Exception {
    List<String> plugins = build("//plugin/artifactId");

    assertThat(inCommands(MAVEN, "goal"))
        .allMatch(goal ->
            goal.equals("verify") || plugins.contains(goal.split(":")[0] + "-maven-plugin"));
  }

  @Test
  void mavenProfilesExist() throws Exception {
    assertThat(build("/project/profiles/profile/id")).containsAll(inCommands(MAVEN, "profile"));
  }

  /** The tests run before the build writes its outputs, so these are compared by name. */
  @Test
  void everyPathExists() throws Exception {
    List<String> paths = new ArrayList<>(inCommands(JAVA, "jar"));
    all(INLINE_CODE, prose()).stream()
        .filter(code -> PATH.matcher(code).matches() && !code.equals(ARCHIVED_REPORT))
        .map(code -> code.replace('\\', '/'))
        .forEach(paths::add);
    List<Path> outputs = List.of(PackagedApplication.JAR, Path.of(report()));

    assertThat(paths)
        .allMatch(path ->
            path.startsWith(BUILD_FOLDER + "/")
                ? outputs.contains(Path.of(path))
                : Files.exists(Path.of(path)));
  }

  @Test
  void namesTheVariablesOfTheProdProfile() throws IOException {
    String prod =
        Stream.of(Files.readString(CONFIGURATION).split("(?m)^---$"))
            .filter(section -> section.contains("on-profile: prod"))
            .findFirst()
            .orElseThrow();

    assertThat(all(VARIABLE, Files.readString(README)))
        .containsExactlyInAnyOrderElementsOf(all(PLACEHOLDER, prod));
  }

  @Test
  void selectsAProfileOfTheConfiguration() throws IOException {
    assertThat(all(CONFIGURED_PROFILE, Files.readString(CONFIGURATION)))
        .containsAll(inCommands(JAVA, "profile"));
  }

  @Test
  void namesTheDefaultProfile() throws IOException {
    assertThat(all(DEFAULT_PROFILE, prose()))
        .isEqualTo(all(CONFIGURED_DEFAULT, Files.readString(CONFIGURATION)));
  }

  @Test
  void asksForAMediaTypeOfTheRoot() throws IOException {
    List<MediaType> types =
        inCommands(CURL, "type").stream().map(MediaType::parseMediaType).toList();

    assertThat(new Contract("").resource("root").media()).containsAll(types);
  }

  @Test
  void sendsTheRequestToTheRoot() throws IOException {
    assertThat(inCommands(CURL, "url"))
        .extracting(url -> URI.create(url).getPath())
        .containsOnly(new Contract("").path("root"));
  }

  @Test
  void namesEachDemoAccount() throws IOException {
    assertThat(accounts()).containsOnlyKeys(seed().keySet());
  }

  @Test
  void demoPasswordsMatchTheSeed() throws IOException {
    PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    Map<String, String> hashes = seed();

    assertThat(accounts())
        .allSatisfy(
            (name, password) -> assertThat(encoder.matches(password, hashes.get(name))).isTrue());
  }

  private static List<String> commands() throws IOException {
    return all(CODE_BLOCK, Files.readString(README)).stream().flatMap(String::lines).toList();
  }

  private static String prose() throws IOException {
    return CODE_BLOCK.matcher(Files.readString(README)).replaceAll("");
  }

  private static List<String> inCommands(Pattern form, String group) throws IOException {
    List<String> values =
        commands().stream()
            .map(form::matcher)
            .filter(Matcher::matches)
            .map(match -> match.group(group))
            .filter(Objects::nonNull)
            .toList();
    assertThat(values).as("%s in the commands", group).isNotEmpty();
    return values;
  }

  private static List<String> all(Pattern pattern, String text) {
    List<String> values = pattern.matcher(text).results().map(result -> result.group(1)).toList();
    assertThat(values).as("matches of %s", pattern).isNotEmpty();
    return values;
  }

  private static Map<String, String> accounts() throws IOException {
    String rows = String.join("", all(ACCOUNT_ROWS, Files.readString(README)));
    assertThat(rows.lines()).allMatch(row -> ACCOUNT.matcher(row).matches());
    return pairs(ACCOUNT, rows);
  }

  private static Map<String, String> seed() throws IOException {
    return pairs(SEED_USER, Files.readString(DEMO_USERS));
  }

  /** Throws on a name that occurs twice, as {@code Collectors.toMap} does without a merge. */
  private static Map<String, String> pairs(Pattern pattern, String text) {
    Map<String, String> pairs =
        pattern
            .matcher(text)
            .results()
            .collect(Collectors.toMap(result -> result.group(1), result -> result.group(2)));
    assertThat(pairs).as("matches of %s", pattern).isNotEmpty();
    return pairs;
  }

  private static String report() throws Exception {
    String configuration = "//execution[id='report-pdf']/configuration/";
    String folder =
        build(configuration + "outputDirectory")
            .get(0)
            .replace("${project.build.directory}", BUILD_FOLDER);
    String source = build(configuration + "sourceDocumentName").get(0);
    return folder + "/" + source.replace(".adoc", ".pdf");
  }

  private static List<String> build(String expression) throws Exception {
    NodeList nodes =
        (NodeList)
            XPathFactory.newInstance()
                .newXPath()
                .evaluate(
                    expression,
                    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(BUILD.toFile()),
                    XPathConstants.NODESET);
    List<String> values = new ArrayList<>();
    for (int index = 0; index < nodes.getLength(); index++) {
      values.add(nodes.item(index).getTextContent());
    }
    assertThat(values).as("%s in the POM", expression).isNotEmpty();
    return values;
  }
}
