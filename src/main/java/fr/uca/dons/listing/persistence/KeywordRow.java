package fr.uca.dons.listing.persistence;

import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("listing_keywords")
record KeywordRow(@Column("keyword") String keyword) {}
