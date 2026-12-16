package fr.uca.dons.social.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** The listings that a new lot groups, by id. The server sets the creator and the donor. */
record LotInput(@NotNull @Size(min = 1, max = 50) List<UUID> listings) {}
