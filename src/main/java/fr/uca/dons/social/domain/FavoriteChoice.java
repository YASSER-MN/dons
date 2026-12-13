package fr.uca.dons.social.domain;

/** A listing as the favourite form offers it: its title, and whether the user keeps it already. */
public record FavoriteChoice(String title, boolean favorite) {}
