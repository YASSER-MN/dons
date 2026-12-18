package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PageHeader;
import fr.uca.dons.support.PageHeader.Link;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

@Req("T-06")
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class HeaderUnderContextPathTest extends FunctionalTest {

  @Test
  void keepsThePrefixInEachLinkOfAVisitor() {
    Http.Response page = http.get(contract.path("listings"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    List<Link> links = PageHeader.of(page.body()).links();
    assertThat(links)
        .containsExactly(
            Link.to(http.url(contract.path("root")), "Dons"),
            new Link(http.url(contract.path("listings")), "page", "Annonces"),
            Link.to(http.url(contract.path("login")), "Se connecter"),
            Link.to(http.url(contract.path("user-create-form")), "Créer un compte"));
    assertEachStartsWithThePrefix(links);
  }

  @Test
  void keepsThePrefixInEachLinkOfAUser() {
    Http.Response page =
        readAsTheOwner(contract.resource("favorites"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    List<Link> links = PageHeader.of(page.body()).links();
    assertThat(links)
        .containsExactly(
            Link.to(http.url(contract.path("root")), "Dons"),
            Link.to(http.url(contract.path("listings")), "Annonces"),
            new Link(urlOfCamille("favorites"), "page", "Favoris"),
            Link.to(urlOfCamille("searches"), "Recherches enregistrées"),
            Link.to(urlOfCamille("notifications"), "Notifications"),
            Link.to(urlOfCamille("lots"), "Lots"),
            Link.to(urlOfCamille("user-conversations"), "Conversations"),
            Link.to(urlOfCamille("user"), "Mon profil"));
    assertEachStartsWithThePrefix(links);
  }

  private String urlOfCamille(String name) {
    return http.url(contract.path(name, TestUsers.CAMILLE_ID));
  }

  private static void assertEachStartsWithThePrefix(List<Link> links) {
    assertThat(links)
        .extracting(link -> URI.create(link.url()).getPath())
        .allSatisfy(path -> assertThat(path).startsWith("/dons/"));
  }
}
