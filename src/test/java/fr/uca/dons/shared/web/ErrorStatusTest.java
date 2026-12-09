package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.validation.MapBindingResult;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;

class ErrorStatusTest {

  @Test
  @Req("H-13")
  void returns422ForAnInvalidArgument() throws NoSuchMethodException {
    MethodParameter parameter =
        new MethodParameter(String.class.getMethod("concat", String.class), 0);
    Exception invalid =
        new MethodArgumentNotValidException(parameter, new MapBindingResult(Map.of(), "input"));

    assertThat(ErrorStatus.of(invalid).value()).isEqualTo(422);
  }

  @Test
  @Req("H-13")
  void returns400ForABodyThatDoesNotParse() {
    Exception unreadable =
        new HttpMessageNotReadableException("broken", new MockHttpInputMessage(new byte[0]));

    assertThat(ErrorStatus.of(unreadable).value()).isEqualTo(400);
  }

  @Test
  @Req("H-13")
  void returns400ForATypeMismatch() {
    assertThat(ErrorStatus.of(new TypeMismatchException("x", Integer.class)).value())
        .isEqualTo(400);
  }

  // No converter exists for the type: a defect of the server, not of the request.
  @Test
  @Req("H-13")
  void returns500ForAConversionThatIsNotSupported() {
    Exception unsupported = new ConversionNotSupportedException("x", Integer.class, null);

    assertThat(ErrorStatus.of(unsupported).value()).isEqualTo(500);
  }

  @Test
  @Req("H-13")
  void returnsTheOwnStatusOfAnErrorResponse() {
    assertThat(ErrorStatus.of(new ErrorResponseException(HttpStatus.CONFLICT)).value())
        .isEqualTo(409);
  }

  @Test
  @Req("H-13")
  void returns500ForAnUnknownException() {
    assertThat(ErrorStatus.of(new IllegalStateException()).value()).isEqualTo(500);
  }
}
