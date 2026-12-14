# Glossaire des acronymes

## A2A

**Agent-to-Agent**. Standard ouvert d'interopérabilité entre agents (gouvernance Linux Foundation) : chaque agent est décrit par une Agent Card auto-descriptive, et la délégation de tâches inter-agents est normalisée, y compris les états d'interruption pour validation humaine. Dans ce document, A2A est suivi comme compatibilité future, après la sécurisation du périmètre MCP ; le catalogue est toutefois conçu A2A-ready (import/export d'Agent Cards).

## ABAC

**Attribute-Based Access Control**. Modèle de contrôle d'accès fondé sur des attributs comme le rôle, le contexte, l'heure, l'environnement ou la classification des données.

## AD

**Active Directory**. Annuaire d'identités Microsoft souvent utilisé en entreprise pour l'authentification, les groupes et les politiques d'accès.

## AI

**Artificial Intelligence**. Terme anglais pour intelligence artificielle, utilisé notamment dans les expressions **AI Act** et **AI Governance Control Plane**.

## API

**Application Programming Interface**. Interface exposée par un service pour permettre à d'autres composants logiciels de l'utiliser de manière structurée.

## AWS

**Amazon Web Services**. Plateforme cloud d'Amazon. Le document mentionne Cedar comme alternative issue de l'écosystème AWS pour les politiques d'autorisation.

## CI

**Continuous Integration**. Pratique d'intégration continue consistant à valider automatiquement des changements de code ou de configuration avant déploiement.

## CSI

**Container Storage Interface**. Standard Kubernetes permettant aux systèmes de stockage et de secrets d'être montés dans les pods. Ici, il sert à injecter des secrets OpenBao sans persistance disque.

## CSV

**Comma-Separated Values**. Format texte tabulaire utilisé pour des exports simples, notamment les exports d'audit.

## CV

**Curriculum Vitae**. Document de parcours professionnel. Il apparaît comme exemple de donnée RH soumise à des règles d'accès spécifiques.

## DORA

**Digital Operational Resilience Act**. Règlement européen portant sur la résilience opérationnelle numérique du secteur financier.

## DPO

**Data Protection Officer**. Délégué à la protection des données chargé de piloter et contrôler la conformité RGPD.

## DSI

**Direction des Systèmes d'Information**. Fonction responsable du système d'information, des infrastructures, des applications et de leur gouvernance.

## ETI

**Entreprise de Taille Intermédiaire**. Catégorie d'entreprise située entre la PME et le grand groupe.

## GPT

**Generative Pre-trained Transformer**. Famille de modèles de langage génératifs. Le document cite GPT-4 comme exemple de modèle pouvant être interdit par policy.

## HDS

**Hébergement de Données de Santé**. Certification française applicable à l'hébergement de données de santé.

## HITL

**Human-in-the-Loop**. Mécanisme de validation humaine dans une boucle d'exécution automatisée, utilisé pour les actions sensibles ou réglementées.

## HTTP

**Hypertext Transfer Protocol**. Protocole applicatif utilisé pour exposer des APIs et intégrer les agents via des standards ouverts.

## IA

**Intelligence Artificielle**. Ensemble de techniques permettant à des systèmes logiciels d'exécuter des tâches associées au raisonnement, au langage, à la décision ou à la perception.

## IAM

**Identity and Access Management**. Gestion des identités et des accès. Dans l'architecture, elle encadre les identités machine des agents.

## IBAN

**International Bank Account Number**. Identifiant international de compte bancaire, traité comme donnée sensible dans la détection de PII.

## ID

**Identifier**. Identifiant unique permettant de corréler un agent, un workload, un run ou une trace.

## IP

**Intellectual Property**. Propriété intellectuelle. Le document identifie le MCP Gateway et la console comme couches de différenciation produit Netvolution.

## JWS

**JSON Web Signature**. Standard de signature de documents JSON. Il permet de signer les Agent Cards A2A, rendant l'homologation d'un agent vérifiable cryptographiquement par tout consommateur.

## K8s

**Kubernetes**. Abréviation courante de Kubernetes, orchestrateur de conteneurs utilisé comme socle zero-trust de la plateforme.

## LLM

**Large Language Model**. Modèle de langage de grande taille, utilisé par les agents pour générer, analyser ou transformer du texte.

## M2M

**Machine-to-Machine**. Communication directe entre deux services sans utilisateur humain dans la boucle. Pour les agents IA non résidents du cluster, l'authentification M2M repose sur le flux OAuth *client credentials*, qui délivre un jeton scopé et expirable.

## MFA

**Multi-Factor Authentication**. Authentification multifacteur combinant plusieurs preuves d'identité, par exemple passkey et TOTP.

## MCP

**Model Context Protocol**. Protocole standardisant l'accès des applications LLM à des outils et ressources externes.

## MVP

**Minimum Viable Product**. Première version démontrable et exploitable d'un produit, limitée aux fonctionnalités essentielles.

## NIR

**Numéro d'Inscription au Répertoire**. Identifiant national français, couramment appelé numéro de sécurité sociale, considéré comme donnée très sensible.

## NIS2

**Network and Information Security Directive 2**. Directive européenne renforçant les obligations de cybersécurité pour les entités critiques et importantes.

## NVMe

**Non-Volatile Memory Express**. Interface de stockage haute performance utilisée pour les disques SSD modernes.

## OAuth

**Open Authorization**. Cadre standard de délégation d'autorisation. Sa version 2.1 sous-tend l'authentification machine-to-machine (M2M) des agents et le SSO d'entreprise via OIDC.

## OIDC

**OpenID Connect**. Protocole d'authentification construit au-dessus d'OAuth 2.0, utilisé pour le SSO d'entreprise.

## OPA

**Open Policy Agent**. Moteur de policy-as-code permettant d'évaluer des règles déclaratives, notamment sur les modèles, outils MCP et opérations d'administration.

## OVH

**OVHcloud**. Fournisseur cloud européen envisagé pour l'hébergement managé et le stockage objet souverain.

## OWASP

**Open Worldwide Application Security Project**. Organisation publiant des référentiels de sécurité applicative, dont le OWASP LLM Top 10.

## PAM

**Privileged Access Management**. Gestion des accès privilégiés. Le document transpose ces pratiques aux agents IA autonomes.

## PDF

**Portable Document Format**. Format de document final généré à partir du Markdown d'architecture.

## PII

**Personally Identifiable Information**. Donnée permettant d'identifier directement ou indirectement une personne, comme un nom, un email, un NIR ou un IBAN.

## PME

**Petite ou Moyenne Entreprise**. Catégorie d'entreprise ciblée par le scénario multi-tenant managé.

## PoC

**Proof of Concept**. Preuve de concept destinée à valider rapidement la faisabilité technique et le récit commercial.

## RAG

**Retrieval-Augmented Generation**. Technique combinant recherche documentaire ou vectorielle et génération par LLM.

## RBAC

**Role-Based Access Control**. Modèle de contrôle d'accès fondé sur des rôles attribués aux identités.

## REST

**Representational State Transfer**. Style d'architecture d'API HTTP utilisé pour exposer des interfaces simples et interopérables.

## RGPD

**Règlement Général sur la Protection des Données**. Règlement européen encadrant le traitement des données personnelles.

## RH

**Ressources Humaines**. Domaine métier manipulant des données personnelles ou sensibles, utilisé comme exemple de périmètre d'accès.

## RSSI

**Responsable de la Sécurité des Systèmes d'Information**. Fonction responsable de la sécurité du SI et interlocuteur clé pour la crédibilité zero-trust.

## S3

**Simple Storage Service**. Modèle de stockage objet popularisé par AWS et repris par de nombreux fournisseurs, dont OVHcloud.

## SaaS

**Software as a Service**. Modèle de fourniture logicielle où la plateforme est opérée comme service managé.

## SDK

**Software Development Kit**. Kit de développement facilitant l'intégration à une plateforme ou une API.

## SI

**Système d'Information**. Ensemble des ressources numériques, applications, données, identités et infrastructures d'une organisation.

## SPIFFE

**Secure Production Identity Framework For Everyone**. Standard d'identité cryptographique pour workloads, envisagé pour renforcer l'identité machine des agents.

## SPIRE

**SPIFFE Runtime Environment**. Implémentation de référence de SPIFFE permettant d'émettre et gérer des identités de workloads.

## SQL

**Structured Query Language**. Langage standard de requête et manipulation des bases de données relationnelles.

## SRE

**Site Reliability Engineering**. Discipline d'exploitation visant la fiabilité, l'automatisation et l'observabilité des plateformes.

## SSD

**Solid-State Drive**. Support de stockage à mémoire flash, utilisé pour le stockage local rapide des données chaudes.

## SSO

**Single Sign-On**. Authentification unique permettant à un utilisateur d'accéder à plusieurs applications via une identité centralisée.

## TOTP

**Time-Based One-Time Password**. Code temporaire généré à partir du temps, souvent utilisé comme second facteur d'authentification.

## TTL

**Time To Live**. Durée de validité d'une donnée, d'un secret ou d'une mémoire avant expiration ou purge.

## UI

**User Interface**. Interface utilisateur. Le document mentionne ShadCN UI pour la console frontend.

## URL

**Uniform Resource Locator**. Adresse permettant d'identifier une ressource ou un endpoint réseau.

## US

**United States**. États-Unis. Le document mentionne le risque concurrentiel d'acteurs américains face au positionnement souverain européen.

## VM

**Virtual Machine**. Machine virtuelle utilisée comme unité d'hébergement possible dans certains scénarios de déploiement.
