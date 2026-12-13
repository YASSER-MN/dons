package fr.uca.dons.social.application;

/**
 * The pair does not exist for this user: the listing is missing or deleted, or the path names
 * another user: a refusal would tell that this user exists and keeps favourites. No message: the
 * web layer answers.
 */
public final class FavoriteNotFound extends RuntimeException {}
