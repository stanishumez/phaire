# ADR-013 : Internationalisation de la console (frontend)

> Version anglaise : [ADR-013-i18n-console-frontend.en.md](ADR-013-i18n-console-frontend.en.md).

## Statut
Accepté

## Date
2026-12-05

## Contexte

La console React est monolingue français. Rien n'a été prévu pour la traduction :

- textes en dur dans le JSX de 14 fichiers (`console/frontend/src/routes`, `components`), y compris dans des attributs (`title`, `placeholder`, `aria-label`) et des appels `prompt()` ;
- dates formatées en dur avec `"fr-FR"` (4 occurrences) ;
- pluriels bricolés par concaténation (`outil{n > 1 ? "s" : ""} activé{…}`, `entrée(s)`), qui ne se transposent pas dans une autre langue ;
- `index.html` déclare `lang="fr"`.

La version anglaise est nécessaire pour les clients et prospects non francophones et pour les supports en anglais (articles, démonstrations). Les captures d'écran en anglais de décembre 2026 ont été obtenues sur une branche jetable (`capture/english-ui`) qui remplace les chaînes une à une, ce qui n'est pas maintenable.

Le produit vise le marché européen au-delà de la France : la console aurait dû être conçue en anglais d'abord. Cet ADR rétablit ce choix.

Langues visées : **anglais (langue de référence et langue par défaut) et français**. D'autres langues européennes pourront être ajoutées, sans engagement à ce jour.

## Décision

### 1. Bibliothèque : `i18next` + `react-i18next`

- Les traductions sont des modules TypeScript par langue, importés statiquement et inclus dans le bundle : `src/locales/en.ts` (`export const en = { … } as const`), la référence, et `src/locales/fr.ts`, typé `Translations`, la même structure que `en` avec des valeurs `string`. Pas de chargement HTTP, pas de backend i18next : pour deux langues et une console d'une quinzaine d'écrans, le gain d'un chargement à la demande ne compense pas un état « traductions en cours de chargement ».
- Les clés sont typées par augmentation du module `i18next` (`CustomTypeOptions.resources`, à partir de `en`). Une clé inexistante est donc une erreur `tsc`.
- Les clés suivent les écrans : `nav.*`, `dashboard.*`, `agents.*`, `agentDetail.*`, `tools.*`, `hitl.*`, `policies.*`, `audit.*`, `dpo.*`, `killSwitch.*`, `login.*`, et `common.*` pour ce qui est partagé (`cancel`, `save`, `loading`, `yes`, `no`, `unknownError`).
- `fallbackLng` vaut `en` : une chaîne absente d'une traduction s'affiche en anglais.
- Les pluriels utilisent les suffixes i18next (`_one` / `_other`), qui s'appuient sur `Intl.PluralRules`. Toutes les concaténations de pluriels actuelles sont supprimées.
- Le texte enrichi (liens dans une phrase, par exemple « No agents registered. *Declare a first agent* ») passe par le composant `<Trans>`.

### 2. Choix de la langue

Ordre de résolution :

1. préférence enregistrée par l'utilisateur dans `localStorage` (`phaire.lang`) ;
2. langue du navigateur (`navigator.languages`), si elle est prise en charge ;
3. anglais.

Un sélecteur de langue est ajouté en bas de la barre latérale, à côté du sélecteur de thème, sur le modèle de `lib/theme.ts`. Il est aussi affiché sur la page de connexion. Au changement de langue, `document.documentElement.lang` est mis à jour.

Un navigateur réglé en français obtient donc la console en français sans action de l'utilisateur ; tout autre navigateur l'obtient en anglais.

La préférence n'est pas enregistrée côté serveur. Avec le SSO OIDC (ADR-011), la revendication `locale` du jeton d'identité pourra servir de valeur par défaut. Cette évolution n'est pas nécessaire aujourd'hui.

### 3. Dates, nombres et durées

- Un module unique `lib/format.ts` expose `formatDateTime`, `formatDate`, `formatTime` et `formatRelative`. Il s'appuie sur `Intl.DateTimeFormat` et `Intl.RelativeTimeFormat` avec la langue courante. Plus aucun `"fr-FR"` ni `toLocale*String()` sans argument ne doit rester dans les composants.
- La fonction `relTime` du tableau de bord (« 5 min ago ») est remplacée par `formatRelative`.
- Le fuseau reste celui du navigateur. Les exports CSV restent en ISO 8601 UTC (ADR-014).

### 4. Codes du domaine : affichage traduit, code inchangé

