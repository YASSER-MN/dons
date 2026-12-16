package fr.uca.dons.messaging.web;

import java.util.List;

/** HTML collapses a line break of a text, so the page gets the lines of the message one by one. */
record MessagePageView(MessageView message, String authorName, List<String> lines) {}
