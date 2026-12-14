# ADR-014 : Erreurs de l'API à codes stables, API indépendante de la langue

> Version anglaise : [ADR-014-api-erreurs-codes-stables.en.md](ADR-014-api-erreurs-codes-stables.en.md).

## Statut
Accepté

## Date
2026-12-05

## Contexte

L'internationalisation de la console (ADR-013) pose la question des textes produits par le backend.

État actuel :

- Les erreurs du domaine sont des `IllegalArgumentException` ou `IllegalStateException` dont le message est une phrase en anglais (`"Agent not found: …"`, `"An agent with technicalId '…' already exists"`). Aucun `@ControllerAdvice` ne les convertit : elles remontent par le mécanisme d'erreur par défaut de Spring Boot.
- Le frontend affiche parfois le corps brut de la réponse (`throw new Error(text || "Failed to create agent")` dans `api/agents.ts` et `api/tools.ts`). L'utilisateur peut donc voir une phrase anglaise, ou du JSON, au milieu d'une interface en français.
- Les exports CSV (audit, DPO) ont des en-têtes techniques en anglais (`id,requestedAt,agentNamespace,…`) et des valeurs brutes.
- L'anonymisation RGPD (`DpoUserUseCase`) écrit un libellé en français dans les données : `"[supprimé RGPD]"`.

Les consommateurs de l'API ne sont pas seulement la console. Il y a aussi le MCP Gateway, les nœuds n8n (ADR-009) et des scripts d'audit. Aucun d'eux n'a de langue d'affichage.

## Décision

### 1. Le backend ne traduit rien

L'API ne lit pas `Accept-Language`, n'a pas de `MessageSource` et ne renvoie pas de texte destiné à être affiché à l'utilisateur final. La traduction se fait uniquement dans la console.

### 2. Erreurs au format RFC 9457 avec un code stable

Un `@RestControllerAdvice` unique convertit les exceptions en `ProblemDetail` (`application/problem+json`), avec une propriété `code` :

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "An agent with technicalId 'invoice-reminders' already exists",
  "code": "agent.technical-id-taken",
  "params": { "technicalId": "invoice-reminders" }
}
```

- `code` : identifiant stable en kebab-case, préfixé par l'agrégat. Un code fait partie du contrat de l'API : on ne le renomme pas et on ne le réutilise pas pour une autre erreur.
- `params` : les valeurs à insérer dans le message traduit. Absent si vide.
- `detail` : une phrase en anglais pour les journaux et les intégrateurs. Elle n'est jamais affichée par la console.
- Le domaine lève une seule classe, `domain.shared.DomainException`, construite par `notFound`, `conflict`, `ruleViolation` ou `unauthorized`, avec son `code` et ses `params`. Le `@RestControllerAdvice` (`interfaces.rest.ApiExceptionHandler`) associe le type au statut HTTP : 404, 409, 422 ou 401.
- Les erreurs MVC standard passent par `ResponseEntityExceptionHandler` : `MethodArgumentNotValidException` donne 400 `validation.failed`, avec les champs en erreur dans `params.fields`. Les autres erreurs 4xx (JSON illisible, méthode non supportée…) donnent `request.invalid`.
- Toute exception non prévue renvoie un 500 avec `code: "internal"`, sans `detail`. La trace est journalisée côté serveur. Les exceptions de Spring Security sont relancées pour garder les 401 et 403 habituels.

Codes en vigueur :

| Code | Statut | `params` |
|---|---|---|
| `agent.not-found` | 404 | `id` ou `technicalId` |
| `agent.technical-id-taken` | 409 | `technicalId` |
| `agent.invalid-transition` | 422 | `action` (`approve`, `promote`), `status` |
| `agent.archived` | 422 | — |
| `tool.not-found` | 404 | `id` |
| `tool.name-taken` | 409 | `name` |
| `tool.secret-location-required` | 422 | `name` |
| `hitl.not-found` | 404 | `id` |
| `hitl.already-decided` | 409 | `status` |
| `policy.not-found` | 404 | `id` |
| `user.not-found` | 404 | `id` |
| `auth.invalid-refresh-token` | 401 | — |
| `validation.failed` | 400 | `fields` |
| `request.invalid` | 4xx | — |
| `internal` | 500 | — |

Les endpoints de résolution appelés par le MCP Gateway (`/api/agents/resolve/**`) gardent leur 404 sans corps : le gateway ne lit que le statut.

Côté console, un seul utilitaire `api/http.ts` lit `problem+json` et lève une `ApiError(code, params)`. Les écrans affichent `t("errors." + code, params)`, avec `errors.internal` comme valeur par défaut si le code n'a pas de traduction.

### 3. Exports et données

- **CSV** : les en-têtes restent les identifiants techniques actuels, en anglais. Les valeurs restent brutes (codes du domaine, dates ISO 8601 UTC). Un export d'audit doit pouvoir se comparer d'une période à l'autre et se traiter par script, quelle que soit la langue de la personne qui l'a lancé.
- **Valeurs écrites par le système** : le libellé d'anonymisation devient un marqueur neutre, `"[deleted]"`. La console peut afficher une traduction quand elle reconnaît ce marqueur. Les lignes déjà anonymisées ne sont pas migrées.

## Alternatives considérées

### Messages traduits côté backend (`MessageSource` + `Accept-Language`)
- Pour : un seul endroit pour les messages, et les clients sans interface reçoivent eux aussi un texte lisible.
- Contre : les traductions seraient réparties entre deux dépôts de chaînes (Java et React), le gateway et n8n devraient envoyer un en-tête de langue sans en avoir l'usage, et le contenu des réponses deviendrait variable, donc plus difficile à tester et à mettre en cache.
- Rejeté.

### Garder les messages anglais libres et les afficher tels quels
- Pour : aucun changement.
- Contre : la console afficherait de l'anglais au milieu d'une interface en français, et le frontend ne peut pas réagir à une erreur précise (par exemple mettre en évidence le champ `technicalId` en conflit) sans comparer des chaînes de caractères.
- Rejeté.

### Codes numériques (`E1042`)
- Pour : courts.
- Contre : illisibles dans les journaux et dans le code, il faut une table de correspondance, et les collisions sont plus probables entre agrégats.
- Rejeté au profit de codes textuels préfixés.

## Conséquences

- Nouveau `@RestControllerAdvice` et une exception du domaine. Les `IllegalArgumentException` et `IllegalStateException` métier des cas d'usage `agent`, `tool`, `hitl`, `dpo` et `auth` sont remplacées. Les erreurs du domaine, qui sortaient jusqu'ici en 500, ont maintenant leur statut (404, 409, 422 ; 401 pour un refresh token invalide).
- Les tests `@WebMvcTest` (ADR-007) vérifient le statut et le `code` des cas d'erreur, pas le texte de `detail`.
- Les nœuds n8n et le MCP Gateway peuvent s'appuyer sur `code`. Les anciennes réponses n'avaient pas de format défini, donc rien ne casse.
- La liste des codes est tenue dans le tableau ci-dessus. Chaque nouveau code est ajouté dans `errors.*` de `fr.ts` et `en.ts` (ADR-013) dans la même PR.
- Références : ADR-007 (tests `@WebMvcTest`), ADR-009 (n8n), ADR-013 (i18n de la console).
