package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class MultiLineTextsTest {

  static Stream<RecordComponent> multiLineComponents() {
    return new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("fr.uca.dons")
            .stream()
            .filter(JavaClass::isRecord)
            .flatMap(type -> Arrays.stream(type.reflect().getRecordComponents()))
            .filter(component -> component.isAnnotationPresent(MultiLineText.class));
  }

  @ParameterizedTest
  @MethodSource("multiLineComponents")
  void everyMultiLineFieldIsNormalised(RecordComponent field) throws ReflectiveOperationException {
    RecordComponent[] components = field.getDeclaringRecord().getRecordComponents();
    Object[] values =
        Arrays.stream(components)
            .map(component -> component.getName().equals(field.getName()) ? " a\r\nb " : null)
            .toArray();
    Class<?>[] types =
        Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
    Constructor<?> constructor = field.getDeclaringRecord().getDeclaredConstructor(types);
    constructor.setAccessible(true);
    Method accessor = field.getAccessor();
    accessor.setAccessible(true);

    assertThat(accessor.invoke(constructor.newInstance(values))).isEqualTo("a\nb");
  }
}
