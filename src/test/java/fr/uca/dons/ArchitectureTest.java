package fr.uca.dons;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import jakarta.servlet.ServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import org.springframework.context.i18n.LocaleContextHolder;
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
