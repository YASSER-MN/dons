package fr.uca.dons.social.application;

/** A reason why a user cannot read or write a lot. No message: the web layer answers. */
public abstract sealed class LotRefusal extends RuntimeException {

  /** A listing cannot enter the lot. A form shows itself again, so the user keeps the choice. */
  public abstract static sealed class Conflict extends LotRefusal {}

  /** The lot already has a donor, and the listing belongs to someone else. */
  public static final class OtherDonor extends Conflict {}

  /** No such lot or list for this user: a refusal would tell that another user has one. */
  public static final class NotFound extends LotRefusal {}

  /** The user can read the lot, but only its creator writes it. */
  public static final class NotTheCreator extends LotRefusal {}

  /** The listing is no longer available: its donor gave it. */
  public static final class GivenListing extends Conflict {}
}
