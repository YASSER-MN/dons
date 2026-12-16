package fr.uca.dons.support;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/** Reads the elements of an Atom feed (RFC 4287) in the order of the document. */
public final class AtomDocument {

  private static final String ATOM = "http://www.w3.org/2005/Atom";

  private AtomDocument() {}

  /** The root element of a body that must be well-formed XML, with no document type. */
  public static Element feed(Http.Response response) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      return factory
          .newDocumentBuilder()
          .parse(new ByteArrayInputStream(response.body().getBytes(StandardCharsets.UTF_8)))
          .getDocumentElement();
    } catch (ParserConfigurationException | SAXException | IOException e) {
      throw new AssertionError("The body is not well-formed XML: " + response.body(), e);
    }
  }

  /** The child elements of the Atom namespace with this name. */
  public static List<Element> children(Element parent, String name) {
    List<Element> found = new ArrayList<>();
    for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child instanceof Element element
          && ATOM.equals(element.getNamespaceURI())
          && name.equals(element.getLocalName())) {
        found.add(element);
      }
    }
    return found;
  }

  public static List<String> texts(Element parent, String name) {
    return children(parent, name).stream().map(Element::getTextContent).toList();
  }

  /** The type and the target of each link with this relation, as "type href". */
  public static List<String> links(Element parent, String rel) {
    return children(parent, "link").stream()
        .filter(link -> rel.equals(link.getAttribute("rel")))
        .map(link -> link.getAttribute("type") + " " + link.getAttribute("href"))
        .toList();
  }

  public static boolean isAtom(Element element) {
    return ATOM.equals(element.getNamespaceURI()) && "feed".equals(element.getLocalName());
  }
}
