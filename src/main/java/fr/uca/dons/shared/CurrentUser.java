package fr.uca.dons.shared;

import java.util.UUID;

/**
 * The user that the security chain authenticated. For an anonymous request the principal is the
 * text {@code anonymousUser}, so a handler parameter {@code @AuthenticationPrincipal CurrentUser}
 * is null.
 */
public interface CurrentUser {

  UUID id();
}
