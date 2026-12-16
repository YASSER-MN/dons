package fr.uca.dons.messaging.application;

/** A reason why a user cannot start or read a conversation. No message: the web layer answers. */
public abstract sealed class ConversationRefusal extends RuntimeException {

  /**
   * The user can read no such conversation or subject: it is unknown, it belongs to others, or it
   * is a deleted lot.
   */
  public static final class NotFound extends ConversationRefusal {}

  /** The donor deleted the listing. Its id stays known, unlike that of a deleted lot. */
  public static final class DeletedListing extends ConversationRefusal {}

  /** The starter is the donor of the listing or of the offer, so nobody else is to be reached. */
  public static final class OwnSubject extends ConversationRefusal {}

  /** The state of the subject or of its conversations forbids a new one. */
  public abstract static sealed class Conflict extends ConversationRefusal {}

  /**
   * The taker already has a conversation about the subject. It does not name that conversation: the
   * transaction that this exception ends can run no query after the refusal of a constraint.
   */
  public static final class AlreadyExists extends Conflict {}

  /** The object of the listing has been given, so nobody can start to ask for it. */
  public static final class GivenListing extends Conflict {}
}
