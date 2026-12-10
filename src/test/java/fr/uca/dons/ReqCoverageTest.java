package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.junit.ArchTest;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.Requirements;
import fr.uca.dons.support.Requirements.Requirement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReqCoverageTest {

  @Test
  @Req("L-03")
  void everyDoneRequirementHasATest() {
    assertThat(namedInTests())
        .containsAll(
            Requirements.all().stream().filter(Requirement::done).map(Requirement::id).toList());
  }

  @Test
  @Req("L-03")
  void everyReqValueIsAKnownRequirement() {
    List<String> known = Requirements.all().stream().map(Requirement::id).toList();

    assertThat(known).isNotEmpty();
    assertThat(known).containsAll(namedInTests());
  }

  @Test
  @Req("L-03")
  void readsTheStatusOfEachRequirementRow() {
    List<Requirement> rows =
        Requirements.parse(
            Stream.of(
                "| ID | Requirement | Status |",
                "|---|---|---|",
                "| H-01 | A text with a | pipe. | done |",
                "| S-11 | Another text. | planned |"));

    assertThat(rows).containsExactly(new Requirement("H-01", true), new Requirement("S-11", false));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"| H-01 | A text. | Done |", "| H-01 | A text. | done | ", "| H-01 | A text. |"})
  @Req("L-03")
  void refusesARequirementRowWithAnUnknownStatus(String row) {
    assertThatThrownBy(() -> Requirements.parse(Stream.of(row)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Req("L-03")
  void namesTheRequirementOfTheStatusInItsName() {
    Map<String, String> requirementOfStatus =
        Map.of(
            "returns415", "H-06",
            "returns406", "H-05",
            "returns405", "H-04",
            "returns304", "H-08",
            "returns404", "H-11");
    List<String> missing = new ArrayList<>();
    for (Method test : testMethods()) {
      requirementOfStatus.forEach((prefix, requirement) -> {
        if (test.getName().startsWith(prefix) && !requirementsOf(test).contains(requirement)) {
          missing.add(
              test.getDeclaringClass().getSimpleName()
                  + "."
                  + test.getName()
                  + " lacks "
                  + requirement);
        }
      });
    }

    assertThat(missing).isEmpty();
  }

  @Test
  @Req("L-03")
  void namesNoRequirementOnARuleTest() {
    List<String> named = new ArrayList<>();
    for (JavaClass imported : new ClassFileImporter().importPackages("fr.uca.dons")) {
      for (Method method : imported.reflect().getDeclaredMethods()) {
        if (method.isAnnotationPresent(ArchTest.class) && method.isAnnotationPresent(Req.class)) {
          named.add(method.getDeclaringClass().getSimpleName() + "." + method.getName());
        }
      }
    }

    assertThat(named).isEmpty();
  }

  private static List<Method> testMethods() {
    List<Method> tests = new ArrayList<>();
    for (JavaClass imported : new ClassFileImporter().importPackages("fr.uca.dons")) {
      for (Method method : imported.reflect().getDeclaredMethods()) {
        if (method.isAnnotationPresent(Test.class)
            || method.isAnnotationPresent(ParameterizedTest.class)) {
          tests.add(method);
        }
      }
    }
    return tests;
  }

  private static Set<String> requirementsOf(Method test) {
    Set<String> ids = new HashSet<>();
    Req onMethod = test.getAnnotation(Req.class);
    if (onMethod != null) {
      ids.addAll(Arrays.asList(onMethod.value()));
    }
    Req onType = test.getDeclaringClass().getAnnotation(Req.class);
    if (onType != null) {
      ids.addAll(Arrays.asList(onType.value()));
    }
    return ids;
  }

  private static TreeSet<String> namedInTests() {
    TreeSet<String> ids = new TreeSet<>();
    for (JavaClass imported : new ClassFileImporter().importPackages("fr.uca.dons")) {
      Class<?> type = imported.reflect();
      Req onType = type.getAnnotation(Req.class);
      if (onType != null) {
        ids.addAll(Arrays.asList(onType.value()));
      }
      for (Method method : type.getDeclaredMethods()) {
        Req onMethod = method.getAnnotation(Req.class);
        if (onMethod != null) {
          ids.addAll(Arrays.asList(onMethod.value()));
        }
      }
    }
    return ids;
  }
}
