# Task Management API

REST API pre správu úloh s JWT autentifikáciou a autorizáciou podľa vlastníctva.
Zadanie: <https://github.com/GoodRequest/Backend-Java-Assignment>

Používateľ sa zaregistruje, prihlási sa a dostane JWT token. `USER` vidí a spravuje len
vlastné úlohy, `ADMIN` vidí všetko a jediný smie meniť roly a preraďovať úlohy medzi vlastníkmi.

## Obsah

- [Požiadavky](#požiadavky)
- [Rýchly štart — stačí Docker](#rýchly-štart--stačí-docker)
- [Vývojový režim (hybrid)](#vývojový-režim-hybrid)
- [Testy](#testy)
- [Autentifikácia (JWT)](#autentifikácia-jwt)
- [Testovacie credentials](#testovacie-credentials)
- [Prehľad endpointov](#prehľad-endpointov)
- [Postman kolekcia](#postman-kolekcia)
- [Databáza a migrácie](#databáza-a-migrácie)
- [Technológie](#technológie)
- [Rozhodnutia pri implementácii](#rozhodnutia-pri-implementácii)

## Požiadavky

| Nástroj | Kedy je potrebný |
|---|---|
| **Docker + Docker Compose** | **Vždy.** Spustenie aj vývoj stoja na Postgrese v kontajneri. |
| **JDK 25** | **Len pre vývoj a `./mvnw verify`.** Na *spustenie* aplikácie ho netreba — multi-stage `Dockerfile` si build spraví vo vlastnom `eclipse-temurin:25-jdk`. |

Maven nie je potrebný — v repozitári je Maven Wrapper (`./mvnw`).

## Rýchly štart — stačí Docker

Spustí celý stack (PostgreSQL + aplikáciu) v Dockeri. Lokálny JDK ani Maven netreba.

```bash
git clone https://github.com/Andyckooo/task-management-api.git
cd task-managament-api

cp .env.example .env
# V .env nastav aspoň POSTGRES_PASSWORD a JWT_SECRET (vygeneruj napr. `openssl rand -base64 48`).

docker compose --profile app up --build
```

- API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

Prečo `--profile app`: služba `app` je v `docker-compose.yml` zámerne za profilom, takže bez neho
by `docker compose up` naštartoval len databázu (viď [vývojový režim](#vývojový-režim-hybrid)).
Celý stack sa preto dvíha práve s aktivovaným profilom `app`.

> `POSTGRES_PASSWORD` je v compose povinné (bez neho `docker compose` zlyhá s jasnou hláškou —
> žiadne verejne známe default heslo v repozitári). `JWT_SECRET` vyžaduje samotná aplikácia:
> prázdna hodnota zhodí štart cez validáciu v `JwtProperties` (`@NotBlank`), nie až pri prvom logine.

## Vývojový režim (hybrid)

Postgres beží v Dockeri, aplikácia natívne na hostiteľovi. Toto je pri vývoji rýchlejšie —
odpadá rebuild image pri každej zmene a funguje natívny debug.

```bash
cp .env.example .env               # nastav POSTGRES_PASSWORD

docker compose up -d               # naštartuje LEN databázu (app je za profilom `app`)

# JWT_SECRET si musíš dodať do prostredia sám — `.env` číta docker compose, nie Spring Boot:
export JWT_SECRET=$(openssl rand -base64 48)     # bash / zsh
#   PowerShell:  $env:JWT_SECRET = "…"

./mvnw spring-boot:run             # API na :8080
```

Prečo `docker compose up -d` zdvihne len databázu: služba `app` je za profilom `app`, takže sa
bez neho neaktivuje. Vďaka tomu sa lokálne bežiaca aplikácia na porte 8080 nezrazí s druhou
inštanciou v kontajneri. Connection detaily k databáze (vrátane namapovaného portu) si
`spring-boot-docker-compose` prečíta priamo z bežiaceho kontajnera — do `.env` ich písať netreba.

## Testy

```bash
./mvnw verify                        # build + všetky testy
./mvnw test -Dtest=TaskServiceTest   # jeden test
```

Integračné testy bežia na **Testcontainers** (reálny PostgreSQL v kontajneri), takže overia aj
Liquibase migrácie. **Nezávisia od bežiaceho `docker compose`** — Testcontainers si kontajner
zdvihne sám; stačí, aby bol dostupný Docker daemon.

## Autentifikácia (JWT)

Stateless JWT. Token nesie email (subject) a rolu (claim `role`), platí štandardne **1 hodinu**
(nastaviteľné cez `JWT_EXPIRATION`, napr. `30m`, `24h`).

**1. Získaj token** — `POST /api/auth/login`:

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@taskmanagement.sk","password":"Admin123!"}'
```

```json
{ "token": "eyJhbGciOiJIUzI1NiJ9…", "expiresIn": 3600, "role": "ADMIN" }
```

`expiresIn` je platnosť v sekundách od vydania (nie absolútny čas) — klient si z toho spočíta,
kedy si má vyžiadať nový token.

**2. Posielaj token** v hlavičke `Authorization`:

```bash
curl http://localhost:8080/api/tasks \
  -H 'Authorization: Bearer eyJhbGciOiJIUzI1NiJ9…'
```

Nesprávne prihlasovacie údaje vracajú **401 s rovnakou hláškou** pre neexistujúci email aj zlé
heslo — API neprezrádza, ktoré emaily sú registrované.

**V Swagger UI** klikni na **Authorize** a vlož samotný token (bez prefixu `Bearer`). Verejné
`/api/auth/**` endpointy zostávajú bez zámku.

## Testovacie credentials

Seed dáta (`003-seed-data.yaml`) zakladajú tri účty — heslá sú v repozitári len ako BCrypt hashe:

| Rola | Email | Heslo |
|---|---|---|
| `ADMIN` | `admin@taskmanagement.sk` | `Admin123!` |
| `USER` | `jana.novakova@taskmanagement.sk` | `User123!` |
| `USER` | `peter.horvath@taskmanagement.sk` | `User123!` |

Jana má tri úlohy naprieč statusmi — dá sa na nej ukázať stránkovanie aj filter podľa statusu,
a zároveň to, že Peter jej úlohy vôbec nevidí.

## Prehľad endpointov

Kompletná interaktívna dokumentácia je v **Swagger UI**: <http://localhost:8080/swagger-ui.html>
(OpenAPI JSON: <http://localhost:8080/v3/api-docs>).

### Auth — verejné (bez tokenu)

| Metóda | Cesta | Popis |
|---|---|---|
| `POST` | `/api/auth/register` | Registrácia — vždy vytvorí účet s rolou `USER`. |
| `POST` | `/api/auth/login` | Prihlásenie → JWT token. |

### Users — vyžadujú token

| Metóda | Cesta | Prístup |
|---|---|---|
| `GET` | `/api/users` | Len `ADMIN`. |
| `GET` | `/api/users/{id}` | `USER` seba, `ADMIN` kohokoľvek. |
| `PUT` | `/api/users/{id}` | `USER` seba (bez zmeny roly), `ADMIN` kohokoľvek. |
| `DELETE` | `/api/users/{id}` | `USER` seba, `ADMIN` kohokoľvek. Vlastníka úloh nemožno zmazať → 409. |

### Tasks — vyžadujú token

| Metóda | Cesta | Prístup |
|---|---|---|
| `POST` | `/api/tasks` | `USER` len pod sebou (cudzí `ownerId` → 403); `ADMIN` komukoľvek. |
| `GET` | `/api/tasks` | Zoznam so stránkovaním, filtrom a hľadaním (viď nižšie). `USER` len vlastné. |
| `GET` | `/api/tasks/{id}` | `USER` len vlastné (inak 403), `ADMIN` všetky. |
| `PUT` | `/api/tasks/{id}` | Úprava title/description. `USER` len vlastné. |
| `DELETE` | `/api/tasks/{id}` | `USER` len vlastné. |
| `PATCH` | `/api/tasks/{id}/status` | Zmena stavu — vlastník aj `ADMIN`. |
| `PATCH` | `/api/tasks/{id}/owner` | Preradenie vlastníka — **len `ADMIN`**. |

Query parametre pre `GET /api/tasks`:

| Param | Default | Popis |
|---|---|---|
| `page` | `0` | Číslo stránky (od 0). |
| `size` | `20` | Veľkosť stránky, **capnuté na 100**. |
| `sort` | `id,asc` | `pole,smer`; `pole` len z whitelistu: `id`, `title`, `status`, `createdAt`. |
| `status` | — | Filter podľa stavu: `NEW`, `IN_PROGRESS`, `DONE`. |
| `title` | — | Hľadanie v titulku, case-insensitive `LIKE`. |

Obmedzenie „`USER` vidí len svoje úlohy" sa aplikuje **v service vrstve**, nie cez query
parameter — klient si cudzie dáta nevie vypýtať.

Všetky chyby vracajú jednotný `ErrorResponse`
(`timestamp, status, error, message, path, validationErrors[]`) — vrátane 401/403 z bezpečnostného
filter chainu, ktoré `@RestControllerAdvice` sám nezachytáva.

## Postman kolekcia

V `docs/postman/` je pripravená Postman kolekcia aj prostredie:

- `Task-Management-API.postman_collection.json` — všetky endpointy rozdelené do priečinkov
  **Authentication / Users / Tasks**, s predvyplnenými telami requestov.
- `Task-Management-API.postman_environment.json` — prostredie `Task Management API - Local`
  s `baseUrl` a testovacími credentials.

**Použitie:**

1. V Postmane **Import** → potiahni oba súbory (prípadne `File → Import`).
2. *(Voliteľné)* vpravo hore zvoľ prostredie **Task Management API - Local**. Nie je nutné —
   kolekcia má rozumné defaulty (`baseUrl`, credentials) ako collection variables, takže funguje
   aj bez zvoleného prostredia.
3. Spusti **Authentication → Login as ADMIN** (alebo **Login as USER (Jana)**). Test skript pri
   requeste uloží JWT z odpovede do premennej `token`.
4. Ostatné requesty posielajú `Authorization: Bearer {{token}}` automaticky (dedia auth z kolekcie),
   token nemusíš nikam kopírovať. Aktívna je tá rola, ktorej login si spustil naposledy.

Premenná `taskId` (a `userId`) mieri na seed dáta, takže detail/update/delete fungujú hneď;
**Create task** navyše prepíše `taskId` na id práve vytvorenej úlohy, takže sa dá plynulo zreťaziť.

**Alternatíva — vygenerovať kolekciu z OpenAPI.** Namiesto priloženého súboru si vieš kolekciu
nechať vytvoriť priamo z bežiacej aplikácie: v Postmane cez **Import** vlož URL OpenAPI JSON
<http://localhost:8080/v3/api-docs> a Postman z nej vygeneruje requesty pre všetky endpointy. Takáto
kolekcia je vždy zosynchronizovaná so stavom API, ale **neobsahuje** test skript na uloženie tokenu
ani predvyplnené telá requestov — to je pridaná hodnota priloženej kolekcie.

## Databáza a migrácie

- **PostgreSQL 16.** Schému vlastní **Liquibase** — Hibernate má `ddl-auto: validate`, takže
  ju smie len overiť, nikdy meniť.
- Changelogy: `src/main/resources/db/changelog/`
  - `001-create-users.yaml` — tabuľka `users` (email `UNIQUE`).
  - `002-create-tasks.yaml` — tabuľka `tasks`, FK `owner_id → users.id`
    **bez `ON DELETE CASCADE`** (dáta sa nemajú ticho strácať — mazanie vlastníka úloh blokuje aj DB).
  - `003-seed-data.yaml` — demo účty a úlohy.
- Migrácie bežia automaticky pri štarte aplikácie.

### Pripojenie GUI nástrojom (DBeaver, pgAdmin, IntelliJ, VS Code)

Databáza v kontajneri je dostupná z hostiteľa — stačí, aby kontajner bežal (`docker compose up -d`).
Pripoj sa týmito údajmi; hodnoty zodpovedajú tvojmu `.env`:

| Pole | Hodnota |
|---|---|
| Host | `localhost` |
| Port | `POSTGRES_PORT` z `.env` — default `5432`. Ak už na 5432 počúva lokálne nainštalovaný Postgres, nastav si napr. `5433`. |
| Database | `POSTGRES_DB` — default `taskdb` |
| User | `POSTGRES_USER` — default `taskuser` |
| Password | `POSTGRES_PASSWORD` z `.env` |

Port je port na **hostiteľovi**; kontajner interne počúva vždy na `5432` bez ohľadu na mapovanie.
Heslo nie je v repozitári — je to hodnota, ktorú si nastavil v `.env` (`POSTGRES_PASSWORD`),
nie žiadny verejne známy default (viď bezpečnostné pravidlo 7).

## Technológie

Java 25 · Spring Boot 4.1 · Spring Security + JWT (`jjwt`) · Spring Data JPA · PostgreSQL 16 ·
Liquibase · springdoc-openapi (Swagger UI) · JUnit 5 + Mockito + MockMvc + Testcontainers ·
Maven Wrapper · Docker / Docker Compose.

## Rozhodnutia pri implementácii

Kľúčové vedomé rozhodnutia (detailné zdôvodnenia sú v telách jednotlivých commitov):

| # | Rozhodnutie |
|---|---|
| **R1** | Package štruktúra **po doménach, nie po vrstvách** (`config`, `security`, `common.error`, `user`, `task`) — každá doména má vlastný `dto/`. |
| **R2** | Zmazanie používateľa, ktorý vlastní úlohy → **409 Conflict**, nie kaskádové mazanie. Úlohy treba najprv preradiť. |
| **R3** | Duplicitný email pri **update** používateľa sa kontroluje rovnako ako pri registrácii → **409**. |
| **R4** | Ak `USER` pošle cudzí `ownerId` pri vytváraní úlohy → **403**, nie tiché prepísanie na vlastné ID. |
| **R5** | Pagination: `size` capnuté na **100**, `sort` obmedzený na whitelist polí — inak by si klient vypýtal `sort=password` alebo `size=1000000`. |
| **R6** | Heslá v seed dátach sú **predgenerované BCrypt hashe** — čisté heslo sa do repozitára nedostane. |
| **R7** | Spustenie je **hybridné**: dev = Postgres v Dockeri + app na hostiteľovi; overenie/CI = celý stack v Dockeri cez profil `app`. Multi-stage `Dockerfile` → na spustenie netreba lokálny JDK. |

Ďalšie bezpečnostné rozhodnutia:

- **Registrácia vždy priradí rolu `USER`** — registráciou sa nikto nestane adminom; rolu mení len `ADMIN`.
- **Heslo sa nikdy nevracia** v žiadnej response.
- **Neúspešný login vracia rovnakú hlášku** pre neexistujúci email aj zlé heslo.
- **Email sa normalizuje na lowercase** pri registrácii, logine aj update — `admin@…` a `Admin@…` sú ten istý účet.
- **Secrety len cez env premenné** (`JWT_SECRET`, DB heslo). Do gitu ide `.env.example`, nie `.env`.
