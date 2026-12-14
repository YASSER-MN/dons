package fr.uca.dons.search.persistence;

import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("saved_search_keywords")
record SearchKeywordRow(@Column("keyword") String keyword) {}
