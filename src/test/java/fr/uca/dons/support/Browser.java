package fr.uca.dons.support;

import java.io.IOException;
import org.htmlunit.BrowserVersion;
import org.htmlunit.WebClient;
import org.htmlunit.html.DomElement;
import org.htmlunit.html.HtmlAnchor;
import org.htmlunit.html.HtmlElement;
import org.htmlunit.html.HtmlLabel;
import org.htmlunit.html.HtmlPage;
import org.htmlunit.html.HtmlSelect;

/**
 * A browser with JavaScript off. It finds each link, field and button by the text that a person
 * reads, and an answer with an error status makes the step fail.
 */
public final class Browser implements AutoCloseable {

  private final WebClient client;
  private HtmlPage page;

  private Browser(WebClient client, HtmlPage page) {
    this.client = client;
    this.page = page;
  }

  public static Browser open(String url, String language) throws IOException {
    WebClient client =
        new WebClient(
            new BrowserVersion.BrowserVersionBuilder(BrowserVersion.FIREFOX)
                .setAcceptLanguageHeader(language)
                .build());
    client.getOptions().setJavaScriptEnabled(false);
    client.getOptions().setCssEnabled(false);
    // The cache of HtmlUnit ignores Vary (RFC 9111, section 4.1): after a login it would show the
    // anonymous page again.
    client.getCache().setMaxSize(0);
    return new Browser(client, client.getPage(url));
  }

  public Browser follow(String link) throws IOException {
    page = page.getAnchorByText(link).click();
    return this;
  }

  public Browser type(String label, String value) throws IOException {
    field(label).type(value);
    return this;
  }

  public Browser choose(String label, String option) {
    HtmlSelect select = (HtmlSelect) field(label);
    select.setSelectedAttribute(select.getOptionByText(option), true);
    return this;
  }

  public Browser press(String button) throws IOException {
    page = elementWithText("button", button).click();
    return this;
  }

  public String url() {
    return page.getUrl().toString();
  }

  public String heading() {
    return page.getElementsByTagName("h1").get(0).asNormalizedText();
  }

  public String text() {
    return page.asNormalizedText();
  }

  public boolean hasLink(String text) {
    return page.getAnchors().stream().map(HtmlAnchor::asNormalizedText).anyMatch(text::equals);
  }

  @Override
  public void close() {
    client.close();
  }

  private HtmlElement field(String label) {
    return ((HtmlLabel) elementWithText("label", label)).getLabeledElement();
  }

  private DomElement elementWithText(String tag, String text) {
    return page.getElementsByTagName(tag).stream()
        .filter(element -> text.equals(element.asNormalizedText()))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No " + tag + " says \"" + text + "\": " + url()));
  }
}
