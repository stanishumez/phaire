# ADR-002: Colonnes ID WebAuthn en TEXT (pas BYTEA) dans PostgreSQL

> Version anglaise : [ADR-002-webauthn-ids-text-not-bytea.en.md](ADR-002-webauthn-ids-text-not-bytea.en.md).

## Status
Accepted

## Date
2026-05-28

## Context
Spring Security 7 fournit `JdbcPublicKeyCredentialUserEntityRepository` et
`JdbcUserCredentialRepository` qui gèrent les tables `user_entities` et `user_credentials`.
Ces repositories hardcodent leur SQL en interne — on ne peut pas les sous-classer facilement.

Le type `Bytes` de Spring Security (qui représente les IDs WebAuthn) est passé au JDBC via
`ArgumentPreparedStatementSetter`, qui appelle `setObject()`. Le driver PostgreSQL JDBC, face
à un `Object` dont il ne connaît pas le type, appelle `Bytes.toString()` — qui retourne une
chaîne base64url. PostgreSQL reçoit donc un `character varying`, alors que la colonne était
déclarée `BYTEA`.

Résultat : `ERROR: operator does not exist: bytea = character varying`

Vérifié en décompilant les classes avec `javap -c` sur le jar Spring Security :

```
# JdbcPublicKeyCredentialUserEntityRepository
invokevirtual #42 // Method ArgumentPreparedStatementSetter.setValues

# vs. public_key (blob)
invokevirtual #55 // Method BlobArgumentPreparedStatementSetter.setValues
                  // → appelle setBytes() → BYTEA OK
```

Les colonnes blob (`public_key`, `attestation_object`, etc.) utilisent
`BlobArgumentPreparedStatementSetter` → `setBytes()` → compatible `BYTEA`.

## Decision
Colonnes id/FK en `TEXT`, colonnes blob en `BYTEA` :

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
    attestation_object          BYTEA,            -- idem
    attestation_client_data_json BYTEA,           -- idem
    -- autres colonnes scalaires...
);
```

Migration V5 (`V5__webauthn_id_to_text.sql`) applique ce changement en recréant les tables
(pas encore de données en Phase 0).

## Alternatives Considered

### Garder BYTEA et caster explicitement dans PostgreSQL
- Pros : sémantiquement plus correct (les IDs WebAuthn sont des tableaux d'octets)
- Cons : impossible sans modifier le SQL interne des repositories Spring Security, qui est
  hardcodé et non configurable via l'API publique
- Rejeté : trop invasif, se casserait à chaque mise à jour Spring Security

### Sous-classer les repositories pour surcharger le SQL
- Pros : contrôle total
- Cons : les méthodes SQL sont des constantes privées, pas de point d'extension public ;
  nécessiterait de copier-coller tout le code du repository
- Rejeté : couplage fort avec l'implémentation interne, dette de maintenance

### Utiliser un type domain PostgreSQL avec cast implicite
- Pros : transparent pour l'application
- Cons : configuration PostgreSQL non standard, complexité opérationnelle
- Rejeté : over-engineering pour Phase 0

## Consequences
- Les IDs stockés sont des chaînes base64url (ex: `dYF7EGnRFFIXkpXi9XU2wg`), pas des octets
- Les comparaisons et index fonctionnent normalement avec TEXT
- Aucun impact fonctionnel — Spring Security serialize/deserialize de façon cohérente
- À surveiller lors des mises à jour Spring Security : si `ArgumentPreparedStatementSetter`
  est remplacé par un binding typé, les colonnes devront peut-être repasser en BYTEA
