package fr.uca.dons.identity.application;

public record Registration(String username, String displayName, String password) {

  // A log line or an error page may print this object: the username and the password stay out.
  @Override
  public String toString() {
    return "Registration[]";
  }
}
