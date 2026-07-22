## Rozhodnutia, ktoré treba spraviť skôr než sa na ne narazí

Tieto sa v pôvodnom pláne stratili a prejavili by sa až za behu. Rieš ich v uvedenom commite.

| # | Otázka | Rozhodnutie | Kde |
|---|---|---|---|
| R1 | Package štruktúra | `sk.taskmanagement.andrejtoth` + balíky **po doménach, nie po vrstvách**: `config`, `security`, `common.error`, `user`, `task` (každá doména má vlastný `dto/`). Detailný rozpis je v `CLAUDE.md`. | commit 1 |
| R2 | Čo pri zmazaní usera, ktorý vlastní tasky? | **409 Conflict** s jasnou hláškou (nie kaskádové mazanie — dáta sa nemajú ticho strácať). Alternatíva pre ADMIN: najprv preradiť tasky. | commity 4 + 15 |
| R3 | Duplicitný email pri **update** usera | Rovnaká kontrola ako pri registrácii → 409 | commit 15 |
| R4 | `USER` pošle cudzí `ownerId` pri create tasku | **403**, nie tiché ignorovanie — klient sa má dozvedieť, že to nesmie | commit 18 |
| R5 | Neobmedzené `size` a ľubovoľné `sort` pole | Cap `size` na 100, `sort` obmedz na whitelist (`id`, `title`, `status`, `createdAt`) | commit 20 |
| R6 | Ako vygenerovať BCrypt hashe do seed dát | Jednorazový throwaway JUnit test, ktorý vypíše `new BCryptPasswordEncoder().encode("...")`; hashe skopíruj do changelogu a test zmaž | commit 7 |
| R7 | Ako sa spúšťa celá aplikácia? | **Hybrid.** Dev = Postgres v Dockeri + app na hostiteľovi (`spring-boot-docker-compose`); overenie/CI = celý stack v Dockeri cez compose profil `app`. Multi-stage Dockerfile → na spustenie netreba lokálny JDK. | commity 3 + 3b |

---

## Fáza 0 — Základ projektu (4 commity)

### 1. `chore: initialize spring boot project with maven wrapper`
- `git init` (repo zatiaľ neexistuje!)
- Spring Initializr: Web, Data JPA, Security, Validation, Liquibase, PostgreSQL driver
- `pom.xml` — `<maven.compiler.release>25</maven.compiler.release>`, pinnutý `lombok.version` 1.18.46+
- `mvnw`/`mvnw.cmd`, `.gitignore` (`target/`, `.idea/`, `.env`)
- `TaskManagementApiApplication.java` + **package štruktúra podľa R1**
- README stub (plný README príde v commite 27)

### 2. `chore: add claude code skills, agents and project rules`
Metodika ide do verzie **skôr, než vznikne prvý riadok biznis kódu** — recenzent v histórii vidí, že setup nebol dorobený spätne. Zadanie ju zároveň explicitne vyžaduje ako súčasť odovzdania.
- `CLAUDE.md`, `docs/COMMIT_PLAN.md` (tento súbor)
- `.claude/skills/` — `commit-step`, `explain`, `log-ai-usage`, `commit-message`
- `.claude/agents/` — `spring-reviewer`, `assignment-auditor`
- `.claude/settings.json` (allowlist; `settings.local.json` zostáva mimo gitu)
- `docs/AI_USAGE.md` — hlavička a formát záznamu
- **Telo commitu:** prečo review agent nemá právo zapisovať a prečo `git commit` nie je v allowliste

### 3. `build: add postgresql via docker compose and externalized datasource configuration`

Vývojové prostredie (R7, hybridná polovica). Aplikácia v tomto commite ešte beží na hostiteľovi.

- `docker-compose.yml` — služba `db`: `postgres:16-alpine`, healthcheck `pg_isready`, pomenovaný volume, port 5432
- `pom.xml` — `spring-boot-docker-compose` ako `<scope>runtime</scope><optional>true</optional>`
  **a zároveň zapísaný do existujúceho `<excludes>` bloku `spring-boot-maven-plugin`** (rovnaký
  mechanizmus, aký je tam už použitý pre Lombok). Je to čisto vývojová knižnica — do fat jaru
  ani do image sa nesmie dostať, inak by sa app v kontajneri pokúšala hovoriť s Docker daemonom.
