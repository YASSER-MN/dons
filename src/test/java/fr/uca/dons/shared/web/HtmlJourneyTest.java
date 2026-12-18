package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Browser;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/** Each journey starts at the root and uses only the links, forms and buttons of the pages. */
class HtmlJourneyTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private TestUsers.Account donor;
  private TestUsers.Registered reader;

  @BeforeEach
  void registerTheUsers() {
    donor = TestUsers.register(http, contract, "journeydonor").account();
    reader = TestUsers.register(http, contract, "journeyreader");
  }

  @AfterEach
  void deleteTheListings() {
    published.deleteAll(http, donor);
  }

  @Test
  @Req("T-07")
  void registers() throws IOException {
    String username = TestUsers.newUsername("journey");

    try (Browser browser = openTheRoot("fr")) {
      browser
          .follow("Créer un compte")
          .type("Identifiant", username)
          .type("Nom affiché", "Alix du parcours")
          .type("Mot de passe", TestUsers.REGISTERED_PASSWORD)
          .press("Créer le compte");

      assertThat(browser.heading()).isEqualTo("Alix du parcours");
      assertThat(browser.text()).contains("Inscription le");
    }
  }

  @Test
  @Req("T-07")
  void logsIn() throws IOException {
    try (Browser browser = logIn(reader.account())) {
      assertThat(browser.hasLink("Se connecter")).isFalse();

      browser.follow("Mon profil");

      assertThat(browser.heading()).isEqualTo(reader.account().username());
    }
  }

  @Test
  @Req("T-07")
  void publishesAListing() throws IOException {
    try (Browser browser = logIn(donor)) {
      browser
          .follow("Voir les annonces")
          .follow("Publier une annonce")
          .type("Titre", "Commode du parcours")
          .type("Description", "Trois tiroirs.")
          .choose("État", "Bon état")
          .choose("Zone", "Allier (03)")
          .choose("Mode de remise", "Remise en main propre uniquement")
          .press("Publier");
      published.add(browser.url());

      assertThat(browser.heading()).isEqualTo("Commode du parcours");
      assertThat(browser.text())
          .contains("Trois tiroirs.", "Bon état", "Allier (03)", "Publiée le")
          .contains("Remise en main propre uniquement");
      assertThat(browser.hasLink("Modifier l'annonce")).isTrue();
    }
  }

  @Test
  @Req({"T-07", "T-10"})
  void publishesAListingInEnglish() throws IOException {
    try (Browser browser = openTheRoot("en")) {
      browser
          .follow("Log in")
          .type("Username", donor.username())
          .type("Password", donor.password())
          .press("Log in")
          .follow("Browse the listings")
          .follow("Publish a listing")
          .type("Title", "Chest of drawers")
          .type("Description", "Three drawers.")
          .choose("Condition", "Good")
          .choose("Area", "Allier (03)")
          .choose("Delivery", "Hand delivery only")
          .press("Publish");
      published.add(browser.url());

      assertThat(browser.heading()).isEqualTo("Chest of drawers");
      assertThat(browser.text())
          .contains("Three drawers.", "Good", "Allier (03)", "Published on")
          .contains("Hand delivery only");
      assertThat(browser.hasLink("Edit the listing")).isTrue();
    }
  }

  @Test
  @Req("T-07")
  void searchesListings() throws IOException {
    try (Browser browser = openTheRoot("fr")) {
      browser
          .follow("Voir les annonces")
          .type("Texte", "jardin")
          .choose("Zone", "Cantal (15)")
          .choose("État", "Bon état")
          .press("Rechercher");

      assertThat(browser.hasLink("Table de jardin")).isTrue();
      assertThat(browser.hasLink("Chaise de jardin")).isFalse();

      browser.follow("Table de jardin");

      assertThat(browser.heading()).isEqualTo("Table de jardin");
    }
  }

  @Test
  @Req("T-07")
  void savesASearch() throws IOException {
    try (Browser browser = logIn(reader.account())) {
      browser
          .follow("Voir les annonces")
          .follow("Enregistrer une recherche")
          .type("Texte", "armoire")
          .choose("Zone", "Haute-Loire (43)")
          .press("Enregistrer");
      TestSearches.delete(http, reader.account(), browser.url());

      assertThat(browser.heading()).isEqualTo("Recherche enregistrée");
      assertThat(browser.text()).contains("armoire", "Haute-Loire (43)");
    }
  }

  @Test
  @Req("T-07")
  void deletesASavedSearch() throws IOException {
    try (Browser browser = logIn(reader.account())) {
      browser
          .follow("Voir les annonces")
          .follow("Enregistrer une recherche")
          .type("Texte", "armoire")
          .press("Enregistrer")
          .follow("Modifier la recherche")
          .press("Supprimer la recherche");

      assertThat(browser.heading()).isEqualTo("Recherches enregistrées");
      assertThat(browser.hasLink("Voir la recherche")).isFalse();
    }
  }

  @Test
  @Req("T-07")
  void addsAFavorite() throws IOException {
    String listing =
        published.publish(http, contract, donor, TestLots.listingTitled("Tabouret du parcours"));

    try (Browser browser = logIn(reader.account())) {
      browser
          .follow("Voir les annonces")
          .follow("Tabouret du parcours")
          .follow("Ajouter aux favoris")
          .press("Ajouter aux favoris");
      http.send(
          HttpMethod.DELETE,
          contract.path("favorite", reader.id(), Urls.lastSegment(listing)),
          null,
          HttpHeaders.AUTHORIZATION,
          reader.account().basic());

      assertThat(browser.heading()).isEqualTo("Favoris");
      assertThat(browser.hasLink("Tabouret du parcours")).isTrue();
    }
  }

  @Test
  @Req("T-07")
  void removesAFavorite() throws IOException {
    published.publish(http, contract, donor, TestLots.listingTitled("Tabouret du parcours"));

    try (Browser browser = logIn(reader.account())) {
      browser
          .follow("Voir les annonces")
          .follow("Tabouret du parcours")
          .follow("Ajouter aux favoris")
          .press("Ajouter aux favoris")
          .follow("Tabouret du parcours")
          .follow("Retirer des favoris")
          .press("Retirer des favoris");

      assertThat(browser.heading()).isEqualTo("Favoris");
      assertThat(browser.hasLink("Tabouret du parcours")).isFalse();
    }
  }

  @Test
  @Req("T-07")
  void sendsAMessage() throws IOException {
    published.publish(http, contract, donor, TestLots.listingTitled("Buffet du parcours"));

    try (Browser browser = logIn(reader.account())) {
      browser
          .follow("Voir les annonces")
          .follow("Buffet du parcours")
          .follow("Commencer une conversation")
          .type("Votre message", "Toujours disponible ?")
          .press("Envoyer le message")
          .follow("Écrire un message")
          .type("Votre message", "Je peux venir samedi.")
          .press("Envoyer le message");

      assertThat(browser.heading()).isEqualTo("Message");
      assertThat(browser.text()).contains("Je peux venir samedi.");
    }
    try (Browser browser = logIn(donor)) {
      browser
          .follow("Mon profil")
          .follow("Mes conversations")
          .follow("Voir la conversation")
          .follow("Messages de la conversation");

      assertThat(browser.text()).contains("Je peux venir samedi.", "Toujours disponible ?");
    }
  }

  @Test
  @Req({"F-12", "F-14"})
  void returnsToTheListingAfterTheLogin() throws IOException {
    published.publish(http, contract, donor, TestLots.listingTitled("Miroir du parcours"));

    try (Browser browser = openTheRoot("fr")) {
      browser
          .follow("Voir les annonces")
          .follow("Miroir du parcours")
          .follow("Se connecter pour contacter le donateur")
          .type("Identifiant", reader.account().username())
          .type("Mot de passe", reader.account().password())
          .press("Se connecter");

      assertThat(browser.heading()).isEqualTo("Miroir du parcours");
      assertThat(browser.hasLink("Commencer une conversation")).isTrue();
    }
  }

  @Test
  @Req("T-07")
  void logsOut() throws IOException {
    try (Browser browser = logIn(reader.account())) {
      browser.press("Se déconnecter");

      assertThat(browser.hasLink("Se connecter")).isTrue();
      assertThat(browser.hasLink("Mon profil")).isFalse();
    }
  }

  private Browser openTheRoot(String language) throws IOException {
    return Browser.open(http.url(contract.path("root")), language);
  }

  private Browser logIn(TestUsers.Account account) throws IOException {
    return openTheRoot("fr")
        .follow("Se connecter")
        .type("Identifiant", account.username())
        .type("Mot de passe", account.password())
        .press("Se connecter");
  }
}
