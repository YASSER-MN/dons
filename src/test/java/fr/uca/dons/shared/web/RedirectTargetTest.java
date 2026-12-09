package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class RedirectTargetTest {

  @Test
  @Req("S-06")
  void keepsALocalPathWithItsQuery() {
    assertThat(RedirectTarget.localPath("/listings?q=v%C3%A9lo&zone=63"))
        .contains(URI.create("/listings?q=v%C3%A9lo&zone=63"));
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(
      strings = {
        "",
        "https://evil.example/",
        "//evil.example",
        "/\\evil.example",
        "/listings\\..\\x",
        "\\\\evil.example",
        "/\t/evil.example",
        "/\n/evil.example",
        "/listings\u0000",
        "/listings\u007f",
        "/a b",
        "/été",
        "javascript:alert(1)",
        "mailto:x@evil.example",
        "listings",
        "/listings?q=\"x\"",
        "/%zz"
      })
  @Req("S-06")
  void refusesATargetThatIsNotALocalPath(String target) {
    assertThat(RedirectTarget.localPath(target)).isEmpty();
  }

  @Test
  @Req("S-06")
  void refusesATargetOfMoreThan2000Characters() {
    assertThat(RedirectTarget.localPath("/" + "a".repeat(1999))).isPresent();
    assertThat(RedirectTarget.localPath("/" + "a".repeat(2000))).isEmpty();
  }
}
