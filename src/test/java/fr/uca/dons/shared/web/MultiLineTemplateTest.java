package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.RelationClient;
import fr.uca.dons.support.RelationClient.Page;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;

/**
 * A client that checks a text with the pattern of the template can send a text of several lines.
 */
class MultiLineTemplateTest extends FunctionalTest {

  private static final String TWO_LINES = "Première ligne.\nSeconde ligne.";

  private final PublishedListings published = new PublishedListings();
  private RelationClient donor;
  private RelationClient taker;

  @BeforeEach
  void registerADonorAndATaker() {
    donor = register("linesdonor");
    taker = register("linestaker");
  }

  @AfterEach
  void deleteTheListings() {
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("T-09")
  void publishesADescriptionOfSeveralLines() {
    Page listings = donor.follow(donor.root(), "dons:listings");
    assertTakesSeveralLines(listings, "description");

    Page listing = publish(TWO_LINES);

    assertThat(listing.code()).isEqualTo(200);
    assertThat(listing.response().header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo(MediaTypes.HAL_FORMS_JSON_VALUE);
    assertThat(listing.<String>read("$.description")).isEqualTo(TWO_LINES);
  }

  @Test
  @Req("T-09")
  void editsADescriptionToSeveralLines() {
    Page listing = publish("Une ligne.");
    assertTakesSeveralLines(listing, "description");
    Map<String, Object> fields = new HashMap<>(fields(TWO_LINES));
    fields.put("given", false);

    Page edited = donor.submit(listing, "default", fields);

    assertThat(edited.code()).isEqualTo(200);
    assertThat(edited.response().header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo(MediaTypes.HAL_FORMS_JSON_VALUE);
    assertThat(edited.<String>read("$.description")).isEqualTo(TWO_LINES);
  }

  @Test
  @Req("T-09")
  void startsAConversationWithSeveralLines() {
    Page conversations = taker.follow(profile(taker), "dons:conversations");
    assertTakesSeveralLines(conversations, "text");

    Page started = startAConversation(conversations, TWO_LINES);

    assertThat(started.code()).isEqualTo(201);
    Page messages = taker.follow(taker.followLocation(started), "dons:messages");
    assertThat(messages.response().header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo(MediaTypes.HAL_FORMS_JSON_VALUE);
    assertThat(messages.<List<String>>read("$._embedded.item[*].text")).containsExactly(TWO_LINES);
  }

  @Test
  @Req("T-09")
  void answersAConversationWithSeveralLines() {
    Page conversations = taker.follow(profile(taker), "dons:conversations");
    Page conversation = taker.followLocation(startAConversation(conversations, "Encore libre ?"));
    Page messages = taker.follow(conversation, "dons:messages");
    assertTakesSeveralLines(messages, "text");

    Page answered = taker.submit(messages, "default", Map.of("text", TWO_LINES));

    assertThat(answered.code()).isEqualTo(201);
    Page reloaded = taker.reload(messages);
    assertThat(reloaded.response().header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo(MediaTypes.HAL_FORMS_JSON_VALUE);
    assertThat(reloaded.<List<String>>read("$._embedded.item[*].text"))
        .containsExactlyInAnyOrder("Encore libre ?", TWO_LINES);
  }

  private static void assertTakesSeveralLines(Page page, String property) {
    List<String> patterns =
        page.read("$._templates.default.properties[?(@.name == '" + property + "')].regex");
    assertThat(patterns).hasSize(1);
    assertThat(TWO_LINES).matches(patterns.getFirst());
    assertThat(" \n ").doesNotMatch(patterns.getFirst());
  }

  private RelationClient register(String prefix) {
    return RelationClient.anonymous(http, contract)
        .as(TestUsers.register(http, contract, prefix).account());
  }

  private static Page profile(RelationClient client) {
    return client.followLocation(client.follow(client.root(), "dons:me"));
  }

  private Page publish(String description) {
    Page listings = donor.follow(donor.root(), "dons:listings");
    Page created = donor.submit(listings, "default", fields(description));
    assertThat(created.code()).isEqualTo(201);
    published.add(created.response().header(HttpHeaders.LOCATION));
    return donor.followLocation(created);
  }

  private Page startAConversation(Page conversations, String text) {
    String listingId = publish("Une ligne.").read("$.id");
    return taker.submit(conversations, "default", Map.of("listing", listingId, "text", text));
  }

  private static Map<String, Object> fields(String description) {
    return Map.of(
        "title", "Pupitre",
        "description", description,
        "condition", "good",
        "zone", "15",
        "delivery", "hand",
        "keywords", List.of());
  }
}
