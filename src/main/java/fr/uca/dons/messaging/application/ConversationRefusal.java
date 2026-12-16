package fr.uca.dons.messaging.application;

/** A reason why a user cannot start or read a conversation. No message: the web layer answers. */
public abstract sealed class ConversationRefusal extends RuntimeException {

  /** The starter can read no such subject: it is unknown, deleted, or a request of others. */
  public static final class NotFound extends ConversationRefusal {}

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
