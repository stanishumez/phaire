# Phaire Design System

Version 1.2 — palette « papier & encre » dérivée des illustrations paper art

Ce document est la référence unique concernant le design de l'application.

Toute modification de l'interface doit respecter ce document.

L'objectif est de conserver une identité graphique cohérente au fil du développement.

La source de vérité technique des jetons est `console/frontend/src/app.css`.

---

# Stack

L'interface est développée avec :

- React 19 + TypeScript
- Tailwind CSS 4 (jetons OKLCH dans `app.css`)
- TanStack Router + TanStack Query
- Lucide (icônes)
- Vite

Les composants sont écrits à la main, en Tailwind, dans le projet.

Il n'y a pas de bibliothèque de composants tierce (pas de shadcn/ui à ce jour).

Ne jamais réinventer un composant qui existe déjà dans le code.

Toujours réutiliser le vocabulaire visuel en place : mêmes boutons, mêmes chips, mêmes cartes.

Si shadcn/ui est adopté un jour, ce document devra être révisé.

---

# Philosophie

Phaire est une console de gouvernance.

Le design doit évoquer :

- maîtrise
- calme
- précision
- confiance

Le design ne cherche jamais à montrer "de l'intelligence artificielle".

L'utilisateur pilote une infrastructure.

Pas un chatbot.

---

# Inspirations

Les références sont :

- Apple
- Linear
- Notion
- Arc Browser
- Vercel
- Raycast
- Muji

Pas :

- cyberpunk
- science-fiction
- dashboards "hacker"

---

# Principe

Le design est volontairement minimaliste.

La simplicité prime toujours sur la décoration.

Chaque élément affiché doit avoir une utilité.

---

# Thèmes

Deux mondes, un seul hue, une seule personnalité :

