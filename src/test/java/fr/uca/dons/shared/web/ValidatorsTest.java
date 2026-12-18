package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.support.Req;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.info.BuildProperties;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.ErrorResponseException;

class ValidatorsTest {

  private record Page(String title, List<String> lines) {}

  private static final Page PAGE = new Page("a", List.of("b", "c"));

  private static final long VERSION = 3;

  // The Last-Modified field holds whole seconds (RFC 9110, section 5.6.7), the stored time more.
  private static final Instant LAST_MODIFIED = Instant.parse("2026-12-11T08:00:00.123456Z");

  private static final String CURRENT_TAG = "\"3-0f1e2d3c4b5a69788796a5b4\"";

  private static final String OLD_TAG = "\"2-0f1e2d3c4b5a69788796a5b4\"";

  private final Validators validators = builtAt("2026-12-08T10:00:00Z");

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheViewModelChanges() {
    String tag = validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(
            validators.strong(
                3, new Page("a", List.of("b", "c")), MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(
            validators.strong(
                3, new Page("a", List.of("c", "b")), MediaTypes.HAL_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
    assertThat(validators.strong(4, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH)).isNotEqualTo(tag);
    assertThat(validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.ENGLISH)).isNotEqualTo(tag);
    assertThat(validators.strong(3, PAGE, MediaType.APPLICATION_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
  }

  @Test
  @Req("H-07")
  void returnsAStrongTagForJsonAndAWeakTagForHtml() {
    assertThat(validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .matches("\"3-[0-9a-f]{24}\"");
    assertThat(validators.weak(3, PAGE, MediaType.TEXT_HTML, Locale.FRENCH))
        .matches("W/\"3-[0-9a-f]{24}\"");
  }

  @Test
  @Req("H-07")
  void givesAnotherPageTagToAnotherReader() {
    CurrentUser user = () -> UUID.fromString("00000000-0000-4000-8000-000000000001");
    CurrentUser otherUser = () -> UUID.fromString("00000000-0000-4000-8000-000000000002");

    String visitorTag = validators.page(3, PAGE, Locale.FRENCH, null);
    String userTag = validators.page(3, PAGE, Locale.FRENCH, user);
    String otherUserTag = validators.page(3, PAGE, Locale.FRENCH, otherUser);

    assertThat(List.of(visitorTag, userTag, otherUserTag))
        .doesNotHaveDuplicates()
        .allMatch(tag -> tag.matches("W/\"3-[0-9a-f]{24}\""));
    assertThat(validators.page(3, PAGE, Locale.FRENCH, user)).isEqualTo(userTag);
  }

  @Test
  @Req("H-07")
  void ignoresTheParametersOfTheMediaType() {
    assertThat(
            validators.strong(
                3, PAGE, MediaType.parseMediaType("application/json;charset=UTF-8"), Locale.FRENCH))
        .isEqualTo(validators.strong(3, PAGE, MediaType.APPLICATION_JSON, Locale.FRENCH));
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheBuildTimeChanges() {
    String tag = validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(builtAt("2026-12-08T10:00:00Z").strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(builtAt("2026-12-08T10:00:01Z").strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
  }

  @Test
  @Req("H-08")
  void usesTheSameBuildIdWhenNoBuildInformationExists() {
    String tag = withNoBuildInformation().strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(withNoBuildInformation().strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH)).isNotEqualTo(tag);
  }

  @Test
  @Req("H-09")
  void throws428WhenNoPreconditionIsSent() {
    assertRefused(new HttpHeaders(), 428);
  }

  @Test
  @Req("H-09")
  void passesWhenIfMatchHoldsAStrongTagOfTheCurrentVersion() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, CURRENT_TAG);

    assertPasses(requestHeaders);
  }

  @Test
  @Req("H-09")
  void passesWhenIfMatchListsTheCurrentTagAmongOthers() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, OLD_TAG + ", " + CURRENT_TAG);

    assertPasses(requestHeaders);
  }

  @Test
  @Req("H-09")
  void passesWhenIfMatchIsAWildcard() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, "*");

    assertPasses(requestHeaders);
  }

  @Test
  @Req("H-09")
  void passesWhenIfUnmodifiedSinceIsNotOlder() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_UNMODIFIED_SINCE, "Fri, 11 Dec 2026 08:00:00 GMT");

    assertPasses(requestHeaders);
  }

