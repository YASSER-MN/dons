package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.RelationClient;
import fr.uca.dons.support.RelationClient.Page;
import fr.uca.dons.support.RelationClient.Write;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 * The functions of the product for an API client that starts at the root and knows only names of
 * relations and of form templates.
 */
class RelationJourneyTest extends FunctionalTest {

  /** An API client sends its credentials with each request, so it has no session to open or end. */
  private static final Set<Write> SESSION_FORMS =
      Set.of(new Write(HttpMethod.POST, "login"), new Write(HttpMethod.POST, "logout"));

  /** The write that gives an API client the function of each HTML form. */
  private static final Map<Write, Write> API_WRITE_OF_EACH_FORM =
      Map.of(
          new Write(HttpMethod.POST, "user-create-form"),
          new Write(HttpMethod.POST, "users"),
          new Write(HttpMethod.POST, "listing-create-form"),
          new Write(HttpMethod.POST, "listings"),
          new Write(HttpMethod.POST, "listing-edit-form"),
          new Write(HttpMethod.PUT, "listing"),
          new Write(HttpMethod.POST, "favorite-form"),
          new Write(HttpMethod.PUT, "favorite"),
          new Write(HttpMethod.POST, "search-create-form"),
          new Write(HttpMethod.POST, "searches"),
          new Write(HttpMethod.POST, "search-edit-form"),
          new Write(HttpMethod.PATCH, "search"),
          new Write(HttpMethod.POST, "lot-create-form"),
          new Write(HttpMethod.POST, "lots"),
          new Write(HttpMethod.POST, "lot-edit-form"),
          new Write(HttpMethod.PUT, "lot-item"),
          new Write(HttpMethod.POST, "conversation-create-form"),
          new Write(HttpMethod.POST, "conversations"),
          new Write(HttpMethod.POST, "message-create-form"),
          new Write(HttpMethod.POST, "messages"));

  private final PublishedListings published = new PublishedListings();
  private RelationClient visitor;
  private RelationClient donor;
  private RelationClient taker;

  @BeforeEach
  void registerADonorAndATaker() {
    visitor = RelationClient.anonymous(http, contract);
    donor = register("relationdonor", "Danièle");
    taker = register("relationtaker", "Tarek");
  }

