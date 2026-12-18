package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Req;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.BootstrapWith;

class ResourceTestsTest {

  /** The simple names of two test classes: those of other packages are package-private. */
  private record ResourceTests(String functional, String unit) {}

  /** A form page names the unit test of the rules behind its form. */
  private static final Map<String, ResourceTests> TESTS =
      Map.ofEntries(
          Map.entry("root", new ResourceTests("RootRepresentationTest", "TemplateLambdasTest")),
          Map.entry("users", new ResourceTests("RegistrationApiTest", "UsernameTest")),
          Map.entry("user-create-form", new ResourceTests("RegistrationFormTest", "UsernameTest")),
          Map.entry("user", new ResourceTests("UserProfileTest", "UserTest")),
          Map.entry("me", new ResourceTests("MeTest", "AuthenticatedUserTest")),
          Map.entry("login", new ResourceTests("LoginTest", "RedirectTargetTest")),
          Map.entry("logout", new ResourceTests("LogoutTest", "CsrfExemptionTest")),
          Map.entry("listings", new ResourceTests("ListingSearchTest", "SearchParametersTest")),
          Map.entry(
              "listing-create-form",
              new ResourceTests("ListingCreateFormTest", "ListingServiceTest")),
          Map.entry("listing", new ResourceTests("ListingRepresentationTest", "ListingTest")),
          Map.entry("listing-edit-form", new ResourceTests("ListingFormTest", "ListingTest")),
          Map.entry("keywords", new ResourceTests("KeywordTest", "KeywordsTest")),
          Map.entry("keyword", new ResourceTests("KeywordTest", "KeywordsTest")),
          Map.entry("zones", new ResourceTests("CodeVocabularyTest", "ZoneTest")),
          Map.entry("zone", new ResourceTests("CodeVocabularyTest", "ZoneTest")),
          Map.entry("conditions", new ResourceTests("CodeVocabularyTest", "ConditionTest")),
          Map.entry("condition", new ResourceTests("CodeVocabularyTest", "ConditionTest")),
          Map.entry("deliveries", new ResourceTests("CodeVocabularyTest", "DeliveryTest")),
          Map.entry("delivery", new ResourceTests("CodeVocabularyTest", "DeliveryTest")),
          Map.entry("favorites", new ResourceTests("FavoritesApiTest", "FavoriteCursorTokenTest")),
          Map.entry("favorite", new ResourceTests("FavoriteApiTest", "FavoriteServiceTest")),
          Map.entry("favorite-form", new ResourceTests("FavoriteFormTest", "FavoriteServiceTest")),
          Map.entry("searches", new ResourceTests("SearchesApiTest", "SearchInputTest")),
          Map.entry(
              "search-create-form",
              new ResourceTests("SearchCreateFormTest", "SearchParametersTest")),
          Map.entry("search", new ResourceTests("SearchApiTest", "SearchInputTest")),
          Map.entry(
              "search-edit-form",
              new ResourceTests("SearchEditFormTest", "SearchEditFormInputTest")),
          Map.entry("notifications", new ResourceTests("NotificationsApiTest", "NotificationTest")),
          Map.entry(
              "notification", new ResourceTests("NotificationApiTest", "NotificationServiceTest")),
          Map.entry("lots", new ResourceTests("LotsApiTest", "LotTest")),
          Map.entry("lot-create-form", new ResourceTests("LotCreateFormTest", "LotChoiceTest")),
          Map.entry("lot", new ResourceTests("LotApiTest", "LotTest")),
          Map.entry("lot-item", new ResourceTests("LotItemApiTest", "LotTest")),
          Map.entry("lot-edit-form", new ResourceTests("LotEditFormTest", "LotTest")),
          Map.entry(
              "user-conversations",
              new ResourceTests("UserConversationsApiTest", "ConversationCursorTokenTest")),
          Map.entry(
              "conversations", new ResourceTests("ConversationCreationTest", "NamedSubjectTest")),
          Map.entry(
              "conversation-create-form",
              new ResourceTests("ConversationCreateFormTest", "NamedSubjectTest")),
          Map.entry("conversation", new ResourceTests("ConversationApiTest", "ConversationTest")),
          Map.entry("messages", new ResourceTests("MessagesApiTest", "ConversationTest")),
          Map.entry("message", new ResourceTests("MessageApiTest", "ConversationTest")),
          Map.entry(
              "message-create-form",
              new ResourceTests("MessageCreateFormTest", "ConversationTest")),
          Map.entry("relation", new ResourceTests("RelationTest", "MessageBundlesTest")),
          Map.entry("problem", new ResourceTests("ProblemTypeTest", "ProblemTypesTest")),
          Map.entry("style", new ResourceTests("StyleTest", "StylesheetTest")));

  private static final JavaClasses CLASSES = new ClassFileImporter().importPackages("fr.uca.dons");

  @Test
  @Req("L-03")
  void namesTheTestsOfEveryResourceOfTheContract() {
    assertThat(TESTS.keySet())
        .containsExactlyInAnyOrderElementsOf(
            new Contract("").all().stream().map(Contract.Resource::name).toList());
  }

  @Test
  @Req("L-03")
  void everyResourceHasAFunctionalTestThatNamesItsPath() throws IOException {
    List<String> faults = new ArrayList<>();
    for (Map.Entry<String, ResourceTests> row : TESTS.entrySet()) {
      JavaClass test = testClass(row.getValue().functional());
      if (!test.isAssignableTo(FunctionalTest.class)) {
        faults.add(row.getKey() + ": " + test.getSimpleName() + " is no functional test");
      }
      if (!callOfThePath(row.getKey()).matcher(source(test)).find()) {
        faults.add(row.getKey() + ": " + test.getSimpleName() + " never names its path");
      }
    }

    assertThat(faults).isEmpty();
  }

  @Test
  @Req("L-03")
  void everyResourceHasAUnitTestThatStartsNoSpring() {
    List<String> faults = new ArrayList<>();
    TESTS.forEach((row, tests) -> {
      JavaClass test = testClass(tests.unit());
      if (!holdsATest(test)) {
        faults.add(row + ": " + tests.unit() + " holds no test");
      }
      if (startsSpring(test)) {
        faults.add(row + ": " + tests.unit() + " starts Spring");
      }
    });

    assertThat(faults).isEmpty();
  }

  private static JavaClass testClass(String simpleName) {
    return CLASSES.stream()
        .filter(type -> type.getSimpleName().equals(simpleName))
        .findFirst()
        .orElseThrow(() -> new NoSuchElementException("No test class " + simpleName));
  }

  /** The formatter can break the line after the parenthesis. */
  private static Pattern callOfThePath(String row) {
    return Pattern.compile("contract\\.path\\(\\s*\"" + Pattern.quote(row) + "\"");
  }

  private static String source(JavaClass test) throws IOException {
    return Files.readString(
        Path.of("src", "test", "java", test.getName().replace('.', '/') + ".java"));
  }

  private static boolean holdsATest(JavaClass test) {
    return test.getMethods().stream()
        .anyMatch(method ->
            method.isAnnotatedWith(Test.class) || method.isAnnotatedWith(ParameterizedTest.class));
  }

  /** Through an annotation such as SpringBootTest, or by hand through a context that it uses. */
  private static boolean startsSpring(JavaClass test) {
    return test.getClassHierarchy().stream()
            .anyMatch(type -> type.isMetaAnnotatedWith(BootstrapWith.class))
        || test.getDirectDependenciesFromSelf().stream()
            .anyMatch(used -> used.getTargetClass().isAssignableTo(ApplicationContext.class));
  }
}
