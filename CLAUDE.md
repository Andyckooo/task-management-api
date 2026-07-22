## Projekt

REST API pre systém správy úloh.
Zadanie: https://github.com/GoodRequest/Backend-Java-Assignment

Hodnotí sa **zrozumiteľnosť kódu, spustiteľnosť a jasnosť implementačných rozhodnutí** — nie množstvo funkcií. Neimplementuj nič, čo zadanie nežiada.

Postup práce po commitoch je v [docs/COMMIT_PLAN.md](docs/COMMIT_PLAN.md). Drž sa ho a po dokončení commitu odškrtni krok.

## Pracovný postup

Kód píše Claude, používateľ si po každom kroku necháva vysvetliť, čo vzniklo a prečo — preto **vysvetľovací prechod nie je voliteľný**.

Cyklus na jeden commit má dve polovice a **medzi nimi stojí používateľ**. Nič sa nedostane do gitu bez toho, aby si zmeny najprv prezrel.

`/develop-step <N>` — implementácia, **necommituje a nestagne**:

1. implementuje krok N z plánu
2. overí build (`./mvnw verify`)
3. spustí review (`spring-reviewer`)
4. zhrnie, čo vzniklo a prečo — a zastaví sa

Potom si používateľ zmeny prezrie, prípadne ich upraví alebo si vyžiada opravu.

`/develop-phase <N>` — to isté, ale pre **celú fázu naraz**: implementuje všetky kroky fázy N v poradí
podľa plánu, `./mvnw verify` a review spustí raz na záver a zhrnie výsledok po krokoch. Vzniká z toho
**jeden** commit a **jeden** záznam v `AI_USAGE.md` za celú fázu. Použi vtedy, keď sú kroky fázy tak
previazané, že samostatné commity by boli umelé; cenou je hrubšia história, takže `/develop-step`
zostáva default.

`/commit-message` — spúšťa **používateľ manuálne**, až keď je so zmenami spokojný:

1. prečíta aktuálny diff
2. spustí `/log-ai-usage` — zapíše do `docs/AI_USAGE.md`, ako zmena vznikla, a nastagne ho
3. vypíše návrh Conventional Commit hlášky

Commituje **používateľ sám**. Skill hlášku len navrhuje.

Toto rozdelenie je zámerné: keby `/develop-step` commitoval, používateľ by kontroloval už hotovú históriu a záznam v `AI_USAGE.md` by opisoval kód, ktorý sa ešte môže zmeniť.

Poistka: `.claude/settings.json` má PreToolUse hook, ktorý `git commit` zablokuje, pokiaľ `docs/AI_USAGE.md` nie je súčasťou toho istého commitu (hook sa pýta priamo git indexu). Ak sa `/commit-message` preskočí, commit zlyhá s vysvetlením.

Po commite: `/explain <trieda>` — vysvetlí kľúčovú triedu vrátane slabých miest a otázok na pohovor. Toto zostáva samostatný krok, lebo cieľom je, aby si používateľ vedel obhájiť kód *po* tom, čo je hotový, nie aby blokovalo commit.

Pred odovzdaním raz spusti agenta `assignment-auditor`.

Agenti `spring-reviewer` a `assignment-auditor` **nemajú právo zapisovať** — len hlásia nálezy. Opravy vždy prechádzajú cez hlavnú konverzáciu, aby ich používateľ videl.

## Stack

- **Java 25 (LTS)** — `maven.compiler.release=25`. Verzia je rozhodnutá a **počas projektu sa nemení.**
- Spring Boot 4.1 (podporuje Javu 25), Maven Wrapper
- PostgreSQL 16 **aj aplikácia** cez `docker-compose`; multi-stage `Dockerfile` (`eclipse-temurin:25`)
- Migrácie **Liquibase** (YAML)
- Spring Security + **JWT** (stateless), heslá BCrypt
- springdoc-openapi (Swagger UI)
- JUnit 5 + Mockito (unit), MockMvc + Testcontainers (integračné)

Ak niečo nevie bežať na Jave 25, rieš to výberom inej knižnice — **nie zmenou verzie Javy.**

## Príkazy

```bash
# celý stack v Dockeri — stačí Docker, žiadny lokálny JDK (takto to spustí recenzent)
docker compose --profile app up --build

# vývojový režim (hybrid) — rýchly reload, natívny debug
docker compose up -d          # naštartuje LEN PostgreSQL (app je za profilom `app`)
./mvnw spring-boot:run        # spusti API na :8080

./mvnw verify                 # build + všetky testy — MUSÍ prejsť pred každým commitom
./mvnw test -Dtest=TaskServiceTest   # jeden test
```

Swagger UI: http://localhost:8080/swagger-ui.html

## Prostredie

