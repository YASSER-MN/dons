package fr.uca.dons.support;

import java.util.ArrayList;
import java.util.List;

/**
 * The searches that the tests of one class save. Each test deletes what it saved, and the
 * notifications of a search go with it.
 */
public final class SavedSearches {

  private record Saved(String location, TestUsers.Account owner) {}

  private final List<Saved> searches = new ArrayList<>();

  /** Records the path or the URL of a search that a test saved. */
  public String add(String location, TestUsers.Account owner) {
    searches.add(new Saved(location, owner));
    return location;
  }

  /** Saves the JSON body as a search of the owner, records it and returns its path. */
  public String create(Http http, Contract contract, TestUsers.Registered owner, String body) {
    return add(TestSearches.create(http, contract, owner, body), owner.account());
  }

  /** Drops the record of a search that the test deletes itself. */
  public void forget(String location) {
    searches.removeIf(search -> search.location().equals(location));
  }

  public void deleteAll(Http http) {
    searches.forEach(search -> TestSearches.delete(http, search.owner(), search.location()));
    searches.clear();
  }
}
