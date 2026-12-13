package fr.uca.dons.social.domain;

/** A favourite with the title of its listing, as a list of favourites shows it. */
public record ListedFavorite(Favorite favorite, String title) {}