- **Build musí bežať na JDK 25** — platí pre vývoj a testy. Na *spustenie* cez Docker lokálny JDK netreba.
- **Lombok minimálne 1.18.46**
- DTO píš ako Java `record`y (nie Lombok `@Data`) — sú immutable a čitateľnejšie. Lombok používaj na entity (`@Getter`, `@Setter`, `@NoArgsConstructor`).
- Maven nie je nainštalovaný globálne — vždy `./mvnw`, nikdy `mvn`.

## Docker

Projekt beží dvoma cestami a **obe musia zostať funkčné**: celý stack v Dockeri (pre recenzenta a CI)
a hybrid Postgres-v-Dockeri + app-na-hostiteľovi (pre denný vývoj). Pravidlá:

- Služba `app` je v `docker-compose.yml` za profilom `app`. Preto `docker compose up -d` naštartuje
  **len databázu** — a `spring-boot-docker-compose` pri `./mvnw spring-boot:run` nezdvihne druhú
  inštanciu aplikácie na porte 8080.
- `spring-boot-docker-compose` je **dev-only**: `optional` + vylúčený z fat jaru cez `<excludes>`
  v `spring-boot-maven-plugin`. Neodstraňuj to — v kontajneri by sa app pokúšala hovoriť s Docker daemonom.
- Image sa builduje s `-DskipTests`. Integračné testy bežia na Testcontainers a v build kontexte
  nemajú docker daemon; testy sú vecou `./mvnw verify` na hostiteľovi a v CI.
- DB host, credentials aj JWT secret **výhradne cez env premenné** — nikdy natvrdo v `application.yml`,
  `Dockerfile` ani `docker-compose.yml` (viď bezpečnostné pravidlo 7).
- Runtime image beží pod **non-root** používateľom.
- Pri zmene portu alebo mena služby aktualizuj README aj `.env.example`.

## Dokumentácia knižníc

**Ak si nie si istý, ako sa niektorá z knižníc používa, pozri sa do dokumentácie na adresách nižšie —
nehádaj názvy API, properties ani anotácií.** Spring Boot 4.1 sa v mnohom líši od 3.x, takže odhad
podľa staršej verzie je tu bežný zdroj chýb. Domény sú povolené v `.claude/settings.json`, takže
`WebFetch` na ne nepotrebuje potvrdenie — overenie stojí jeden request, zlý commit stojí viac.

Referencia Spring Boot 4.1:

- Spring Boot Maven Plugin — https://docs.spring.io/spring-boot/4.1.0/maven-plugin
- Vytvorenie OCI image — https://docs.spring.io/spring-boot/4.1.0/maven-plugin/build-image.html
- Spring Web (servlet) — https://docs.spring.io/spring-boot/4.1.0/reference/web/servlet.html
- Spring Data JPA — https://docs.spring.io/spring-boot/4.1.0/reference/data/sql.html#data.sql.jpa-and-spring-data
- Spring Security — https://docs.spring.io/spring-boot/4.1.0/reference/web/spring-security.html
- Validation — https://docs.spring.io/spring-boot/4.1.0/reference/io/validation.html
- Liquibase migrácie — https://docs.spring.io/spring-boot/4.1.0/how-to/data-initialization.html#howto.data-initialization.migration-tool.liquibase
- Apache Maven — https://maven.apache.org/guides/index.html

Sprievodcovia (`spring.io/guides`):

- Building a RESTful Web Service — https://spring.io/guides/gs/rest-service/
- Building REST services with Spring — https://spring.io/guides/tutorials/rest/
- Serving Web Content with Spring MVC — https://spring.io/guides/gs/serving-web-content/
- Accessing Data with JPA — https://spring.io/guides/gs/accessing-data-jpa/
- Securing a Web Application — https://spring.io/guides/gs/securing-web/
- Validating Form Input — https://spring.io/guides/gs/validating-form-input/

⚠️ Nasledujúce dva sú v zozname len pre úplnosť — **tento projekt ich nepoužíva.** Autentifikácia je
JWT (viď Stack). Nenechaj sa nimi zviesť k OAuth2 ani LDAP:

- Spring Boot and OAuth2 — https://spring.io/guides/tutorials/spring-boot-oauth2/
- Authenticating a User with LDAP — https://spring.io/guides/gs/authenticating-ldap/

## Package štruktúra

`sk.taskmanagement.andrejtoth` a pod ním balíky **po doménach, nie po vrstvách**:

```
config/          SecurityConfig, OpenApiConfig, JpaConfig
security/        JwtService, JwtAuthenticationFilter, CustomUserDetailsService,
                 RestAuthenticationEntryPoint, RestAccessDeniedHandler
common/error/    ErrorResponse, GlobalExceptionHandler, vlastné výnimky
user/            User, UserRepository, UserService, UserController, dto/
task/            Task, TaskRepository, TaskService, TaskController, dto/
```
- Shell je PowerShell (Windows). Bash tool je tiež k dispozícii pre POSIX skripty.

## Architektúra

Vrstvenie `controller → service → repository`. Pravidlá:

