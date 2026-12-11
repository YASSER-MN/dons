package fr.uca.dons.shared.web;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;

// A failed request has one status, the same for the problem document and for the HTML error page.
final class ErrorStatus {

  private ErrorStatus() {}

  static HttpStatusCode of(Exception failure) {
    // Before the ErrorResponse case: the exception names 400 as its own status.
    if (failure instanceof MethodArgumentNotValidException) {
      return HttpStatus.UNPROCESSABLE_CONTENT;
    }
    // A subclass of TypeMismatchException, but no converter for the type is a defect of the server.
    if (failure instanceof ConversionNotSupportedException) {
      return HttpStatus.INTERNAL_SERVER_ERROR;
    }
    // Tomcat throws it at the first read of a parameter: 400 for a query or a form body that does
    // not decode, 413 for a form body over its size limit. When the handler reads first, Spring
    // MVC passes it here unwrapped; when a filter such as CsrfFilter reads first, Tomcat sends the
    // code to the error path itself.
    if (failure instanceof InvalidParameterException invalid) {
      return HttpStatusCode.valueOf(invalid.getErrorCode());
    }
    if (failure instanceof HttpMessageNotReadableException
        || failure instanceof TypeMismatchException) {
      return HttpStatus.BAD_REQUEST;
    }
    if (failure instanceof ErrorResponse known) {
      return known.getStatusCode();
    }
    // The save met a newer version than the one that the precondition checked: another write came
    // in between, so the validator that the client sent is old (RFC 9110, section 13.1.1).
    if (failure instanceof OptimisticLockingFailureException) {
      return HttpStatus.PRECONDITION_FAILED;
    }
    return HttpStatus.INTERNAL_SERVER_ERROR;
  }
}
