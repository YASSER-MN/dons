package fr.uca.dons.identity.web;

import fr.uca.dons.support.Req;
import org.springframework.test.context.TestPropertySource;

@Req("T-06")
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class MeUnderContextPathTest extends MeTest {}
