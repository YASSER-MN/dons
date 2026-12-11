package fr.uca.dons.shared.web;

import java.util.List;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * Brings TRACE to Spring MVC, which answers it as any method that a resource does not list. Tomcat
 * and the firewall of Spring Security would each refuse it themselves, without the security
 * headers.
 */
@Configuration
class TraceConfig {

  @Bean
  WebServerFactoryCustomizer<TomcatServletWebServerFactory> traceReachesTheFilters() {
    return factory -> factory.addConnectorCustomizers(connector -> connector.setAllowTrace(true));
  }

  /**
   * The default methods of the firewall, and TRACE. The firewall refuses any other method before
   * the filter that writes the security headers.
   */
  @Bean
  HttpFirewall firewall() {
    StrictHttpFirewall firewall = new StrictHttpFirewall();
    firewall.setAllowedHttpMethods(
        List.of("DELETE", "GET", "HEAD", "OPTIONS", "PATCH", "POST", "PUT", "TRACE"));
    return firewall;
  }

  /**
   * Takes the place of the Boot bean of the same name, which Boot still registers on the servlet
   * path. The Boot bean copies these settings; its TRACE setting is read only by the method that
   * the subclass replaces.
   */
  @Bean(DispatcherServletAutoConfiguration.DEFAULT_DISPATCHER_SERVLET_BEAN_NAME)
  DispatcherServlet dispatcherServlet(WebMvcProperties settings) {
    DispatcherServlet servlet = new NoEchoDispatcherServlet();
    servlet.setDispatchOptionsRequest(settings.isDispatchOptionsRequest());
    servlet.setPublishEvents(settings.isPublishRequestHandledEvents());
    servlet.setEnableLoggingRequestDetails(settings.isLogRequestDetails());
    return servlet;
  }
}
