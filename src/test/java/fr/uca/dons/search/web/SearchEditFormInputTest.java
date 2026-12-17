package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchEditFormInputTest {

  @Test
  void turnsTheNotificationsOffWhenTheBoxIsAbsent() {
    assertThat(new SearchEditFormInput(0L, null, null).notifiesOn()).isFalse();
  }

  @Test
  void turnsTheNotificationsOnWhenTheBoxIsChecked() {
    assertThat(new SearchEditFormInput(0L, true, null).notifiesOn()).isTrue();
  }
}
