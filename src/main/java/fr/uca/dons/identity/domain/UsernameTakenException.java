package fr.uca.dons.identity.domain;

// No message: a username must not reach a log line (S-07).
public class UsernameTakenException extends RuntimeException {}
