package io.github.robotbino.employeemanager.common;

import io.github.robotbino.employeemanager.auth.EmailAlreadyRegisteredException;
import io.github.robotbino.employeemanager.employee.EmployeeNotFoundException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;

/**
 * Turns exceptions into an ApiError with the right status.
 * The parent class already maps Spring MVC's own errors, such as a malformed body (400).
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(EmployeeNotFoundException.class)
    public ResponseEntity<Object> handleNotFound(EmployeeNotFoundException e, WebRequest request) {
        return respond(HttpStatus.NOT_FOUND, e.getMessage(), new HttpHeaders(), request);
    }

    //The same message for a wrong password and an unknown email, so nobody can probe for accounts
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> handleFailedLogin(AuthenticationException e, WebRequest request) {
        return respond(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.", new HttpHeaders(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException e, WebRequest request) {
        return respond(HttpStatus.FORBIDDEN, "You are not allowed to do that.", new HttpHeaders(), request);
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<Object> handleEmailTaken(EmailAlreadyRegisteredException e, WebRequest request) {
        return respond(HttpStatus.CONFLICT, e.getMessage(), new HttpHeaders(), request);
    }

    //Mostly a missing or overlong value. A unique violation gets here when two requests save the same value at once
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleInvalidData(DataIntegrityViolationException e, WebRequest request) {
        logger.warn("Rejected by the database", e);
        if (e.getCause() instanceof ConstraintViolationException violation
                && violation.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
            return respond(HttpStatus.CONFLICT, "That value is already in use.", new HttpHeaders(), request);
        }
        return respond(HttpStatus.BAD_REQUEST, "Some details could not be saved. Check for missing or very long values.",
                new HttpHeaders(), request);
    }

    //InternalAuthenticationServiceException means the login check itself broke, for example with the database down
    @ExceptionHandler({Exception.class, InternalAuthenticationServiceException.class})
    public ResponseEntity<Object> handleUnexpected(Exception e, WebRequest request) {
        logger.error("Unhandled error", e);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on the server. Please try again.",
                new HttpHeaders(), request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Object details = body == null && e instanceof ErrorResponse error ? error.getBody() : body;
        String message = details instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail()
                : "The request could not be handled.";
        return respond(status, message, headers, request);
    }

    private ResponseEntity<Object> respond(
            HttpStatusCode status, String message, HttpHeaders headers, WebRequest request) {
        String path = ((ServletWebRequest) request).getRequest().getRequestURI();
        return new ResponseEntity<>(new ApiError(Instant.now(), status.value(), message, path), headers, status);
    }
}
