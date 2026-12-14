package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Checks the contract file itself against the rules that the conformance test relies on. */
class ContractTest {

  private final Contract contract = new Contract("");

  /** A JSON representation leaves the server uncompressed, so its tag is strong when it has one. */
  @Test
  void everyEtagProfileGivesJsonStrongOrNone() {
    assertThat(contract.etagProfiles())
        .isNotEmpty()
        .allSatisfy((name, profile) -> assertThat(profile.json()).as(name).isIn("strong", "none"));
  }

  /** The proxy may compress the Atom feed as it may compress the HTML page. */
  @Test
  void tagStrengthGivesAtomTheHtmlValue() {
    assertThat(contract.all())
        .filteredOn(row -> row.media().contains(MediaType.APPLICATION_ATOM_XML))
        .isNotEmpty()
        .allSatisfy(row ->
            assertThat(row.tagStrength(MediaType.APPLICATION_ATOM_XML))
                .as(row.name())
                .isEqualTo(row.tagStrength(MediaType.TEXT_HTML)));
  }
}
