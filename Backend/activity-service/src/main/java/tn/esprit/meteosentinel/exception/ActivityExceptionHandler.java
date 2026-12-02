package tn.esprit.meteosentinel.exception;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
@RestControllerAdvice
public class ActivityExceptionHandler {
 @ExceptionHandler({ConstraintViolationException.class,HandlerMethodValidationException.class})
 public ResponseEntity<ProblemDetail> invalid(Exception e){return ResponseEntity.badRequest().body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Invalid request parameters"));}
}
