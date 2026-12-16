package fr.uca.dons.social.web;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * A listing of a lot. A given one stays in the lot, so the reader sees its state. The members left
 * out of the JSON become links.
 */
record LotItemView(
    @JsonIgnore String self, @JsonIgnore String listing, String title, boolean given) {}
