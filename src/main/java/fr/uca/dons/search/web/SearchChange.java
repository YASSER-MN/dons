package fr.uca.dons.search.web;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The members that the edit template of a saved search offers. The filters are fixed after the
 * creation, so a merge patch reads a whole {@link SearchInput} and refuses a changed filter.
 */
record SearchChange(@JsonProperty("notify") Boolean notifies) {}