Les codes du domaine (`PROPOSED`, `APPROVED`, `PRODUCTION`, `SUSPENDED`, `ARCHIVED`, `LOW` à `CRITICAL`, `DEV` / `STAGING` / `PRODUCTION`, `NONE` à `PROHIBITED`, `FULL` / `PSEUDONYMISED` / `METADATA_ONLY`, catégories d'outils, statuts HITL) restent les valeurs échangées avec l'API, OPA et les exports d'audit. Ils ne changent pas.

Leur affichage est traduit partout, badges compris, par des clés `enum.<type>.<CODE>` : `enum.agentStatus.APPROVED` → « Approved » / « Homologué », `enum.riskLevel.HIGH` → « High » / « Élevé ». Le badge porte le code brut en `title` (infobulle), pour qu'un opérateur puisse faire le lien avec une politique Rego, une trace Langfuse ou une ligne d'export.

Comme les types TypeScript des codes existent déjà (`AgentStatus`, `RiskLevel`, `ToolCategory`…), un objet `Record<AgentStatus, string>` dans les traductions rend une valeur oubliée détectable par `tsc`.

### 5. Ce qui n'est pas traduit

- **Le contenu saisi par les utilisateurs** (noms et descriptions d'agents et d'outils, libellés de politiques, code Rego) est affiché tel qu'il a été saisi. La console n'en gère pas plusieurs versions linguistiques.
- **Les noms propres et termes techniques** : Phaire, Kill Switch, HITL, OPA, MCP, Langfuse, passkey.
- **La page `/admin/setup` servie par Spring** (ADR-004) : elle est réservée à la création du premier compte et n'est utilisée qu'une fois.

### 6. Contrôles

- Parité des langues : comme `fr.ts` est typé `Translations`, une clé absente ou en trop dans `fr.ts` est une erreur `tsc -b`, déjà exécuté par `npm run build`. Il n'y a pas besoin de test dédié.
- Texte littéral resté dans le JSX : il est repéré à la revue de code. Le frontend n'a pas d'ESLint aujourd'hui ; si ESLint est introduit, la règle `i18next/no-literal-string` (en mode `jsx-text-only`) sera activée.
- Une clé inexistante est une erreur `tsc` ; une valeur française manquante ne peut pas exister (parité imposée par le type).

## Alternatives considérées

### Lingui
- Pour : extraction automatique des messages, catalogues compilés, bundle léger, syntaxe ICU.
- Contre : il faut ajouter une macro Babel ou SWC au build Vite et une étape d'extraction et de compilation dans le cycle de développement et la CI.
- Rejeté : pour deux langues et environ 300 chaînes, cette chaîne d'outillage n'apporte pas assez. À reconsidérer si des traducteurs externes rejoignent le projet (format PO).

### FormatJS (`react-intl`)
- Pour : ICU MessageFormat complet, s'appuie sur `Intl`.
- Contre : API plus verbeuse (`<FormattedMessage id=… />`, `intl.formatMessage`) et typage des clés moins direct.
- Rejeté.

### Paraglide (inlang)
- Pour : messages compilés en fonctions typées, élimination des traductions inutilisées.
- Contre : nécessite un compilateur et un plugin Vite supplémentaires, écosystème plus jeune.
- Rejeté.

### Français comme langue de référence et par défaut
- Pour : c'est la langue actuelle de l'équipe et des premiers clients.
- Contre : le produit vise l'Europe ; un prospect non francophone tomberait sur du français par défaut, et la référence technique (clés, textes source, messages d'API, données pré-seedées) resterait à deux langues.
- Rejeté : l'anglais est la référence ; le français est une traduction de premier rang, sélectionnée automatiquement pour les navigateurs francophones.

### Afficher les codes du domaine bruts dans les badges
- Pour : un seul vocabulaire entre la console, l'API, OPA et les exports.
- Contre : `PSEUDONYMISED` ou `LIMITED_RISK` en capitales dans une interface traduite est peu lisible pour un responsable métier ou un DPO.
- Rejeté : le code reste accessible en infobulle.

### Deux builds distincts, un par langue
- Pour : aucun code d'i18n à l'exécution.
- Contre : il faut déployer deux images et ne plus pouvoir changer de langue sans recharger depuis une autre URL.
- Rejeté.

### Traduction automatique par le navigateur
- Pour : aucun développement.
- Contre : la qualité dépend du navigateur, les termes métier sont mal traduits (HITL, « mise en production »), et le résultat ne convient pas à un produit commercial.
- Rejeté.

## Conséquences

- Nouvelle dépendance de production : `i18next` et `react-i18next`. Aucun nouvel outil de développement.
- Les 14 fichiers d'écrans et de composants qui contiennent du texte sont modifiés. Les chaînes anglaises de la branche `capture/english-ui` servent de base à `en.ts` ; les chaînes françaises actuelles deviennent `fr.ts`.
- `index.html` déclare `lang="en"` ; la valeur est corrigée à l'exécution selon la langue choisie.
- Toute nouvelle chaîne d'interface doit être ajoutée dans les deux fichiers dans la même PR. `tsc` vérifie la parité.
- Les messages d'erreur renvoyés par l'API sont traduits côté frontend à partir d'un code stable (ADR-014). Ils ne sont plus affichés bruts.
- Les données pré-seedées passent en anglais : une migration Flyway V12 renomme les libellés des politiques `llm-allowlist` et `mcp-allowlist` et traduit le commentaire Rego, uniquement si la politique n'a jamais été éditée (`updated_by = 'system'`, même règle que V11). Les migrations existantes ne sont pas modifiées (checksum Flyway).
- Les données de démonstration sont en anglais par défaut ; un jeu en français, si nécessaire, est un script de données, pas une migration.
- Références : ADR-004 (page `/admin/setup`), ADR-011 (OIDC, revendication `locale`), ADR-014 (contrat d'erreurs de l'API).
