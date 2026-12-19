package fr.uca.dons.shared.web;

import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * Brings TRACE to Spring MVC, which answers it as any method that a resource does not list. Tomcat
 * would refuse it itself, without the security headers.
 */
@Configuration
class TraceConfig {

  @Bean
  WebServerFactoryCustomizer<TomcatServletWebServerFactory> traceReachesTheFilters() {
    return factory -> factory.addConnectorCustomizers(connector -> connector.setAllowTrace(true));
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
