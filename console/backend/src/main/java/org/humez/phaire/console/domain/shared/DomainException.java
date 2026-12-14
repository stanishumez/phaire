package org.humez.phaire.console.domain.shared;

import java.util.Map;

/**
 * Erreur métier à code stable (ADR-014). Le {@code code} et les {@code params} font partie du
 * contrat de l'API ; le message, en anglais, ne sert qu'aux journaux et aux intégrateurs.
 */
public final class DomainException extends RuntimeException {

    public enum Kind { NOT_FOUND, CONFLICT, RULE_VIOLATION, UNAUTHORIZED }

    private final Kind kind;
    private final String code;
    private final Map<String, Object> params;

    private DomainException(Kind kind, String code, String detail, Map<String, Object> params) {
        super(detail);
        this.kind = kind;
        this.code = code;
        this.params = params;
    }

    public static DomainException notFound(String code, String detail, Map<String, Object> params) {
        return new DomainException(Kind.NOT_FOUND, code, detail, params);
    }

    public static DomainException conflict(String code, String detail, Map<String, Object> params) {
        return new DomainException(Kind.CONFLICT, code, detail, params);
    }

    public static DomainException ruleViolation(String code, String detail, Map<String, Object> params) {
        return new DomainException(Kind.RULE_VIOLATION, code, detail, params);
    }

    public static DomainException unauthorized(String code, String detail) {
        return new DomainException(Kind.UNAUTHORIZED, code, detail, Map.of());
    }

    public Kind getKind() { return kind; }
    public String getCode() { return code; }
    public Map<String, Object> getParams() { return params; }
}
