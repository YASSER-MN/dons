package fr.uca.dons.shared.web;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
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

  private final InputPayloadMetadata described;
  private final List<String> componentNames;

  private InputRecordMetadata(InputPayloadMetadata described, List<String> componentNames) {
    this.described = described;
    this.componentNames = componentNames;
  }

  public static InputRecordMetadata of(Class<? extends Record> input) {
    return new InputRecordMetadata(
        PropertyUtils.getExposedProperties(input),
        Arrays.stream(input.getRecordComponents()).map(RecordComponent::getName).toList());
  }

  @Override
  public Stream<PropertyMetadata> stream() {
    return described.stream()
        .sorted(Comparator.comparingInt(property -> componentNames.indexOf(property.getName())))
        .map(Writable::new);
  }

  @Override
  public <T extends Named> T customize(T target, Function<PropertyMetadata, T> customizer) {
    return described.customize(target, property -> customizer.apply(new Writable(property)));
  }

  @Override
  public List<String> getI18nCodes() {
    return described.getI18nCodes();
  }

  @Override
  public InputPayloadMetadata withMediaTypes(List<MediaType> mediaTypes) {
    return new InputRecordMetadata(described.withMediaTypes(mediaTypes), componentNames);
  }

  @Override
  public List<MediaType> getMediaTypes() {
    return described.getMediaTypes();
  }

  @Override
  public Class<?> getType() {
    return described.getType();
  }

  private record Writable(PropertyMetadata property) implements PropertyMetadata {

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
      return property.getPattern();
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
