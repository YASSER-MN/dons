package fr.uca.dons.shared.web;

import java.util.List;
import org.springframework.boot.webmvc.autoconfigure.WebMvcRegistrations;
import org.springframework.http.ETag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.ServletInvocableHandlerMethod;

/**
 * RFC 9110, section 13.1.2: {@code If-None-Match: *} is false when the resource has a current
 * representation, so a GET or a HEAD gets 304. {@link ServletWebRequest} reads the wildcard for the
 * other methods only.
 */
@Component
class WildcardConditionalGet implements WebMvcRegistrations {

  @Override
  public RequestMappingHandlerAdapter getRequestMappingHandlerAdapter() {
    return new HandlerAdapter();
  }

  private static final class HandlerAdapter extends RequestMappingHandlerAdapter {

    @Override
    protected ServletInvocableHandlerMethod createInvocableHandlerMethod(
        HandlerMethod handlerMethod) {
      return new InvocableMethod(handlerMethod);
    }
  }

  private static final class InvocableMethod extends ServletInvocableHandlerMethod {

    private InvocableMethod(HandlerMethod handlerMethod) {
      super(handlerMethod);
    }

    @Override
    public void invokeAndHandle(
        ServletWebRequest webRequest, ModelAndViewContainer mavContainer, Object... providedArgs)
        throws Exception {
      super.invokeAndHandle(new WildcardRequest(webRequest), mavContainer, providedArgs);
    }
  }

  private static final class WildcardRequest extends ServletWebRequest {

    private boolean matchedByWildcard;

    private WildcardRequest(ServletWebRequest webRequest) {
      super(webRequest.getRequest(), webRequest.getResponse());
    }

    @Override
    public boolean checkNotModified(String etag, long lastModifiedTimestamp) {
      if (super.checkNotModified(etag, lastModifiedTimestamp)) {
        return true;
      }
      if (StringUtils.hasLength(etag) && isSuccessfulRead() && asksForAnyRepresentation()) {
        getResponse().setStatus(HttpStatus.NOT_MODIFIED.value());
        matchedByWildcard = true;
      }
      return matchedByWildcard;
    }

    @Override
    public boolean isNotModified() {
      return matchedByWildcard || super.isNotModified();
    }

    private boolean isSuccessfulRead() {
      HttpMethod method = getHttpMethod();
      return (method == HttpMethod.GET || method == HttpMethod.HEAD)
          && getResponse().getStatus() == HttpStatus.OK.value();
    }

    private boolean asksForAnyRepresentation() {
      String[] fieldValues = getHeaderValues(HttpHeaders.IF_NONE_MATCH);
      return fieldValues != null
          && Validators.tags(List.of(fieldValues)).anyMatch(ETag::isWildcard);
    }
  }
}
