package fr.uca.dons.social.web;

import com.fasterxml.jackson.annotation.JsonIgnore;

/** A listing of a lot. A given one stays in the lot, so the reader sees its state. */
record LotItemView(@JsonIgnore String self, String title, boolean given) {}
