package fr.uca.dons.social.web;

import fr.uca.dons.social.application.LotService;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** The listings checked on the edit form of a lot; the form shows at most as many as the bound. */
record LotEditFormInput(@Size(min = 1, max = LotService.MAX_CHOSEN_LISTINGS) List<UUID> listings) {}
