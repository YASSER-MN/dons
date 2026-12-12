package fr.uca.dons;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import fr.uca.dons.shared.web.PathPatterns;
import jakarta.servlet.ServletRequest;
import jakarta.validation.constraints.Size;
import java.lang.reflect.AnnotatedElement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.WebRequest;

@AnalyzeClasses(packages = "fr.uca.dons", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

  @ArchTest
  static void domainDependsOnNoSpringTypeAndNoOtherLayer(JavaClasses classes) {
    noClasses()
        .that()
        .resideInAPackage("..domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "org.springframework..", "..application..", "..web..", "..persistence..")
        .allowEmptyShould(true)
        .check(classes);
  }

  @ArchTest
  static void webDoesNotUsePersistence(JavaClasses classes) {
    noClasses()
        .that()
        .resideInAPackage("..web..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage("..persistence..")
        .check(classes);
  }

  /** The text form of a Set or a Map changes between JVM runs, and the entity tag hashes it. */
  @ArchTest
  static void viewModelsDeclareNoSetAndNoMapField(JavaClasses classes) {
    fields()
        .that()
        .areDeclaredInClassesThat()
        .haveSimpleNameEndingWith("View")
        .should()
        .notHaveRawType(assignableTo(Set.class))
        .andShould()
        .notHaveRawType(assignableTo(Map.class))
        .check(classes);
  }

  /**
   * An id is a lower-case UUID on every path, so {@code /users/form} never matches {@code {id}}.
   */
  @ArchTest
  static void everyIdPathVariableUsesTheUuidPattern(JavaClasses classes) {
    String required = "{id:" + PathPatterns.UUID + "}";
    classes()
        .should(
            new ArchCondition<JavaClass>("map each {id} path variable as " + required) {
              @Override
              public void check(JavaClass mapped, ConditionEvents events) {
                Class<?> type = mapped.reflect();
                List<AnnotatedElement> elements = new ArrayList<>();
                elements.add(type);
                elements.addAll(Arrays.asList(type.getDeclaredMethods()));
                for (AnnotatedElement element : elements) {
                  RequestMapping mapping =
                      AnnotatedElementUtils.findMergedAnnotation(element, RequestMapping.class);
                  if (mapping == null) {
                    continue;
                  }
                  for (String path : mapping.path()) {
                    String others = path.replace(required, "");
                    if (others.contains("{id}") || others.contains("{id:")) {
                      events.add(SimpleConditionEvent.violated(mapped, element + " maps " + path));
                    }
                  }
                }
              }
            })
        .check(classes);
  }

  /**
   * The generated {@code toString} of a record prints every component into logs and error pages. It
   * is a final method of the class file; an own {@code toString} is not final.
   */
  @ArchTest
  static void recordsWithASecretComponentDeclareToString(JavaClasses classes) {
    List<String> secretWords = List.of("hash", "password", "secret", "token");
    classes()
        .should(
            new ArchCondition<JavaClass>("declare toString when a record has a secret component") {
              @Override
              public void check(JavaClass record, ConditionEvents events) {
                if (!record.isRecord()) {
                  return;
                }
                Class<?> type = record.reflect();
                boolean holdsASecret =
                    Arrays.stream(type.getRecordComponents())
                        .map(component -> component.getName().toLowerCase(Locale.ROOT))
                        .anyMatch(name -> secretWords.stream().anyMatch(name::contains));
                boolean ownToString =
                    record
                        .tryGetMethod("toString")
                        .filter(method -> !method.getModifiers().contains(JavaModifier.FINAL))
                        .isPresent();
                if (holdsASecret && !ownToString) {
                  events.add(
                      SimpleConditionEvent.violated(
                          record, record.getName() + " prints its secret components"));
                }
              }
            })
        .check(classes);
  }

  /**
   * javac copies a constraint of a record component to its private field. Without a maximum, only
   * the request size limit of the server bounds a text field.
   */
  @ArchTest
  static void inputRecordStringComponentsCarrySizeWithMax(JavaClasses classes) {
    classes()
        .that()
        .haveSimpleNameEndingWith("Input")
        .should(
            new ArchCondition<JavaClass>("bound each String component with @Size and its max") {
              @Override
              public void check(JavaClass input, ConditionEvents events) {
                if (!input.isRecord()) {
                  return;
                }
                input.getFields().stream()
                    .filter(field -> !field.getModifiers().contains(JavaModifier.STATIC))
                    .filter(field -> field.getRawType().isEquivalentTo(String.class))
                    .filter(field ->
                        field
                            .tryGetAnnotationOfType(Size.class.getName())
                            .filter(size -> size.hasExplicitlyDeclaredProperty("max"))
                            .isEmpty())
                    .forEach(field ->
                        events.add(
                            SimpleConditionEvent.violated(
                                field, field.getFullName() + " has no @Size with a max")));
              }
            })
        .check(classes);
  }

  /** The language, the time zone and the clock come from the request or from the configuration. */
  @ArchTest
  static void mainCodeReadsNoDefaultOfTheMachine(JavaClasses classes) {
    noClasses()
        .should()
        .callMethod(ZoneId.class, "systemDefault")
        .orShould()
        .callMethod(Clock.class, "systemDefaultZone")
        .orShould()
        .callMethod(Locale.class, "getDefault")
        .orShould()
        .callMethod(TimeZone.class, "getDefault")
        .orShould()
        .callMethod(LocaleContextHolder.class, "getLocale")
        .orShould()
        .callMethod(LocaleContextHolder.class, "getTimeZone")
        .orShould()
        .callMethodWhere(
            target(owner(assignableTo(ServletRequest.class))).and(target(name("getLocale"))))
        .orShould()
        .callMethodWhere(
            target(owner(assignableTo(ServletRequest.class))).and(target(name("getLocales"))))
        .orShould()
        .callMethodWhere(
            target(owner(assignableTo(WebRequest.class))).and(target(name("getLocale"))))
        .orShould()
        .callMethod(LocalDate.class, "now")
        .orShould()
        .callMethod(LocalDateTime.class, "now")
        .orShould()
        .callMethod(LocalTime.class, "now")
        .orShould()
        .callMethod(ZonedDateTime.class, "now")
        .orShould()
        .callMethod(OffsetDateTime.class, "now")
        .orShould()
        .callMethod(Instant.class, "now")
        .orShould()
        .callMethod(System.class, "currentTimeMillis")
        .orShould()
        .callMethod(String.class, "toLowerCase")
        .orShould()
        .callMethod(String.class, "toUpperCase")
        .orShould()
        .callMethod(String.class, "format", String.class, Object[].class)
        .orShould()
        .callMethod(String.class, "formatted", Object[].class)
        .orShould()
        .callMethod(DateTimeFormatter.class, "ofPattern", String.class)
        .check(classes);
  }
}
