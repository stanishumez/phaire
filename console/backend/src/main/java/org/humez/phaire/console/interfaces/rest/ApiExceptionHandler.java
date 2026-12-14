package org.humez.phaire.console.interfaces.rest;

import org.humez.phaire.console.domain.shared.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;

/**
 * Erreurs de l'API au format RFC 9457 avec un {@code code} stable (ADR-014).
 * La console traduit à partir du code ; {@code detail} n'est jamais affiché à l'utilisateur.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ProblemDetail> handleDomain(DomainException e) {
        HttpStatusCode status = switch (e.getKind()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case RULE_VIOLATION -> HttpStatusCode.valueOf(422);
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
        };
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, e.getMessage());
        pd.setProperty("code", e.getCode());
        if (!e.getParams().isEmpty()) pd.setProperty("params", e.getParams());
        return ResponseEntity.status(status).body(pd);
    }

    /** Toute exception non prévue : 500 sans détail, trace côté serveur uniquement. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception e) throws Exception {
        // Laissées à Spring Security (ExceptionTranslationFilter) pour produire 401 / 403.
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) throw e;
        log.error("Unhandled exception", e);
        ProblemDetail pd = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        pd.setProperty("code", "internal");
        return ResponseEntity.internalServerError().body(pd);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail pd = ex.getBody();
        pd.setProperty("code", "validation.failed");
        pd.setProperty("params", Map.of("fields",
                ex.getFieldErrors().stream().map(FieldError::getField).distinct().toList()));
        return handleExceptionInternal(ex, pd, headers, status, request);
    }

    /** Erreurs MVC standard (JSON illisible, méthode non supportée…) : code générique. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ResponseEntity<Object> res = super.handleExceptionInternal(ex, body, headers, status, request);
        if (res != null && res.getBody() instanceof ProblemDetail pd
                && (pd.getProperties() == null || !pd.getProperties().containsKey("code"))) {
            pd.setProperty("code", status.is4xxClientError() ? "request.invalid" : "internal");
        }
        return res;
    }
}
