package fr.uca.dons.identity.web;

record LoginInput(String username, String password) {

  // A log line or an error page may print this object: the username and the password stay out.
  @Override
  public String toString() {
    return "LoginInput[]";
  }
}