- `application.yml`:
  - hodnoty výhradne cez env premenné s lokálnymi defaultmi:
    `${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/taskdb}`, rovnako username/password
  - `spring.jpa.hibernate.ddl-auto: validate` — schému vlastní Liquibase, nie Hibernate
  - `spring.docker.compose.lifecycle-management: start-only` — databáza prežije reštart aplikácie
    (default `start-and-stop` ju pri každom vypnutí app zhodí)
- **prázdny `src/main/resources/db/changelog/db.changelog-master.yaml` s `databaseChangeLog: []`**
  — `spring-boot-starter-liquibase` je už na classpath, takže bez tohto súboru app pri štarte spadne
  na chýbajúcom changelogu. Commit 4 doň len doplní `include`.
- `.env.example`
- **Telo commitu:** prečo docker-compose namiesto lokálnej inštalácie Postgresu; prečo env premenné
  s defaultmi na `localhost`; prečo je docker-compose podpora `optional` a vylúčená z jaru

### 3b. `build: containerize the application with a multi-stage dockerfile`

Nasadenie (R7, dockerizovaná polovica). Zámerne **samostatný commit** — commit 3 rieši *vývojové*
prostredie, 3b *spustiteľnosť bez lokálneho JDK*. Sú to dve odlišné rozhodnutia a v histórii sa
dajú obhájiť zvlášť.

- `Dockerfile` (multi-stage):
  - `builder`: `eclipse-temurin:25-jdk` → najprv `COPY .mvn/ mvnw pom.xml` + `./mvnw -B dependency:go-offline`
    (samostatná cache vrstva — zmena zdrojáku neinvaliduje stiahnuté závislosti) → `COPY src src`
    → `./mvnw -B package -DskipTests`
  - runtime: `eclipse-temurin:25-jre`, non-root používateľ, `COPY --from=builder …/*.jar app.jar`,
    `EXPOSE 8080`, `ENTRYPOINT ["java","-jar","app.jar"]`
  - `-DskipTests` je **zámerné**: integračné testy bežia na Testcontainers a ten by v build kontexte
    potreboval docker-in-docker. Testy sú vecou `./mvnw verify` na hostiteľovi a v CI.
- `.dockerignore` — `target/`, `.git/`, `.idea/`, `.env`, `docs/`, `.claude/`
- `docker-compose.yml` — pridať službu `app`:
  - `build: .`, **`profiles: ["app"]`**, port 8080
  - `depends_on: db: { condition: service_healthy }`
  - `SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/taskdb` (meno služby, nie `localhost`)
  - `JWT_SECRET: ${JWT_SECRET:-}` — **oprava pôvodného plánu.** Pôvodne tu bol required-marker
    `${JWT_SECRET:?…}`, lenže compose interpoluje **celý** súbor ešte pred filtrovaním profilov.
    Marker by teda zhodil aj `docker compose up -d` (dvíha len `db`) a s ním `./mvnw spring-boot:run`,
    lebo `spring-boot-docker-compose` si model číta cez `docker compose config`. Fail-fast na
    chýbajúcom secrete preto patrí do aplikácie, nie do compose — viď commit 10.
- **Telo commitu:** prečo multi-stage (výsledný image bez zdrojákov a Mavenu), prečo `-DskipTests`,
  prečo non-root, prečo je `app` za compose profilom

> **Prečo profil `app`.** Bez aktivovaného profilu naštartuje `docker compose up -d` len databázu.
> Vďaka tomu `spring-boot-docker-compose` pri `./mvnw spring-boot:run` zdvihne iba Postgres a nezrazí
> sa s lokálne bežiacou aplikáciou na porte 8080. Celý stack sa spustí cez
> `docker compose --profile app up --build`.

---

## Fáza 1 — Doména a persistencia (4 commity)

### 4. `feat(db): add liquibase changelogs for users and tasks tables`
- `db/changelog/db.changelog-master.yaml`
- `001-create-users.yaml` — id, first_name, surname, email (UNIQUE), password, role
- `002-create-tasks.yaml` — id, title, description, status, created_at, updated_at, owner_id
- FK `tasks.owner_id → users.id` **bez `ON DELETE CASCADE`** — viď R2; DB má mazanie aktívne blokovať
- Index na `tasks.owner_id` a `tasks.status`

### 5. `feat(domain): add user and task jpa entities with role and status enums`
- `User`, `Task`, `Role` (ADMIN, USER), `TaskStatus` (NEW, IN_PROGRESS, DONE)
- `@Enumerated(EnumType.STRING)` — **nikdy nie ordinal** (pridanie hodnoty do enumu by rozbilo dáta)
- Auditing: `@CreatedDate` / `@LastModifiedDate` + `@EnableJpaAuditing`
- `Task.owner` ako `@ManyToOne(fetch = LAZY)`

