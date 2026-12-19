package fr.uca.dons.shared.web;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.core.ResolvableType;
import org.springframework.hateoas.AffordanceModel.InputPayloadMetadata;
import org.springframework.hateoas.AffordanceModel.Named;
import org.springframework.hateoas.AffordanceModel.PropertyMetadata;
import org.springframework.hateoas.mediatype.PropertyUtils;
import org.springframework.http.MediaType;

/**
 * Describes an input record to a form template: the properties in the order of the record
 * components, none of them read-only. The library sorts them by name and takes a property with no
 * setter, so every record component, for read-only.
 */
public final class InputRecordMetadata implements InputPayloadMetadata {

  /**
   * The library gives `.*` after the test for a blank text. In a regular expression of Java and of
   * JavaScript, `.` matches no line break.
   */
  private static final String NOT_BLANK_ON_SEVERAL_LINES = "^(?=\\s*\\S)[\\s\\S]*$";

  private final InputPayloadMetadata described;
  private final List<String> componentNames;
  private final Set<String> multiLineNames;

  private InputRecordMetadata(
      InputPayloadMetadata described, List<String> componentNames, Set<String> multiLineNames) {
    this.described = described;
    this.componentNames = componentNames;
    this.multiLineNames = multiLineNames;
  }

  public static InputRecordMetadata of(Class<? extends Record> input) {
    RecordComponent[] components = input.getRecordComponents();
    return new InputRecordMetadata(
        PropertyUtils.getExposedProperties(input),
        Arrays.stream(components).map(RecordComponent::getName).toList(),
        Arrays.stream(components)
            .filter(component -> component.isAnnotationPresent(MultiLineText.class))
            .map(RecordComponent::getName)
            .collect(Collectors.toUnmodifiableSet()));
  }

  @Override
  public Stream<PropertyMetadata> stream() {
    return described.stream()
        .sorted(Comparator.comparingInt(property -> componentNames.indexOf(property.getName())))
        .map(this::writable);
  }

  @Override
  public <T extends Named> T customize(T target, Function<PropertyMetadata, T> customizer) {
    return described.customize(target, property -> customizer.apply(writable(property)));
  }

  private PropertyMetadata writable(PropertyMetadata property) {
    return new Writable(property, multiLineNames.contains(property.getName()));
  }

  @Override
  public List<String> getI18nCodes() {
    return described.getI18nCodes();
  }

  @Override
  public InputPayloadMetadata withMediaTypes(List<MediaType> mediaTypes) {
    return new InputRecordMetadata(
        described.withMediaTypes(mediaTypes), componentNames, multiLineNames);
  }

  @Override
  public List<MediaType> getMediaTypes() {
    return described.getMediaTypes();
  }

  @Override
  public Class<?> getType() {
    return described.getType();
  }

  private record Writable(PropertyMetadata property, boolean multiLine)
      implements PropertyMetadata {

    @Override
    public boolean isReadOnly() {
      return false;
    }

    @Override
    public String getName() {
      return property.getName();
    }

    @Override
    public boolean isRequired() {
      return property.isRequired();
    }

    @Override
    public Optional<String> getPattern() {
      return multiLine ? Optional.of(NOT_BLANK_ON_SEVERAL_LINES) : property.getPattern();
    }

    @Override
    public ResolvableType getType() {
      return property.getType();
    }

    @Override
    public Number getMin() {
      return property.getMin();
    }

    @Override
    public Number getMax() {
      return property.getMax();
    }

    @Override
    public Long getMinLength() {
      return property.getMinLength();
    }

    @Override
    public Long getMaxLength() {
      return property.getMaxLength();
    }

    @Override
    public String getInputType() {
      return property.getInputType();
    }
  }
}
