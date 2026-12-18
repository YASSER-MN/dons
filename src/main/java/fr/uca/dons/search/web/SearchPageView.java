package fr.uca.dons.search.web;

/** The page of one saved search: its filters and its notify switch. Its text form feeds the tag. */
record SearchPageView(
    SearchesPageView.Item search, boolean notifies, String editForm, String back) {}
