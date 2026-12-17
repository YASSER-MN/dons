package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

class ProblemTypesTest {

  private final StaticMessageSource messages = new StaticMessageSource();
  private final ProblemTypes types = new ProblemTypes(messages);

  @Test
  void findsThePageOfACodeInTheLanguageOfTheReader() {
    messages.addMessage("problem.given-listing.title", Locale.FRENCH, "Annonce donnée");
    messages.addMessage("problem.given-listing.text", Locale.FRENCH, "L'objet est déjà donné.");
    messages.addMessage("problem.given-listing.title", Locale.ENGLISH, "Given listing");
    messages.addMessage("problem.given-listing.text", Locale.ENGLISH, "The object is given.");

    assertThat(types.findPage("given-listing", Locale.ENGLISH))
        .contains(new ProblemTypeView("Given listing", "The object is given."));
  }

  @Test
  void findsNoPageForACodeThatNoTypeHas() {
    assertThat(types.findPage("no-such-type", Locale.ENGLISH)).isEmpty();
  }

  @Test
  void findsNoPageWhenTheCodeHasATitleAlone() {
    messages.addMessage("problem.half.title", Locale.ENGLISH, "Half");

    assertThat(types.findPage("half", Locale.ENGLISH)).isEmpty();
  }
}
