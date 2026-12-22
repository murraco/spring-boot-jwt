package murraco.exception;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class GlobalExceptionHandlerController {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandlerController.class);

  @ExceptionHandler(CustomException.class)
  public void handleCustomException(HttpServletResponse res, CustomException ex) throws IOException {
    res.sendError(ex.getHttpStatus().value(), ex.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public void handleValidationException(HttpServletResponse res, MethodArgumentNotValidException ex) throws IOException {
    String message = ex.getBindingResult().getFieldErrors().stream()
        .findFirst()
        .map(err -> err.getField() + ": " + err.getDefaultMessage())
        .orElse("Validation failed");
    res.sendError(HttpStatus.BAD_REQUEST.value(), message);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public void handleUnreadableBody(HttpServletResponse res) throws IOException {
    res.sendError(HttpStatus.BAD_REQUEST.value(), "Malformed request body");
  }

  @ExceptionHandler(AccessDeniedException.class)
  public void handleAccessDeniedException(HttpServletResponse res) throws IOException {
    res.sendError(HttpStatus.FORBIDDEN.value(), "Access denied");
  }

  @ExceptionHandler(Exception.class)
  public void handleException(HttpServletResponse res, Exception ex) throws IOException {
    if (ex instanceof ErrorResponse errorResponse) {
      // Spring MVC's own errors (unknown path, wrong method, missing parameter) keep their status.
      errorResponse.getHeaders().forEach((name, values) -> values.forEach(value -> res.addHeader(name, value)));
      res.sendError(errorResponse.getStatusCode().value(), errorResponse.getBody().getDetail());
      return;
    }
    log.error("Unhandled exception", ex);
    res.sendError(HttpStatus.INTERNAL_SERVER_ERROR.value(), "Something went wrong");
  }

}
