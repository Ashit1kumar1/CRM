package com.example.otpaccount.web;

import com.example.otpaccount.exception.ApiException;import java.util.ArrayList; import java.util.Arrays; import java.util.Comparator; import java.util.LinkedHashMap; import java.util.List; import java.util.Map; import java.util.Set;import org.apache.logging.log4j.Logger; import org.apache.logging.log4j.LogManager; import org.springframework.context.MessageSourceResolvable; import org.springframework.dao.DataIntegrityViolationException; import org.springframework.dao.OptimisticLockingFailureException; import org.springframework.http.converter.HttpMessageNotReadableException; import org.springframework.http.HttpHeaders; import org.springframework.http.HttpStatus; import org.springframework.http.HttpStatusCode; import org.springframework.http.ProblemDetail; import org.springframework.http.ResponseEntity; import org.springframework.security.core.AuthenticationException; import org.springframework.validation.FieldError; import org.springframework.validation.method.ParameterErrors; import org.springframework.validation.method.ParameterValidationResult; import org.springframework.web.bind.annotation.ExceptionHandler; import org.springframework.web.bind.annotation.RestControllerAdvice; import org.springframework.web.bind.MethodArgumentNotValidException; import org.springframework.web.context.request.WebRequest; import org.springframework.web.method.annotation.HandlerMethodValidationException; import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LogManager.getLogger(GlobalExceptionHandler.class);

    private static final Set<String> REQUIRED_CODES = Set.of("NotBlank", "NotNull", "NotEmpty");

    /** One validation problem, returned in the {@code errors} array of a 400 response. */
    public record FieldViolation(String field, String message) {
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, List<MessageSourceResolvable>> byField = new LinkedHashMap<>();
        collectFieldErrors(ex.getBindingResult().getFieldErrors(), byField);
        ex.getBindingResult().getGlobalErrors()
                .forEach(e -> byField.computeIfAbsent(e.getObjectName(), k -> new ArrayList<>()).add(e));
        return validationFailed(ex, byField, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, List<MessageSourceResolvable>> byField = new LinkedHashMap<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors errors) {
                collectFieldErrors(errors.getFieldErrors(), byField);
            } else {
                String name = result.getMethodParameter().getParameterName();
                byField.computeIfAbsent(name == null ? "parameter" : name, k -> new ArrayList<>())
                        .addAll(result.getResolvableErrors());
            }
        }
        return validationFailed(ex, byField, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Request body is missing or is not valid JSON.");
        return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
    }

    private static void collectFieldErrors(List<FieldError> fieldErrors,
            Map<String, List<MessageSourceResolvable>> byField) {
        fieldErrors.forEach(e -> byField.computeIfAbsent(e.getField(), k -> new ArrayList<>()).add(e));
    }

    private ResponseEntity<Object> validationFailed(Exception ex, Map<String, List<MessageSourceResolvable>> byField,
            HttpHeaders headers, WebRequest request) {
        List<FieldViolation> violations = new ArrayList<>();
        byField.forEach((field, errors) -> {
            // A missing value makes format errors noise, so only report "X is required".
            List<MessageSourceResolvable> required = errors.stream().filter(GlobalExceptionHandler::isRequiredError)
                    .toList();
            (required.isEmpty() ? errors : required.subList(0, 1)).stream()
                    .map(MessageSourceResolvable::getDefaultMessage)
                    .distinct()
                    .forEach(message -> violations.add(new FieldViolation(field, message)));
        });
        violations.sort(Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message));

        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        body.setTitle("Bad Request");
        body.setProperty("errors", violations);
        return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
    }

    private static boolean isRequiredError(MessageSourceResolvable error) {
        String[] codes = error.getCodes();
        return codes != null && Arrays.stream(codes).anyMatch(REQUIRED_CODES::contains);
    }

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApi(ApiException ex) {
        return ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail handleAuthentication(AuthenticationException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The account could not be created because the email, mobile number or application number already exists.");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail handleConcurrentUpdate(OptimisticLockingFailureException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The request conflicted with another request. Please try again.");
    }
}
