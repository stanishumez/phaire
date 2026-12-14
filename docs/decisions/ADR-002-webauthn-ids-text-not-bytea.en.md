# ADR-002: WebAuthn ID columns as TEXT (not BYTEA) in PostgreSQL

> English translation. The original, in French, is [ADR-002-webauthn-ids-text-not-bytea.md](ADR-002-webauthn-ids-text-not-bytea.md).

## Status
Accepted

## Date
2026-05-28

## Context
Spring Security 7 provides `JdbcPublicKeyCredentialUserEntityRepository` and
`JdbcUserCredentialRepository`, which manage the `user_entities` and `user_credentials` tables.
These repositories hard-code their SQL internally — they cannot easily be subclassed.

Spring Security's `Bytes` type (which represents WebAuthn IDs) is passed to JDBC through
`ArgumentPreparedStatementSetter`, which calls `setObject()`. Faced with an `Object` of unknown
type, the PostgreSQL JDBC driver calls `Bytes.toString()` — which returns a base64url string.
PostgreSQL therefore receives a `character varying`, while the column was declared `BYTEA`.

Result: `ERROR: operator does not exist: bytea = character varying`

Verified by decompiling the classes with `javap -c` on the Spring Security jar:

```
# JdbcPublicKeyCredentialUserEntityRepository
invokevirtual #42 // Method ArgumentPreparedStatementSetter.setValues

# vs. public_key (blob)
invokevirtual #55 // Method BlobArgumentPreparedStatementSetter.setValues
                  // → calls setBytes() → BYTEA OK
```

Blob columns (`public_key`, `attestation_object`, etc.) use
`BlobArgumentPreparedStatementSetter` → `setBytes()` → `BYTEA`-compatible.

## Decision
ID/FK columns as `TEXT`, blob columns as `BYTEA`:

```sql
CREATE TABLE user_entities (
    id           TEXT  PRIMARY KEY,   -- Spring Security Bytes.toString() = base64url string
    name         TEXT  NOT NULL UNIQUE,
    display_name TEXT  NOT NULL
);

CREATE TABLE user_credentials (
    credential_id               TEXT   PRIMARY KEY,
    user_entity_user_id         TEXT   NOT NULL REFERENCES user_entities(id),
    public_key                  BYTEA  NOT NULL,  -- BlobArgumentPreparedStatementSetter → setBytes()
    attestation_object          BYTEA,            -- same
    attestation_client_data_json BYTEA,           -- same
    -- other scalar columns...
);
```

Migration V5 (`V5__webauthn_id_to_text.sql`) applies this change by recreating the tables
(no data yet in Phase 0).

## Alternatives Considered

### Keep BYTEA and cast explicitly in PostgreSQL
- Pros: semantically more accurate (WebAuthn IDs are byte arrays)
- Cons: impossible without changing the Spring Security repositories' internal SQL, which is
  hard-coded and not configurable through the public API
- Rejected: too invasive, would break on every Spring Security update

### Subclass the repositories to override the SQL
- Pros: full control
- Cons: the SQL statements are private constants with no public extension point; it would
  mean copying the whole repository
- Rejected: tight coupling to the internal implementation, maintenance debt

### Use a PostgreSQL domain type with an implicit cast
- Pros: transparent for the application
- Cons: non-standard PostgreSQL configuration, operational complexity
- Rejected: over-engineering for Phase 0

## Consequences
- Stored IDs are base64url strings (e.g. `dYF7EGnRFFIXkpXi9XU2wg`), not bytes
- Comparisons and indexes work normally with TEXT
- No functional impact — Spring Security serialises and deserialises consistently
- Watch Spring Security updates: if `ArgumentPreparedStatementSetter` is replaced by typed
  binding, the columns may need to go back to BYTEA
