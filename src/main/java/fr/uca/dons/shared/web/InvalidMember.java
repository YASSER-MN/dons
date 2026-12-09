package fr.uca.dons.shared.web;

/**
 * One broken rule in a validation problem (RFC 9457, section 3): a JSON Pointer (RFC 6901) to the
 * member of the request body, and the message of the rule. It never holds the rejected value.
 */
record InvalidMember(String pointer, String detail) {}