### 6. `feat(db): add repositories for user and task entities`
- `UserRepository` — `findByEmail`, `existsByEmail`, `existsByEmailAndIdNot` (pre R3)
- `TaskRepository extends JpaRepository, JpaSpecificationExecutor<Task>`
- `existsByOwnerId` (pre R2)

### 7. `feat(db): add seed data with admin, user and sample tasks`
- `003-seed-data.yaml` — 1× ADMIN, 2× USER, ~6 taskov naprieč statusmi a vlastníkmi
- Heslá ako **predgenerované BCrypt hashe** (postup v R6)
- ⚠️ **Nezadávať `id` natvrdo.** `id` je `GENERATED BY DEFAULT AS IDENTITY` (commit 4) a explicitná
  hodnota v inserte **neposunie sekvenciu** — prvá registrácia by potom dostala `id = 1` a spadla na
  `pk_users`. Seed píš bez `id` a `tasks.owner_id` naviaž cez `valueComputed:
  (select id from users where email = '…')`. Ak by explicitné `id` bolo predsa nutné, musí za seedom
  nasledovať `setval`.
- **Telo commitu:** vypísať testovacie credentials (a zopakovať ich v README)

---

## Fáza 2 — Chybový kontrakt (1 commit)

> **Presunuté pred controllery.** V pôvodnom pláne bol error handler až za auth endpointmi, takže prvé controllery by vracali chyby v inom tvare.

### 8. `feat(error): add global exception handler with unified error response`
- `ErrorResponse` record: `timestamp, status, error, message, path, validationErrors[]`
- `@RestControllerAdvice` pokrývajúci:
  - `ResourceNotFoundException` → 404
  - `MethodArgumentNotValidException` → 400 + zoznam field errorov
  - `AccessDeniedException` → 403
  - `DuplicateEmailException` → 409
  - `UserHasTasksException` → 409 (R2)
  - `DataIntegrityViolationException` → 409 (poistka)
  - fallback `Exception` → 500, klientovi generická hláška, stacktrace **len do logu**

---

## Fáza 3 — Bezpečnosť a autentifikácia (5 commitov)

### 9. `feat(security): add spring security configuration with bcrypt password encoding`
- `SecurityConfig` — stateless, CSRF off, `authorizeHttpRequests`, `@EnableMethodSecurity`
- `BCryptPasswordEncoder` bean
- `CustomUserDetailsService` (lookup podľa emailu)

### 10. `feat(auth): add jwt token service and authentication filter`
- `JwtService` — generovanie + validácia (knižnica `jjwt`), subject = email, claim = role
- `JwtAuthenticationFilter extends OncePerRequestFilter`
- `JwtProperties` cez `@ConfigurationProperties` (secret, expirácia), `@Validated` + `@NotBlank`
  na secrete — **sem sa presunul fail-fast z commitu 3b.** Prázdny `JWT_SECRET` zhodí štart
  s jasnou hláškou v oboch režimoch (v Dockeri aj natívne), nie až pri prvom logine.
- **Telo commitu:** prečo JWT a nie Basic — stateless, bez session, vhodné pre mobilných klientov

### 11. `feat(security): return unified error response for authentication and access denied`
> **Chýbalo v pôvodnom pláne.** Výnimky z filter chainu sa hádžu **mimo `DispatcherServlet`**, takže ich `@RestControllerAdvice` nikdy nechytí. Bez tohto commitu vracia API dva rôzne tvary chýb.
- `RestAuthenticationEntryPoint implements AuthenticationEntryPoint` → 401 ako `ErrorResponse`
- `RestAccessDeniedHandler implements AccessDeniedHandler` → 403 ako `ErrorResponse`
- Zaregistrovať cez `.exceptionHandling(...)` v `SecurityConfig`
- Serializovať tým istým `ObjectMapper`om ako zvyšok API
- **Test:** request bez tokenu a s expirovaným tokenom vracia rovnaký JSON tvar ako 404 z controllera

### 12. `feat(auth): add login endpoint returning jwt token`
- `POST /api/auth/login` → `LoginRequest(email, password)` → `LoginResponse(token, expiresIn, role)`
- Cez `AuthenticationManager`, nikdy nie manuálne porovnanie hesla
- Nesprávne creds → 401, **rovnaká hláška pre neexistujúci email aj zlé heslo** (neprezrádzať, ktoré emaily existujú)