- **clair : le monde papier** — surfaces chaudes crème, textes encre froide
- **sombre : le monde encre** — le texte du clair (#20233A) devient la surface, les textes deviennent papier

Le sombre reste le thème par défaut (supervision, sessions longues, écrans multiples).

Le clair est un citoyen de première classe, pas une variante dégradée.

Mécanisme : la rampe de neutres est inversée par la classe `.light` sur `<html>`.

Les couleurs adaptatives (`--color-brand-fg`, `--color-gold-fg`, `--color-white`) basculent automatiquement.

Toute nouvelle surface doit être vérifiée dans les deux thèmes.

---

# Couleurs

La palette est volontairement réduite. Elle dérive des illustrations paper art,
pas du logo Netvolution : en registre produit, l'interface a sa propre identité.

## Fond et surfaces (monde papier, thème clair)

- Background : `#F7F4F1`
- Surface (cartes) : `#FFFFFF`
- Surface secondaire : `#EBE6E3`
- Bordures : `#E6E2DF` puis `#D4D0CC`

## Couches papier

`#EBE6E3` · `#D9D8DA` · `#C1C6D2` · `#A9AEBB`

Réservées aux illustrations et surfaces spéciales (`paper-1` à `paper-4`).

## Texte (encre froide)

- Principal : `#20233A`
- Secondaire : `#646A7E` (corrigé pour ≥ 4,5:1 sur papier)
- Faible : `#9BA0B1` — **jamais en texte** ; bordures, icônes, états désactivés uniquement

## Monde encre (thème sombre)

Le hue de l'encre (#20233A) engendre la rampe sombre : fond `#14172A`,
surface `#20233A`, textes papier. Voir `app.css`.

## Primaire violet

- Primary : `#625FA1` (`--color-brand`)
- Hover : `#514D90`
- Light : `#8B88C3` (texte primaire sur fond sombre)

Réservé aux éléments interactifs :

- actions primaires
- liens et navigation active
- focus

Jamais décoratif. En texte, toujours `text-brand-fg` (adaptatif) :
le violet Light est illisible sur papier, le violet Primary est faible sur encre.

Sur fond primaire, le texte est blanc.

## Or désaturé — décisions en attente

`#C2A05C` (`--color-gold`), texte adaptatif `--color-gold-fg`
(`#8A6D2F` sur papier, `#CBAD6D` sur encre).

Réservé au HITL : l'or signifie « une décision humaine vous attend ».

Ne jamais le confondre avec le primaire : l'or est un état, le violet est une action.

## Statuts

Tous désaturés, dans l'esprit de la palette :

- sauge (`emerald-*` remappé) : opérationnel, conforme
- or désaturé : attente d'une décision humaine
- ocre (`orange-*` remappé) : risque élevé
- brique (`red-*` remappé) : danger, kill switch, rejet

« Jamais de rouge vif » s'applique au décoratif : le danger fonctionnel
reste rouge, mais brique, pas écarlate.

Les rampes Tailwind `indigo / emerald / red / orange / amber / blue / violet / cyan`
sont remappées vers la palette dans `app.css` : ne pas utiliser d'autres rampes.

---

# Typographie

Deux familles, chacune avec un rôle strict :

- **Inter Variable** : interface (titres, labels, corps, boutons)
- **JetBrains Mono Variable** : données (identifiants, compteurs, horodatages, code)

Ne jamais introduire une troisième famille.

Ne jamais utiliser le mono pour du texte d'interface, ni Inter pour un identifiant technique.

Chiffres tabulaires (`tabular-nums`) sur tous les compteurs et horodatages.

Hiérarchie simple, échelle fixe (pas de tailles fluides) :

- titre de page : `text-xl font-semibold tracking-tight`
- titre de section : `text-sm font-medium`
- corps : `text-sm`
- métadonnées : `text-xs`

---

# Icônes

Lucide uniquement (seule bibliothèque installée).

Toujours des icônes outline. Éviter les icônes pleines.

Tailles : `w-4 h-4` dans la navigation et les listes, `w-3.5 h-3.5` dans le texte.

Toute icône décorative porte `aria-hidden`.

Tabler Icons n'est acceptable que s'il est ajouté explicitement aux dépendances.

---

# Radius

Utiliser le vocabulaire en place :

- `rounded-md` : boutons, contrôles, items de navigation
- `rounded-lg` : cartes, panneaux, surfaces
- `rounded-full` : pastilles, points d'état, badges

Éviter les angles vifs. Ne pas introduire de nouvelles valeurs sans raison.

---

# Ombres

Dans un monde papier, l'ombre douce est le langage de la profondeur.

Une seule ombre : `shadow-diffuse` — `0 8px 24px rgba(32,35,58,.08)`.

Diffuse, grande, très faible. Appliquée aux cartes et aux surfaces flottantes.

Les bordures restent présentes : l'ombre complète, elle ne remplace pas.

Pas de glow. Pas d'effet néon. Pas d'ombre noire marquée.

En thème sombre, l'ombre disparaît naturellement ; les bordures portent la profondeur.

---

# Espacements

Toujours privilégier :

plus de vide

plutôt que

plus de décorations.

Les interfaces doivent respirer.

Conteneur de page : `p-6 lg:p-8 max-w-6xl`.

---

# Backgrounds

L'application utilise des fonds unis.

Très légèrement teintés navy (la rampe encre, jamais un gris neutre).

Jamais de texture.

Jamais d'image.

Exception :

la page de connexion.

---

# Page de connexion

La page de connexion est la seule page utilisant une illustration.

Cette illustration fait partie de l'identité visuelle.

Fichiers (AVIF optimisé ~65 Ko, repli PNG) :

- `public/bg-landscape.avif` / `.png` : orientation paysage
- `public/bg-portrait.avif` / `.png` : orientation portrait

Sélection par `<picture>` avec media query `orientation`.

La page de connexion est hors thème : elle impose le monde papier
(couleurs littérales), quel que soit le thème de l'utilisateur.

Style :

- paper art
- kirigami
- couches
- ombres réelles
- formes topographiques
- minimalisme

L'illustration est la source de la palette : crème et strates bleu-violet.

Le bouton passkey est au primaire violet, texte blanc.

Ne jamais utiliser :

- robots
- cerveaux
- circuits
- réseaux neuronaux
- hexagones
- paysages futuristes

Cette illustration reste décorative.

Elle ne doit jamais nuire à la lisibilité de la carte d'authentification.

---

# Illustrations

Les illustrations futures devront respecter le même univers.

Si une nouvelle illustration est créée :

elle doit reprendre le langage graphique du paper art.

Pas nécessairement les mêmes formes.

Mais :

- même lumière
- même palette
- mêmes ombres
- même sobriété

---

# Animations

Courtes : 150 à 250 ms.

Fluides : courbes ease-out (`--ease-out-quart`).

Subtiles : le mouvement signale un état, jamais une décoration.

Favoriser :

opacity

transform

translate

Éviter :

bounce

rotation

animations continues.

Une exception : la pastille `animate-pulse` sur une décision en attente (c'est un état).

`prefers-reduced-motion` est respecté globalement dans `app.css`. Ne pas le contourner.

---

# Tables

Limiter les bordures : `divide-y divide-gray-800` plutôt que des grilles.

Identifiants techniques en mono.

Beaucoup d'espace.

---

# Forms

Les formulaires doivent être les plus sobres possibles.

Un formulaire ne doit jamais ressembler à un panneau de configuration complexe.

---

# Dialogs

Peu de texte.

Actions clairement séparées.

Bouton principal toujours identifiable : fond primaire violet, texte blanc.

Les actions destructrices sont rouges et demandent confirmation (cf. kill switch).

---

# États

Tout composant interactif définit : défaut, hover, focus, actif, désactivé.

Toute donnée distante définit : chargement (skeleton `animate-pulse`), erreur, vide.

Les états vides enseignent l'interface : une phrase qui explique ce qui apparaîtra ici.

Jamais de spinner au milieu du contenu.

---

# Navigation

Navigation très simple.

Groupée par intention : Supervision, Gouvernance, Conformité.

Le kill switch est isolé en zone danger.

L'élément actif est au primaire violet. Toujours `aria-current="page"`.

La file HITL porte un badge or quand des décisions attendent.

---

# Responsive

Desktop first.

Mobile compatible.

Ne jamais sacrifier la lisibilité.

---

# Accessibilité

Respect WCAG AA.

Les contrastes sont prioritaires sur l'esthétique.

Règles minimales :

- texte courant : ≥ 4,5:1 (y compris à 11 px)
- `text-gray-500` est le plancher pour du texte ; `gray-600` (« faible ») est réservé aux bordures et icônes
- les couleurs de statut en texte utilisent des variantes `dark:` pour tenir dans les deux thèmes
- focus visible : anneau primaire global (`:focus-visible` dans `app.css`)

---

# Décisions

Lorsqu'un choix de design est possible :

1. choisir la solution la plus simple
2. choisir la solution la plus lisible
3. choisir la solution la plus cohérente avec l'existant

Jamais l'inverse.

---

# Règle générale

Si un nouveau composant donne l'impression
qu'il pourrait appartenir à Linear ou Notion,
alors la direction est probablement correcte.

S'il donne l'impression de provenir
d'un produit IA grand public,
il faut le simplifier.
