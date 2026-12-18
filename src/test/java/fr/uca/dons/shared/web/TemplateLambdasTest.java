package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.samskivert.mustache.Mustache;
import fr.uca.dons.support.Req;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

class TemplateLambdasTest {

  /** 23:30 UTC on 31 December is 1 January in Paris, and still 31 December in UTC. */
  private static final String INSTANT = "2026-12-31T23:30:00Z";

  private static final HeaderView HEADER = new HeaderView("/", List.of());

  @Test
  @Req("T-10")
  void formatsADateInTheConfiguredZone() {
    assertThat(render("Europe/Paris", Locale.FRENCH)).isEqualTo("1 janvier 2027");
    assertThat(render("Europe/Paris", Locale.ENGLISH)).isEqualTo("January 1, 2027");
    assertThat(render("UTC", Locale.FRENCH)).isEqualTo("31 décembre 2026");
  }

  @Test
  @Req("S-03")
  void escapesTheTextOfAMessage() {
    StaticMessageSource messages = new StaticMessageSource();
    messages.addMessage("greeting", Locale.FRENCH, "<b>l'accueil</b>");
    TemplateLambdas lambdas = new TemplateLambdas(messages, ZoneId.of("Europe/Paris"), null);

    String html =
        Mustache.compiler()
            .compile("{{#t}}greeting{{/t}}")
            .execute(lambdas.forPage(Locale.FRENCH, HEADER));

    assertThat(html).isEqualTo("&lt;b&gt;l&#39;accueil&lt;/b&gt;");
  }

  private static String render(String zone, Locale locale) {
    TemplateLambdas lambdas = new TemplateLambdas(new StaticMessageSource(), ZoneId.of(zone), null);
    Map<String, Object> model = new HashMap<>(lambdas.forPage(locale, HEADER));
    model.put("at", INSTANT);
    return Mustache.compiler().compile("{{#date}}{{at}}{{/date}}").execute(model);
  }
}