### 13. `feat(auth): add public user registration endpoint`
- `POST /api/auth/register` — bez autentifikácie (požiadavka zadania)
- Vždy priradí rolu `USER` — **registráciou sa nedá stať adminom** (zvýrazni v tele commitu)
- Duplicitný email → 409
- **Email normalizuj na lowercase** predtým, než ide do `existsByEmail` a do DB (rovnako pri logine
  v commite 12 a pri update v commite 15). `uk_users_email` je nad obyčajným `varchar`, teda
  case-sensitive: bez normalizácie by `Ada@firma.sk` a `ada@firma.sk` boli dva účty a prihlásenie
  inou veľkosťou písmen by vrátilo 401 pri správnom hesle. Normalizácia v service je zámerne
  zvolená namiesto `citext`/funkčného indexu — jedno pravidlo na jednom mieste, schéma zostáva
  prenositeľná a `findByEmail` funguje bez špeciálneho dopytu.

---

## Fáza 4 — Správa používateľov (3 commity)

### 14. `feat(user): add user dtos and mapper`
- `UserResponse` (**bez hesla** — zdôrazni v tele commitu), `CreateUserRequest`, `UpdateUserRequest`
- DTO ako Java `record`y; Bean Validation: `@NotBlank`, `@Email`, `@Size(min = 8)`
- `UserMapper` ako `@Component`

### 15. `feat(user): add user service with role based authorization`
- CRUD + pravidlá: `USER` vidí/mení len seba; `ADMIN` všetko
- Zmena roly **len pre ADMIN** — `USER` si nesmie eskalovať práva cez vlastný update
- Heslo pri update sa re-hashuje; prázdne = ponechá pôvodné
- **R3:** kolízia emailu pri update → 409
- **R2:** mazanie usera s taskami → `UserHasTasksException` → 409

### 16. `feat(user): add user rest controller`
- `GET /api/users` (ADMIN), `GET|PUT|DELETE /api/users/{id}`
- `@PreAuthorize("hasRole('ADMIN')")` tam, kde stačí rola; ownership kontrola v service vrstve

---

## Fáza 5 — Správa úloh (5 commitov)

### 17. `feat(task): add task dtos and mapper`
- `TaskResponse` (owner ako vnorený `UserSummary`, nie celý `User`), `CreateTaskRequest`, `UpdateTaskRequest`, `ChangeStatusRequest`, `ReassignTaskRequest`

### 18. `feat(task): add task service with ownership based authorization`
- Create: `USER` → owner = prihlásený; `ADMIN` → môže zadať `ownerId`
- **R4:** ak `USER` pošle cudzí `ownerId` → 403 (nie tiché prepísanie)
- Read/Update/Delete: `USER` len vlastné (inak 403), `ADMIN` všetko
- Centrálna metóda `assertCanAccess(task, currentUser)` — jedno miesto pre pravidlá

### 19. `feat(task): add task rest controller with crud endpoints`
- `POST /api/tasks`, `GET /api/tasks/{id}`, `PUT /api/tasks/{id}`, `DELETE /api/tasks/{id}`
- Správne statusy: 201 + `Location` header pri create, 204 pri delete

### 20. `feat(task): add pagination, status filtering and title search to task listing`
- `GET /api/tasks?page=&size=&sort=&status=&title=`
- Spring Data `Specification` + `Pageable`; hľadanie podľa titulku case-insensitive `LIKE`
- `USER` dostane implicitne len svoje tasky — filter sa aplikuje **v service**, nie cez query param
- **R5:** `size` capnuté na 100, `sort` len z whitelistu
- Vlastný `PagedResponse<T>` wrapper namiesto surového `Page` (stabilné API)

### 21. `feat(task): add status change and owner reassignment endpoints`
- `PATCH /api/tasks/{id}/status` — vlastník aj admin
- `PATCH /api/tasks/{id}/owner` — **len ADMIN**; neexistujúci `ownerId` → 404
- **Telo commitu:** prečo `PATCH` a samostatné endpointy namiesto plného `PUT`

---

## Fáza 6 — Testy (3 commity)

### 22. `test(task): add unit tests for task service authorization rules`
- Mockito; scenáre: USER vidí svoj task, USER dostane 403 na cudzí, ADMIN vidí všetko, USER nemôže preradiť vlastníka, USER s cudzím `ownerId` pri create dostane 403

### 23. `test(user): add unit tests for user service`
- Ownership pravidlá, duplicitný email pri registrácii **aj update**, hashovanie hesla pri update, eskalácia roly zamietnutá, mazanie usera s taskami → 409