- **Controller** — len HTTP: mapovanie, validácia requestu (`@Valid`), status kódy. Žiadna biznis logika.
- **Service** — biznis logika **a všetky autorizačné pravidlá**. Transakčné hranice (`@Transactional`) sú tu.
- **Repository** — Spring Data JPA. Filtrovanie taskov cez `Specification`.
- **Entity nikdy neopúšťajú service vrstvu.** Controller vracia výhradne DTO.

## Bezpečnostné pravidlá (neporušovať)

Toto sú vedomé rozhodnutia, nie náhody — ak niečo z toho meníš, najprv sa spýtaj:

1. **Registrácia vždy priraďuje rolu `USER`.** Rolu vie zmeniť len ADMIN cez user endpoint. Registráciou sa nikto nesmie stať adminom.
2. **Heslo sa nikdy nevracia v response.** `UserResponse` ho neobsahuje.
3. **`USER` vidí len vlastné tasky.** Obmedzenie sa aplikuje v service vrstve, nie ako query parameter — klient si nesmie vypýtať cudzie dáta.
4. **Preradenie tasku na iného vlastníka je len pre `ADMIN`.**
5. Autorizáciu podľa vlastníctva rieš cez centrálnu metódu v service (`assertCanAccess(...)`), nie kopírovaním `if`-ov po controlleroch. `@PreAuthorize` používaj len tam, kde stačí kontrola roly.
6. **Nikdy nelogovať heslá ani JWT tokeny.** Fallback exception handler nesmie posielať stacktrace klientovi.
7. Secrety (JWT secret, DB heslo) len cez env premenné. Do gitu ide `.env.example`, nie `.env`.
8. **Neúspešný login vracia rovnakú hlášku** pre neexistujúci email aj zlé heslo — inak API prezrádza, ktoré emaily sú registrované.
9. `size` v pagination capni na 100 a `sort` obmedz na whitelist polí — inak si klient vypýta `sort=password` alebo `size=1000000`.

## Chybové odpovede

Všetky chyby vracajú jednotný `ErrorResponse`:
`timestamp, status, error, message, path, validationErrors[]`.

Nikdy nevracaj holý `ResponseEntity` s vlastným ad-hoc chybovým tvarom.

⚠️ **Pozor — dva samostatné mechanizmy.** `@RestControllerAdvice` chytá len výnimky z controllerov. Výnimky zo Spring Security filter chainu (chýbajúci/expirovaný token → 401, zamietnutý prístup na úrovni filtra → 403) sa hádžu **mimo `DispatcherServlet`** a advice ich **nikdy neuvidí**. Preto musia existovať aj:

- `RestAuthenticationEntryPoint` → 401
- `RestAccessDeniedHandler` → 403

Oba serializujú **ten istý `ErrorResponse`** tým istým `ObjectMapper`om. Ak meníš tvar chybovej odpovede, zmeň ho na oboch miestach.

## Doménové rozhodnutia

- **Zmazanie usera, ktorý vlastní tasky → 409**, nie kaskádové mazanie. FK v Liquibase je zámerne bez `ON DELETE CASCADE`; dáta sa nemajú ticho strácať.
- **Duplicitný email sa kontroluje pri registrácii aj pri update** (`existsByEmailAndIdNot`), inak spadne unique constraint na neošetrenú 500.
- **Ak `USER` pošle cudzí `ownerId` pri vytváraní tasku → 403**, nie tiché prepísanie na vlastné ID.

## Konvencie commitov

**Conventional Commits**, každý commit musí byť zelený (`./mvnw verify` prejde) — recenzent môže checkoutnúť ktorýkoľvek commit.

```
<typ>(<scope>): <popis v imperatíve, malým písmenom, bez bodky>

<telo: PREČO, nie ČO — zdôvodnenie rozhodnutia>
```

- Typy: `feat`, `fix`, `test`, `docs`, `build`, `chore`, `refactor`, `ci`
- Scopes: `db`, `domain`, `security`, `auth`, `user`, `task`, `error`, `api`, `docs`
- Jeden commit = jedna logická zmena. Žiadne „wip" ani „fixes".
- **Telo commitu využívaj na zdôvodnenia** — zadanie hodnotí, či je jasné, aké rozhodnutia boli urobené. História commitov je na to najlepšie miesto.
- Commituj len keď o to používateľ požiada.

## Testy

- Unit testy pokrývajú hlavne **autorizačnú logiku** v service vrstve — to je jadro zadania.
- Integračné testy bežia na **Testcontainers** (PostgreSQL), nie na H2 — overia tak aj Liquibase migrácie.
- Integračné testy nesmú závisieť na bežiacom `docker compose`.

## Dokumentácia — nezabudnúť

Zadanie vyžaduje, aby bola **metodika používania AI zdokumentovaná v repozitári**. Priebežne udržiavaj `docs/AI_USAGE.md` a nechaj `.claude/` aj `docs/COMMIT_PLAN.md` verzované v repe.
