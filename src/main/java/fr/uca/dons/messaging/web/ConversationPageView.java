package fr.uca.dons.messaging.web;

import java.util.List;

/**
 * The subject kind is "listing" or "lot", also once the subject is deleted. The listing title has
 * one element for a listing that still has its page, and none in the other cases.
 */
record ConversationPageView(
    ConversationView conversation,
    String donorName,
    String takerName,
    String subjectKind,
    List<String> listingTitle,
    String replyForm) {}