  @AfterEach
  void deleteTheListings() {
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("T-09")
  void leadsANewUserToTheirProfile() {
    assertThat(profile(taker).<String>read("$.displayName")).isEqualTo("Tarek");
  }

  @Test
  @Req("T-09")
  void publishesEditsGivesAndDeletesAListing() {
    Page listing = donor.followLocation(submitAListing("Accordéon"));
    assertThat(listing.<String>read("$.title")).isEqualTo("Accordéon");

    Page edited = rename(listing, "Accordéon rouge");
    assertThat(edited.code()).isEqualTo(200);
    assertThat(edited.<String>read("$.title")).isEqualTo("Accordéon rouge");

    Page given = give(donor.reload(edited));
    assertThat(given.code()).isEqualTo(200);
    assertThat(given.<Boolean>read("$.given")).isTrue();

    assertThat(donor.submit(given, "default", Map.of()).code()).isEqualTo(204);
    assertThat(titlesFoundWith("Accordéon")).isEmpty();
  }

  @Test
  @Req("T-09")
  void searchesTheListings() {
    publish("Xylophone");

    assertThat(titlesFoundWith("Xylophone")).containsExactly("Xylophone");
  }

  @Test
  @Req("T-09")
  void savesASearchAndReadsItsNotification() {
    assertThat(saveASearch("Xylophone").code()).isEqualTo(201);
    publish("Xylophone");

    Page notifications = taker.follow(profile(taker), "dons:notifications");
    Page notification = taker.followEmbedded(notifications, "$._embedded.item[0]._links.self.href");
    assertThat(notification.<String>read("$.listingTitle")).isEqualTo("Xylophone");
    Page listing = taker.follow(notification, "related");
    assertThat(listing.<String>read("$.title")).isEqualTo("Xylophone");

    Page silent = silence(taker.follow(notification, "dons:saved-search"));
    assertThat(silent.code()).isEqualTo(200);
    assertThat(silent.<Boolean>read("$.notify")).isFalse();
    assertThat(taker.submit(silent, "delete", Map.of()).code()).isEqualTo(204);
    assertThat(items(taker.follow(profile(taker), "dons:searches"))).isEmpty();
  }

  @Test
  @Req("T-09")
  void addsAndRemovesAFavorite() {
    publish("Xylophone");
    assertThat(keepTheFirstFoundWith("Xylophone").code()).isEqualTo(201);

    Page favorites = taker.follow(profile(taker), "dons:favorites");
    assertThat(items(favorites)).hasSize(1);
    Page kept = taker.followEmbedded(favorites, "$._embedded.item[0]._links.related.href");
    assertThat(kept.<String>read("$.title")).isEqualTo("Xylophone");

    Page favorite = taker.follow(kept, "dons:favorite");
    assertThat(taker.submit(favorite, "default", Map.of()).code()).isEqualTo(204);
    assertThat(items(taker.reload(favorites))).isEmpty();
  }

  @Test
  @Req("T-09")
  void buildsAndDeletesALot() {
    Page created = createALot(publish("Xylophone"));
    assertThat(created.code()).isEqualTo(201);
    Page lot = donor.followLocation(created);

    Page second = publish("Baguettes");
    assertThat(addToTheLot(lot, second).code()).isEqualTo(201);
    Page added = donor.follow(lot, "dons:lot-item", itemVariables(second));
    assertThat(donor.submit(added, "default", Map.of()).code()).isEqualTo(204);

    Page rest = donor.follow(added, "collection");
    assertThat(rest.<List<String>>read("$._embedded.item[*].title")).containsExactly("Xylophone");
    assertThat(donor.submit(rest, "default", Map.of()).code()).isEqualTo(204);
    assertThat(items(donor.follow(profile(donor), "dons:lots"))).isEmpty();
  }

  @Test
  @Req("T-09")
  void startsAConversationAndAnswersIt() {
    Page started = startAConversation(publish("Xylophone"), "Encore libre ?");
    assertThat(started.code()).isEqualTo(201);

    assertThat(answerTheFirstConversation("Oui, venez samedi.").code()).isEqualTo(201);

    Page thread = taker.follow(taker.followLocation(started), "dons:messages");
    assertThat(thread.<List<String>>read("$._embedded.item[*].text"))
        .containsExactlyInAnyOrder("Encore libre ?", "Oui, venez samedi.");
  }

  @Test
  @Req("T-09")
  void theJourneyUsesEveryApiWriteOfTheContract() {
    Page given = give(donor.reload(rename(donor.followLocation(submitAListing("Flûte")), "Cor")));
    donor.submit(given, "default", Map.of());
    Page silent = silence(taker.followLocation(saveASearch("Xylophone")));
    taker.submit(silent, "delete", Map.of());
    Page listing = publish("Xylophone");
    Page favorite = taker.reload(keepTheFirstFoundWith("Xylophone"));
    taker.submit(favorite, "default", Map.of());
    Page lot = donor.followLocation(createALot(listing));
    Page second = publish("Baguettes");
    addToTheLot(lot, second);
    Page added = donor.follow(lot, "dons:lot-item", itemVariables(second));
    donor.submit(added, "default", Map.of());
    donor.submit(donor.follow(added, "collection"), "default", Map.of());
    startAConversation(listing, "Encore libre ?");
    answerTheFirstConversation("Oui, venez samedi.");

    assertThat(visitor.writes())
        .containsExactlyInAnyOrderElementsOf(writesOfTheContract(write -> !isForm(write)));
  }

  @Test
  @Req("T-09")
  void everyFormOfTheContractHasAnApiWrite() {
    Set<Write> forms = writesOfTheContract(this::isForm);
    forms.removeAll(SESSION_FORMS);

    assertThat(API_WRITE_OF_EACH_FORM.keySet()).containsExactlyInAnyOrderElementsOf(forms);
    assertThat(writesOfTheContract(write -> !isForm(write)))
        .containsAll(API_WRITE_OF_EACH_FORM.values());
  }

  private Set<Write> writesOfTheContract(Predicate<Write> kept) {
    return contract.all().stream()
        .flatMap(row ->
            row.methods().stream()
                .filter(method -> !Contract.READS.contains(method))
                .map(method -> new Write(method, row.name())))
        .filter(kept)
        .collect(Collectors.toSet());
  }

  private boolean isForm(Write write) {
    return contract.resource(write.row()).takesForm(write.method());
  }

  private RelationClient register(String prefix, String displayName) {
    TestUsers.Account account =
        new TestUsers.Account(TestUsers.newUsername(prefix), TestUsers.REGISTERED_PASSWORD);
    Page registered =
        visitor.submit(
            visitor.root(),
            "default",
            Map.of(
                "username", account.username(),
                "displayName", displayName,
                "password", account.password()));
    assertThat(registered.code()).isEqualTo(201);
    return visitor.as(account);
  }

  private static Page profile(RelationClient client) {
    return client.followLocation(client.follow(client.root(), "dons:me"));
  }

  private Page submitAListing(String title) {
    Page listings = donor.follow(donor.root(), "dons:listings");
    Page created = donor.submit(listings, "default", fields(title));
    assertThat(created.code()).isEqualTo(201);
    return created;
  }

  /** Publishes a listing that the end of the test deletes, and returns it as its donor reads it. */
  private Page publish(String title) {
    Page created = submitAListing(title);
    published.add(created.response().header(HttpHeaders.LOCATION));
    return donor.followLocation(created);
  }

  private Page rename(Page listing, String title) {
    Map<String, Object> fields = new HashMap<>(fields(title));
    fields.put("given", false);
    return donor.submit(listing, "default", fields);
  }

  private Page give(Page listing) {
    return donor.submit(listing, "patch", Map.of("given", true));
  }

  private Page saveASearch(String text) {
    Page searches = taker.follow(profile(taker), "dons:searches");
    return taker.submit(searches, "default", Map.of("text", text, "notify", true));
  }

  private Page silence(Page search) {
    return taker.submit(search, "default", Map.of("notify", false));
  }

  private Page keepTheFirstFoundWith(String words) {
    Page found = search(taker, words);
    Page listing = taker.followEmbedded(found, "$._embedded.item[0]._links.self.href");
    return taker.submit(listing, "default", Map.of());
  }

  private Page createALot(Page listing) {
    Page lots = donor.follow(profile(donor), "dons:lots");
    return donor.submit(lots, "default", Map.of("listings", List.of(id(listing))));
  }

  private Page addToTheLot(Page lot, Page listing) {
    return donor.send(HttpMethod.PUT, lot, "dons:lot-item", itemVariables(listing));
  }

  private static Map<String, Object> itemVariables(Page listing) {
    return Map.of("listingId", id(listing));
  }

  private Page startAConversation(Page listing, String text) {
    Page conversations = taker.follow(profile(taker), "dons:conversations");
    return taker.submit(conversations, "default", Map.of("listing", id(listing), "text", text));
  }

  private Page answerTheFirstConversation(String text) {
    Page received = donor.follow(profile(donor), "dons:conversations");
    Page conversation = donor.followEmbedded(received, "$._embedded.item[0]._links.self.href");
    Page messages = donor.follow(conversation, "dons:messages");
    return donor.submit(messages, "default", Map.of("text", text));
  }

  private static String id(Page listing) {
    return listing.read("$.id");
  }

  /** The scan finds nothing in an empty collection, which has no {@code _embedded} member. */
  private static List<Object> items(Page collection) {
    assertThat(collection.code()).isEqualTo(200);
    return collection.read("$..item[*]");
  }

  private List<String> titlesFoundWith(String words) {
    return search(visitor, words).read("$..title");
  }

  private static Page search(RelationClient client, String words) {
    Page found = client.follow(client.root(), "search", Map.of("q", words));
    assertThat(found.code()).isEqualTo(200);
    return found;
  }

  private static Map<String, Object> fields(String title) {
    return Map.of(
        "title", title,
        "description", "En bon état, à venir chercher.",
        "condition", "good",
        "zone", "15",
        "delivery", "hand",
        "keywords", List.of());
  }
}
