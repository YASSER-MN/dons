package fr.uca.dons.search.application;

/**
 * The path names another user, or a saved search or notification that the reader does not have: a
 * refusal would tell that this user exists and keeps searches. No message: the web layer answers.
 */
public final class NotOwnedOrUnknown extends RuntimeException {}
