package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class OptionsHeaders implements WebMvcConfigurer {

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new NoBlankFields());
  }

  /**
   * The default OPTIONS answer of Spring MVC sets {@code Accept-Patch} and {@code Accept-Query}
   * even when no mapping of the path takes PATCH or QUERY, with an empty value; RFC 5789, section
   * 3.1, gives {@code Accept-Patch} at least one media type. The headers are written before {@code
   * postHandle} and the response is not committed yet, so a null value removes them.
   */
  static final class NoBlankFields implements HandlerInterceptor {

    private static final List<String> FIELDS =
        List.of(HttpHeaders.ACCEPT_PATCH, HttpHeaders.ACCEPT_QUERY);

    @Override
    public void postHandle(
        HttpServletRequest request,
        HttpServletResponse response,
        Object handler,
        ModelAndView modelAndView) {
      for (String field : FIELDS) {
        String value = response.getHeader(field);
        if (value != null && value.isBlank()) {
          response.setHeader(field, null);
        }
      }
    }
  }
}