  @Test
  @Req("H-09")
  void ignoresIfUnmodifiedSinceWhenIfMatchIsPresent() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, CURRENT_TAG);
    requestHeaders.set(HttpHeaders.IF_UNMODIFIED_SINCE, "Fri, 11 Dec 2026 07:59:59 GMT");

    assertPasses(requestHeaders);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfMatchIsWeak() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, "W/" + CURRENT_TAG);

    assertRefused(requestHeaders, 412);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfMatchHoldsAnOldVersion() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, OLD_TAG);

    assertRefused(requestHeaders, 412);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfUnmodifiedSinceIsOlder() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_UNMODIFIED_SINCE, "Fri, 11 Dec 2026 07:59:59 GMT");

    assertRefused(requestHeaders, 412);
  }

  @Test
  @Req("H-09")
  void throws428WhenIfUnmodifiedSinceIsNotADate() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_UNMODIFIED_SINCE, "yesterday");

    assertRefused(requestHeaders, 428);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfNoneMatchIsAWildcard() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_NONE_MATCH, "*");

    assertRefused(requestHeaders, 412);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfNoneMatchHoldsTheCurrentTag() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_NONE_MATCH, CURRENT_TAG);

    assertRefused(requestHeaders, 412);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfNoneMatchHoldsAWeakTagOfTheCurrentVersion() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_NONE_MATCH, "W/" + CURRENT_TAG);

    assertRefused(requestHeaders, 412);
  }

  @Test
  @Req("H-09")
  void throws428WhenIfNoneMatchHoldsAnotherTagAndNoIfMatchIsSent() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_NONE_MATCH, OLD_TAG);

    assertRefused(requestHeaders, 428);
  }

  @Test
  @Req("H-09")
  void throws412WhenIfMatchIsCurrentAndIfNoneMatchHoldsTheCurrentTag() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, CURRENT_TAG);
    requestHeaders.set(HttpHeaders.IF_NONE_MATCH, CURRENT_TAG);

    assertRefused(requestHeaders, 412);
  }

  /** RFC 9110, section 13.1.4: with no modification date, If-Unmodified-Since is ignored. */
  @Test
  @Req("H-09")
  void throws428ForTagOnlyResourceWhenOnlyIfUnmodifiedSinceIsSent() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_UNMODIFIED_SINCE, "Fri, 01 Jan 2100 00:00:00 GMT");

    assertThatThrownBy(() -> Validators.requireTagMatch(requestHeaders, VERSION))
        .isInstanceOfSatisfying(
            ErrorResponseException.class,
            refusal -> assertThat(refusal.getStatusCode().value()).isEqualTo(428));
  }

  @Test
  @Req("H-09")
  void passesForTagOnlyResourceWhenIfMatchIsCurrent() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, CURRENT_TAG);

    assertThatCode(() -> Validators.requireTagMatch(requestHeaders, VERSION))
        .doesNotThrowAnyException();
  }

  @Test
  @Req("H-09")
  void throws412ForTagOnlyResourceWhenIfNoneMatchHoldsTheCurrentTag() {
    HttpHeaders requestHeaders = new HttpHeaders();
    requestHeaders.set(HttpHeaders.IF_MATCH, CURRENT_TAG);
    requestHeaders.set(HttpHeaders.IF_NONE_MATCH, CURRENT_TAG);

    assertThatThrownBy(() -> Validators.requireTagMatch(requestHeaders, VERSION))
        .isInstanceOfSatisfying(
            ErrorResponseException.class,
            refusal -> assertThat(refusal.getStatusCode().value()).isEqualTo(412));
  }

  private static void assertPasses(HttpHeaders requestHeaders) {
    assertThatCode(() -> Validators.requireMatch(requestHeaders, VERSION, LAST_MODIFIED))
        .doesNotThrowAnyException();
  }

  private static void assertRefused(HttpHeaders requestHeaders, int status) {
    assertThatThrownBy(() -> Validators.requireMatch(requestHeaders, VERSION, LAST_MODIFIED))
        .isInstanceOfSatisfying(
            ErrorResponseException.class,
            refusal -> assertThat(refusal.getStatusCode().value()).isEqualTo(status));
  }

  private static Validators builtAt(String time) {
    Properties entries = new Properties();
    entries.setProperty("time", time);
    DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
    beans.registerSingleton("buildProperties", new BuildProperties(entries));
    return new Validators(beans.getBeanProvider(BuildProperties.class));
  }

  private static Validators withNoBuildInformation() {
    return new Validators(new DefaultListableBeanFactory().getBeanProvider(BuildProperties.class));
  }
}
