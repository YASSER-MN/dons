package fr.uca.dons;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import org.springframework.beans.factory.annotation.Autowired;

@AnalyzeClasses(packages = "fr.uca.dons", importOptions = ImportOption.OnlyIncludeTests.class)
class TestArchitectureTest {

  @ArchTest
  static void testsUseNoFieldInjection(JavaClasses classes) {
    fields().should().notBeAnnotatedWith(Autowired.class).check(classes);
  }

  @ArchTest
  static void webTestsReadNoStorage(JavaClasses classes) {
    noClasses()
        .that()
        .resideInAPackage("..web..")
        .should()
        .dependOnClassesThat(
            simpleNameEndingWith("Repository")
                .and(resideInAPackage("fr.uca.dons.."))
                .or(
                    resideInAnyPackage(
                        "..persistence..", "org.springframework.jdbc..", "javax.sql..")))
        .check(classes);
  }
}