### 24. `test(api): add integration tests for auth and task endpoints`
- `@SpringBootTest` + `MockMvc` + **Testcontainers** (`@ServiceConnection`) — overí aj Liquibase migrácie
- Flow: register → login → vytvor task → cudzí user dostane 403 → admin vidí všetko
- **Zvlášť otestuj tvar chybovej odpovede z filter chainu** (bez tokenu, expirovaný token) — to je regresný test na commit 11
- Testy nesmú závisieť na bežiacom `docker-compose`

---

## Fáza 7 — Dokumentácia a doladenie (5–6 commitov)

### 25. `feat(api): add openapi documentation with swagger ui`
- `springdoc-openapi-starter-webmvc-ui`
- `bearerAuth` security scheme → dá sa testovať priamo zo Swagger UI
- `@Tag` / `@Operation` / `@ApiResponse` na controlleroch
- `/swagger-ui.html` a `/v3/api-docs` povolené v `SecurityConfig`

### 26. `feat(api): add request logging filter` *(bonus zo zadania)*
- Logovanie metóda/URI/status/trvanie, korelačné ID cez MDC
- **Nikdy nelogovať heslá ani tokeny**

### 27. `docs: add readme with setup, authentication and api overview`
Musí obsahovať (deliverables zo zadania):
- **Požiadavky rozlíšené:** Docker je povinný vždy; **JDK 25 len pre vývoj a `./mvnw verify`**,
  nie pre spustenie
- **„Rýchly štart — stačí Docker"** ako prvá sekcia: `docker compose --profile app up --build`
- **„Vývojový režim (hybrid)"** ako druhá: `docker compose up -d` → `./mvnw spring-boot:run`,
  aj s vysvetlením, prečo `docker compose up -d` naštartuje len databázu (profil `app`) a prečo je
  hybrid pri vývoji rýchlejší (žiadny rebuild image, natívny debug)
- Popis autentifikácie (JWT — ako získať token, ako ho poslať, platnosť)
- Info o DB a Liquibase migráciách
- **Testovacie credentials** pre ADMIN aj USER
- Prehľad endpointov + odkaz na Swagger UI
- Sekcia „Rozhodnutia pri implementácii" — vrátane R1–R7

### 28. `docs: finalize ai usage documentation`
Samotný `docs/AI_USAGE.md` vznikol už v commite 2 a záznamy doň pribúdali priebežne cez `/log-ai-usage`. Tento commit ho **uzatvára**, nepíše od nuly.
- Prečítať celý súbor a doplniť, čo v priebežných záznamoch chýba
- Doplniť záverečné zhrnutie: čo AI zrýchlilo, kde bol jej výstup zlý a musel sa prepísať
- Overiť, že `.claude/`, `CLAUDE.md` a `COMMIT_PLAN.md` sú naozaj vo verzii
- Spustiť agenta `assignment-auditor` a nálezy doriešiť **pred** odovzdaním

### 29. `docs: add postman collection` *(voliteľné)*
- `docs/postman/Task-Management-API.postman_collection.json` + environment
- Login request ukladá token do premennej cez test skript

### 30. `ci: add github actions workflow for build and tests` *(voliteľné, ale robí dojem)*
- `./mvnw verify` na push/PR, **JDK 25** v `setup-java`

---

## Zhrnutie

**30 commitov v 8 fázach.** Odhad: 1–2 dni sústredenej práce.

Ak by tlačil čas, minimálne jadro je fáza 0–5 (commity 1–21 vrátane 3b) + README (27) + AI metodika (28). Testy, Swagger a Postman sú bonus — ale keďže ich zadanie menuje, sú to lacné body.

### Kontrola pred odovzdaním
- [ ] `git clone` do čistého adresára → `docker compose --profile app up --build` → API odpovedá, **bez lokálneho JDK**
- [ ] hybridná cesta funguje tiež: `docker compose up -d` (naštartuje len `db`) → `./mvnw spring-boot:run`
- [ ] `docker compose config` prejde bez chyby
- [ ] `./mvnw verify` je zelené aj keď **nič z compose nebeží** (Testcontainers nezávisí od `docker compose`)
- [ ] Testovacie credentials v README naozaj fungujú
- [ ] Žiadny secret v gite (`git log -p | grep -i -E "password|secret"`)
- [ ] Každý commit má zmysluplný popis, žiadne „wip"
- [ ] `docs/AI_USAGE.md` existuje a je konkrétny
