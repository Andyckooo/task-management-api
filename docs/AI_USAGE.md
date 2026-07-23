# Metodika použitia AI

Zadanie umožňuje použitie AI nástrojov pod podmienkou, že je metodika viditeľná v repozitári a že autor vie vysvetliť celý zdrojový kód vrátane generovaných častí. Tento dokument je tým záznamom.

## Použitý nástroj

**Claude Code** (model Opus 4.8), konfigurovaný priamo v tomto repozitári.

## Ako je práca nastavená

Konfigurácia je verzovaná v repozitári a je súčasťou odovzdania:

| Súbor | Účel |
|---|---|
| `CLAUDE.md` | Záväzné pravidlá projektu — stack, vrstvenie, bezpečnostné pravidlá, doménové rozhodnutia. Načítava sa do kontextu automaticky. |
| `docs/COMMIT_PLAN.md` | Rozpis práce na 30 commitov vrátane rozhodnutí R1–R6, ktoré bolo treba spraviť vopred. |
| `.claude/skills/develop-step/` | Implementácia jedného kroku plánu: kontrola verzie Javy → implementácia → build → review → zhrnutie. Zámerne **necommituje** — končí pred gitom, aby autor zmeny videl skôr, než sa stanú históriou. |
| `.claude/skills/explain/` | Vysvetlenie triedy vrátane slabých miest a kontrolných otázok. Poistka, aby autor rozumel generovanému kódu. |
| `.claude/skills/commit-message/` | Spúšťa autor manuálne, keď je so zmenami spokojný: zápis do tohto súboru + návrh commit hlášky. Commituje autor sám. |
| `.claude/skills/log-ai-usage/` | Zápis do tohto súboru pred commitom, aby záznam išiel do rovnakého commitu ako kód, ktorý opisuje. |
| `.claude/agents/spring-reviewer.md` | Review diffu proti pravidlám z `CLAUDE.md` pred každým commitom. Bez práva zapisovať. |
| `.claude/agents/assignment-auditor.md` | Kontrola repozitára proti pôvodnému zadaniu pred odovzdaním. Bez práva zapisovať. |

## Zvolený režim práce

Kód píše Claude, autor si po každom kroku necháva vysvetliť, čo vzniklo a prečo, cez `/explain`.

Zámerne **nebol** nasadený agent, ktorý by generoval celé funkčné celky autonómne — to by bolo v rozpore s požiadavkou vedieť vysvetliť každý riadok. Automatizované je preto vynucovanie konzistentnosti a kontrola, nie tvorba návrhu.

Rovnako zámerne nie je v allowliste `git commit`. Potvrdenie pred každým commitom je kontrolný bod, kde autor vidí, čo ide do histórie.

## Priebeh po krokoch

Záznamy pribúdajú priebežne po dokončení každého kroku z `docs/COMMIT_PLAN.md`.

<!-- Nové záznamy sa pripájajú sem, na koniec súboru. -->

### Krok 1 — chore: initialize spring boot project with maven wrapper

**Čo generoval Claude:** `pom.xml` (parent `spring-boot-starter-parent:4.1.0`, `<java.version>25</java.version>`, moduly `data-jpa`, `liquibase`, `security`, `validation`, `webmvc` a k nim zodpovedajúce samostatné `-test` starter závislosti, ktoré Spring Boot 4.1 zaviedol namiesto jedného `spring-boot-starter-test`), `mvnw`/`mvnw.cmd`, `.gitignore`, `.gitattributes`, počiatočnú triedu `AndrejtothApplication` a `application.properties` v balíku `sk.taskmanagement.andrejtoth` podľa R1.

**Čo som zmenil ja:** Samostatným commitom `1e6d9bb` (o cca 2 hodiny neskôr) som triedu premenoval z `AndrejtothApplication` na `TaskManagementApiApplication` — meno má odrážať projekt, nie Initializrom odvodený `artifactId` — a zmazal vygenerovaný `AndrejtothApplicationTests` s prázdnym `contextLoads()`, ktorý nemal žiadnu výpovednú hodnotu; reálne testy pribudnú až vo fáze 6 plánu.

**Čo bolo overené:** `./mvnw verify` prechádza (BUILD SUCCESS, JDK 25.0.3). Keďže názvy `-test` starterov (`spring-boot-starter-data-jpa-test` a pod.) vyzerajú v Maven Central neobvykle oproti zabehnutému `spring-boot-starter-test` z 3.x, overil som cez `mvn help:evaluate`, že sa naozaj rozpoznávajú a resolvujú (build by inak zlyhal na chýbajúcej závislosti). Rovnako som overil `mvn help:evaluate -Dexpression=maven.compiler.release`, ktorý vrátil `25` — `<java.version>` v `spring-boot-starter-parent` sa naň mapuje automaticky, takže pravidlo z `CLAUDE.md` („maven.compiler.release=25") je splnené aj bez doslovného zápisu tej istej vlastnosti v `pom.xml`.

**Čo našiel review:** Priebeh `spring-reviewer` k tomuto kroku nemám k dispozícii v tejto konverzácii (commit vznikol v predchádzajúcej relácii). Z diffu medzi oboma commitmi je vidno len premenovanie triedy a zmazanie generovaného testu — žiadnu opravu bezpečnostného alebo architektonického pravidla, keďže krok 1 je čisté scaffolding bez biznis kódu.

### Krok 2 — chore: add claude code skills, agents and project rules

**Čo generoval Claude:** `CLAUDE.md` (193 riadkov — stack, package štruktúra, architektúra, bezpečnostné pravidlá, doménové rozhodnutia, konvencie commitov), `docs/COMMIT_PLAN.md` (287 riadkov — 30 commitov v 8 fázach + rozhodnutia R1–R7), `.claude/agents/spring-reviewer.md`, `.claude/agents/assignment-auditor.md`, `.claude/skills/{commit-step,explain,log-ai-usage,commit-message}/SKILL.md`, `.claude/settings.json` (WebFetch allowlist pre `docs.spring.io`, `spring.io`, `maven.apache.org`). Commit message (vrátane zdôvodnenia, prečo review agenti nemajú právo zapisovať a prečo `git commit` chýba v allowliste) vznikol cez `/commit-message` a používateľ ho commitol bez úpravy.

**Čo bolo overené:** Tento krok sa netýka Java/build súborov, takže `./mvnw verify` ním nie je dotknuté. Overil som konkrétne: `.claude/settings.json` je platný JSON; `.claude/settings.local.json` naozaj nie je v gite (`git ls-files` ho nevracia) a ani neexistuje na disku, takže poznámka z plánu „`settings.local.json` zostáva mimo gitu" sedí, aj keď zatiaľ len preto, že súbor ešte nikto nevytvoril, nie preto, že by ho niekto vedome ignoroval cez `.gitignore` (v `.gitignore` `.claude/` nie je vôbec spomenuté — ak taký súbor v budúcnosti vznikne, nič mu nezabráni ísť do commitu).

**Čo našiel review:** Nemám záznam o behu `spring-reviewer` pre tento diff. Aj keby bežal, jeho kontrolný zoznam (DTO, entity, autorizácia, `assertCanAccess`) sa na tento commit prakticky nevzťahuje — ide o Markdown a JSON konfiguráciu, žiadny Spring kód.

### Krok 3 — build: add postgresql via docker compose and externalized datasource configuration

**Čo generoval Claude:** `docker-compose.yml` (služba `db` — `postgres:16-alpine`, healthcheck `pg_isready`, pomenovaný volume `postgres-data`, publikovaný port cez `${POSTGRES_PORT:-5432}`), `src/main/resources/application.yml` ako náhrada za `application.properties` (datasource z env premenných, `spring.jpa.hibernate.ddl-auto: validate`, `spring.docker.compose.lifecycle-management: start-only`), prázdny `src/main/resources/db/changelog/db.changelog-master.yaml`, `.env.example` a úprava `pom.xml` (závislosť `spring-boot-docker-compose` v scope `runtime` + `optional`, vylúčenie z fat jaru).

**Čo som zmenil ja:** Dve rozhodnutia som spravil proti pôvodnému návrhu. (1) Claude najprv nechal v `docker-compose.yml` vývojový default `${POSTGRES_PASSWORD:-taskpass}` s odôvodnením, že to plán povoľuje; na otázku, či sa nedá spustenie compose vyžadovať s parametrom, sa default zahodil a nahradil `${POSTGRES_PASSWORD:?...}` — chýbajúce heslo teraz zhodí `docker compose up` hneď a s vysvetlením, takže v repozitári nie je žiadne heslo ani ako fallback. (2) Pri kolízii portov som zvolil, že v gite zostane konvenčných 5432 a lokálna odchýlka pôjde do gitignorovaného `.env`, aby sa moja inštalácia nepremietla do repozitára.

**Čo bolo overené:** Nie odhadom, ale spustením — a napoprvé to nefungovalo. Aplikácia dvakrát spadla na `FATAL: password authentication failed for user "taskuser"`, hoci kontajner mal presne tie credentials (overené cez `docker exec ... env`). Ukázali sa dve nezávislé príčiny. Prvou je, že na tomto stroji beží natívna služba `postgresql-x64-18` na `0.0.0.0:5432`, takže Docker stihol obsadiť už len `[::]:5432` a JVM cez `localhost` trafila natívny Postgres; potvrdené cez `Get-NetTCPConnection -LocalPort 5432`. Druhou bolo, že `spring-boot-docker-compose` sa vôbec neaktivoval — v logu nebola ani jedna riadka o compose. Postupne som vylúčil, že chýba na classpath (`dependency:tree` ho ukázal), že sa nenašiel súbor (`javap` na `DockerComposeFile` potvrdil, že `docker-compose.yml` je v zozname hľadaných mien) aj že je vypnutý (`spring-configuration-metadata.json` v jar-e ukazuje default `enabled=true`). Skutočná príčina: `<excludes>` boli zapísané na úrovni pluginu, ako navrhoval plán, lenže dokumentácia `spring-boot-maven-plugin` hovorí *„the `run` goal builds the classpath in such a way that any dependency that is excluded in the plugin's configuration gets excluded from the classpath as well"* — vylúčenie z fat jaru teda zároveň odstrelilo modul z vývojového behu. Po presunutí `<excludes>` do execution `repackage` log ukázal `Using Docker Compose file ...`, Liquibase si založil `databasechangelog` a `Started TaskManagementApiApplication`. Obe polovice sú overené zvlášť: `jar tf` na výslednom jare nenájde ani `spring-boot-docker-compose`, ani `lombok`. Ďalej som overil, že `docker compose --env-file /dev/null config` zlyhá s hláškou o chýbajúcom `POSTGRES_PASSWORD`, a že `./mvnw clean verify` je zelené. Property `lifecycle-management: start-only` aj default `spring.liquibase.change-log` som si potvrdil v dokumentácii Spring Boot 4.1, nie podľa pamäte z 3.x.

**Čo našiel review:** `spring-reviewer` vrátil tri potvrdené nálezy. Prvý — fallback hesla v compose ako porušenie bezpečnostného pravidla 7 — viedol k zmene popísanej vyššie; opravené aj v `application.yml`, kde má heslo teraz prázdny default (`${SPRING_DATASOURCE_PASSWORD:}`), aby v repozitári nebol literál a zároveň build nespadol na nerozbaliteľnom placeholderi. Druhý nález bol vecný: blok `SPRING_DATASOURCE_*` v `.env.example` bol mŕtvy kód, lebo `.env` nečíta ani Spring Boot, ani sa naň compose nikde neodkazuje — vývojára by naviedol prepísať URL a diviť sa, prečo to nemá efekt; riadky som zmazal a nahradil poznámkou, odkiaľ sa spojenie v ktorom režime reálne berie. Tretí nález — chýbajúci README, ktorý mal vzniknúť už v kroku 1 — som vedome nechal na neskôr, aby sa tento commit nerozšíril o obsah kroku 27; ostáva ako dlh.

### Mimo plánu — chore: split /commit-step into /develop-step (implement) and /commit-message (log + commit)

**Čo generoval Claude:** Doterajší `/commit-step` implementoval krok, robil review **a rovno aj commitol** — používateľ tak kontroloval už hotovú históriu. Rozdelil som ho na dva samostatné skilly: `.claude/skills/develop-step/` (implementácia → build → review → zhrnutie, končí **pred** gitom, nič nestagne ani necommitne) a `.claude/skills/commit-message/`, ktorý teraz navyše volá `/log-ai-usage` a stagne `docs/AI_USAGE.md`, predtým len navrhoval hlášku. `.claude/skills/log-ai-usage/SKILL.md` má argument kroku `$1` teraz voliteľný, lebo `/commit-message` ho vie zavolať aj bez čísla a nechať ho odvodiť si rozsah z diffu. `.claude/hooks/require_ai_usage_log.py` má upravenú blokujúcu hlášku, aby smerovala na `/commit-message` namiesto zrušeného `/log-ai-usage <step>` z `commit-step`. `CLAUDE.md` (sekcia „Pracovný postup") a `docs/AI_USAGE.md` (tabuľka „Ako je práca nastavená") opisujú nový dvojfázový cyklus.

**Čo som zmenil ja:** Pri kontrole diffu pred zápisom sa ukázalo, že premenovanie `commit-step` → `develop-step` bolo nedôsledné — priečinok sa premenoval, ale frontmatter `name:` v novom `SKILL.md` aj všetky prozaické odkazy (`CLAUDE.md`, `commit-message/SKILL.md`, riadok v tabuľke `docs/AI_USAGE.md`) stále hovorili `commit-step`, takže `docs/AI_USAGE.md` by odkazoval na priečinok, ktorý na disku neexistuje. Rozhodol som sa pre plné premenovanie na `develop-step` namiesto vrátenia priečinka späť — dal som doplniť frontmatter aj všetky *aktuálne* odkazy. Historické záznamy (Krok 2 vyššie a checklist kroku 2 v `docs/COMMIT_PLAN.md`) som vedome nechal pri pôvodnom mene `commit-step`, lebo popisujú, čo bolo reálne súčasťou už existujúceho commitu `6fdc253` — prepísanie histórie by bolo nepravdivé.

**Čo bolo overené:** Po premenovaní som `grep`-om overil, že `commit-step` v repozitári zostáva len na tých dvoch historických miestach a nikde inde v aktuálnych inštrukciách. `.claude/settings.json` (allowlist, hook konfigurácia) sa tejto zmeny netýka a nie je súčasťou diffu. Táto zmena nemení Java/build kód, takže `./mvnw verify` nie je dotknuté.

**Čo našiel review:** `spring-reviewer` sa na tento diff nespúšťal — nejde o Spring kód, ale o `.claude/` skilly a Markdown dokumentáciu mimo jeho záberu.

### Krok 3b — build: containerize the application with a multi-stage dockerfile

**Čo generoval Claude:** `Dockerfile` (builder na `eclipse-temurin:25-jdk` — `COPY .mvn/ mvnw pom.xml` a `dependency:go-offline` **pred** `COPY src`, aby zmena zdrojáku neinvalidovala vrstvu so stiahnutými závislosťami; runtime na `eclipse-temurin:25-jre` so systémovým používateľom `app`, `EXPOSE 8080`, `ENTRYPOINT ["java","-jar","app.jar"]`), `.dockerignore`, službu `app` v `docker-compose.yml` (za profilom `app`, `depends_on: db: condition: service_healthy`, datasource cez meno služby `db`) a doplnenie `JWT_SECRET` + `APP_PORT` do `.env.example`.

Oproti plánu pribudol jeden riadok: `RUN chmod +x mvnw`. Repozitár sa vyvíja na Windows, takže `mvnw` má v git indexe mód `100644` — bez nastavenia príznaku spustiteľnosti build padne v builder fáze na „permission denied". Alternatívu `git update-index --chmod=+x mvnw`, ktorá by opravila aj klonovanie na Linuxe, som v tomto kroku nespravil, lebo zapisuje priamo do git indexu a `/develop-step` zámerne nič nestagne; zostáva ako otvorené rozhodnutie.

**Čo bolo overené:** Nie odhadom, ale spustením. `docker manifest inspect` potvrdil, že tagy `eclipse-temurin:25-jdk` aj `25-jre` existujú (Java 25 je LTS, takže JRE variant je publikovaný — pri non-LTS verziách by nebol). `docker build` prešiel; runtime kontajner beží ako `uid=999(app) gid=999(app)` a `/app/app.jar` je `-rw-r--r-- root root`, teda pre aplikáciu len na čítanie. `unzip -l` nad fat jarom nenašiel ani `spring-boot-docker-compose`, ani `lombok`, čím je potvrdené, že `<excludes>` z kroku 3 platí aj pre jar builděný v kontajneri. Celý stack som spustil naozaj: `docker compose --profile app up -d` → `db` healthy → `Started TaskManagementApiApplication` → `curl localhost:8080` vrátilo 401 (default Spring Security, keďže `SecurityConfig` príde až v kroku 9). Gating profilom je overený cez `docker compose config --services`: bez profilu vracia len `db`, s `--profile app` obe služby. Po teste som stack zhodil a kontajnery aj ad-hoc image zmazal, volume `postgres-data` zostal nedotknutý. `./mvnw verify` je zelené.

**Čo našiel review:** Tri potvrdené nálezy, z toho jeden vecný a spôsobený chybou v pláne.

Plán pre tento krok predpisoval `JWT_SECRET: ${JWT_SECRET:?JWT_SECRET is required}` s odôvodnením „chýbajúci secret zlyhá hneď". Implementoval som to doslova a rozbilo to hybridný vývojový režim: docker compose interpoluje **celý** súbor pri načítaní modelu a až potom filtruje služby podľa profilov, takže required-marker na službe, ktorá sa bez `--profile app` vôbec nespúšťa, zhodí aj `docker compose up -d`. Sám som si to všimol na `docker compose config --services`, ale review ukázal horší dopad, ktorý som prehliadol: padá aj `./mvnw spring-boot:run`, lebo `spring-boot-docker-compose` si model číta cez `docker compose --file … config --format=json`, a ten skončí s exit kódom 1. Jeden bezpečnostne mienený riadok by teda zablokoval obe cesty, ktoré má R7 chrániť — a zablokoval by aj `docker compose down`, takže stack by sa nedal ani korektne zhodiť. Marker je nahradený `${JWT_SECRET:-}` a fail-fast sa presunul do aplikácie: v kroku 10 dostane `JwtProperties` `@Validated` + `@NotBlank`. To je vecne lepšie umiestnenie, lebo kontrola v compose by pokryla len beh v Dockeri, kým validácia v Springu platí aj pri natívnom spustení. Obe miesta v `docs/COMMIT_PLAN.md` (krok 3b aj krok 10) sú prepísané, aby plán a kód netvrdili opak.

Druhý nález bol dôsledok prvého: komentár v `.env.example` tvrdil, že premenné služby `app` hybridný režim neovplyvnia — čo pred opravou nebola pravda a vývojára by to naviedlo ignorovať premennú, ktorá mu zhodí build. Komentár je prepísaný na to, čo platí teraz (`.env` číta docker compose, nie Spring Boot; pri natívnom behu si `JWT_SECRET` treba vyexportovať do prostredia).

Tretí nález — stále chýbajúci `README.md` — som opäť vedome nechal otvorený. Tento krok pridáva službu `app` a premennú `APP_PORT`, takže dlh voči pravidlu z `CLAUDE.md` („pri zmene portu alebo mena služby aktualizuj README") rastie, ale plný README je vecou kroku 27 a doťahovať ho tu by znamenalo rozšíriť commit o cudzí rozsah.

### Krok 4 — feat(db): add liquibase changelogs for users and tasks tables

**Čo generoval Claude:** Changelogy pre tabuľky `users` a `tasks` (FK, indexy) a `include` v master changelogu. FK má explicitný `onDelete: RESTRICT` (R2) a audit stĺpce sú `timestamp with time zone` kvôli `Instant`.

**Čo bolo overené:** `./mvnw verify` samo o sebe Liquibase YAML nečíta, tak som migrácie pustil proti reálnemu Postgresu 16 v odhoditeľnom kontajneri. Všetky 4 changesety prešli, schéma sedí a `DELETE` vlastníka s taskom reálne padol na FK — R2 je teda overené behom, nie len prečítaním DDL.

**Čo našiel review:** Dva nálezy, oba mimo rozsahu tohto kroku, zapísané do `COMMIT_PLAN.md` pri krokoch, kde sa prejavia. (1) `id` vzniká ako identity, takže explicitné `id` v seed dátach (krok 7) neposunie sekvenciu a prvá registrácia by spadla na duplicitnom kľúči. (2) `uk_users_email` je case-sensitive — email sa musí normalizovať na lowercase v service vrstve (krok 13), inak by rovnaký email v inej veľkosti písmen vytvoril druhý účet.

### Krok 5 a 6 — feat(domain): add user and task jpa entities with repositories

**Čo generoval Claude:** `User`, `Task`, enumy `Role`/`TaskStatus`, `JpaConfig` (`@EnableJpaAuditing` s vlastným `DateTimeProvider` na `Instant`), `UserRepository` a `TaskRepository`. Každý krok bežal v samostatnom subagentovi cez `/develop-step 5` a `/develop-step 6`.

**Čo som zmenil ja:** Pôvodný plán mal kroky 5 a 6 ako dva commity; rozhodol som sa ich spojiť do jedného, lebo entity bez repozitárov nedávajú zmysel ako samostatný prehľadný celok. `application.yml` (vypnutie `open-in-view`) pribudlo do toho istého commitu, keďže priamo súvisí s `LAZY` väzbou na `Task.owner` zavedenou tu.

**Čo bolo overené:** Subagenti spustili zabalený jar proti čerstvej Postgres 16 s `ddl-auto: validate` — Hibernate mapovanie sedí na Liquibase schému. Negatívnou kontrolou (premenovaný stĺpec) potvrdili, že validácia naozaj beží, nie je vákuová. `./mvnw verify` zelené.

**Čo našiel review:** `spring-reviewer` (spustený z hlavnej konverzácie, lebo subagenti nemajú právo spúšťať ďalších agentov) našiel jeden potvrdený nález: `spring.jpa.open-in-view` zostávalo zapnuté, čím by sa porušenie „entita neopúšťa service vrstvu" prejavilo až ako tichý N+1 namiesto `LazyInitializationException`. Opravené nastavením `open-in-view: false`. Druhý beh review (nad krokmi 6+7) bez nálezov.

### Krok 7 — feat(db): add seed data with admin, user and sample tasks

**Čo generoval Claude:** `003-seed-data.yaml` (1 ADMIN, 2 USER, 6 taskov) a `include` v master changelogu. Bežalo v samostatnom subagentovi cez `/develop-step 7`.

**Čo bolo overené:** BCrypt hashe vznikli jednorazovým testom (`BCryptPasswordEncoder().encode(...)`), ktorý bol po skopírovaní hashov zmazaný (R6) — `git status`/`git ls-files` po ňom nič nevracajú. Migrácia bežala proti čerstvej Postgres 16: všetkých 6 changesetov prešlo, insert bez explicitného `id` po seede dostal `id = 4`/`id = 7` (sekvencia sa neposunula do kolízie), a `BCryptPasswordEncoder.matches()` potvrdil, že uložené hashe naozaj zodpovedajú dokumentovaným heslám (`Admin123!`, `User123!`).

**Čo našiel review:** `spring-reviewer` bez nálezov, ktoré by blokovali commit. Poznámky do budúcna: `README.md` stále neexistuje (credentials doň patria až v kroku 27) a integračné testy v kroku 24 pobežia nad už naseedovanou DB, takže asserty musia rátať s 3 usermi a 6 taskami.

### Krok 8 — feat(error): add global exception handler with unified error response

**Čo generoval Claude:** `common/error/ErrorResponse.java` (record `timestamp, status, error, message, path, validationErrors[]` s vnoreným `ValidationError(field, message)`), tri vlastné výnimky (`ResourceNotFoundException`, `DuplicateEmailException`, `UserHasTasksException`) a `GlobalExceptionHandler` (`@RestControllerAdvice`) pokrývajúci 404/400 (s poľom field errorov)/403/409×3 (duplicitný email, user s taskami, `DataIntegrityViolationException` ako poistka)/fallback 500. Fallback aj poistka posielajú klientovi len generickú hlášku, stacktrace ide výhradne do logu.

**Čo bolo overené:** `./mvnw verify` prešlo. Krok je čisto scaffolding bez controllerov, ktoré by tieto výnimky reálne hádzali (tie prídu až v kroku 12 a neskôr), takže overenie je len kompiláciou, nie behom.

**Čo našiel review:** `spring-reviewer` bez nálezov, ktoré by blokovali commit. Jedna poznámka do budúcna: bežné MVC výnimky (zlá HTTP metóda, nečitateľný JSON) zatiaľ padnú do fallback 500 handlera namiesto sémanticky správnejšieho 405/400 — mimo rozsahu tohto kroku podľa `docs/COMMIT_PLAN.md`.

### Mimo plánu — chore: add /develop-phase skill for whole-phase implementation

**Čo generoval Claude:** `.claude/skills/develop-phase/SKILL.md` — variant `/develop-step`, ktorý spracuje celú fázu z `docs/COMMIT_PLAN.md` naraz (všetky jej kroky, jeden commit, jeden záznam tu). Oproti `develop-step` sa líši v troch veciach: argument je číslo **fázy**, nie kroku (číslovanie sa prekrýva — fáza 3 sú commity 9–13); hranica „nepredbiehaj plán" sa posúva z kroku na fázu, aby sa kroky vnútri fázy mohli odvolávať na seba; `./mvnw verify` a `spring-reviewer` bežia raz na záver, lebo zelený musí byť výsledok fázy, nie medzistav. `CLAUDE.md` (sekcia „Pracovný postup") skill opisuje vrátane toho, že `/develop-step` zostáva default.

**Čo som zmenil ja:** Zmenu som si vyžiadal a pri jej návrhu sa ukázalo, že samotný nový skill nestačí — dva existujúce skilly by fázu odmietli. `/commit-message` v bode 2 hovorí „viac vecí = navrhni rozdelenie", takže pri fáze by split odporúčal vždy; má teraz výnimku, že fázu drží pohromade jej téma. `/log-ai-usage` mal argument definovaný ako číslo kroku a formát nadpisu len `Krok …`; prijíma teraz aj názov fázy a explicitne hovorí písať **jeden** záznam za fázu, nie za každý krok.

**Čo bolo overené:** Len čítaním — skill nebol spustený, takže overené je zatiaľ to, že tri call-sites (`CLAUDE.md`, `/commit-message`, `/log-ai-usage`) hovoria to isté a neodporujú si. Claude Code načítava `.claude/skills/` pri štarte session, takže `/develop-phase` sa v ponuke objaví až po reštarte. Java ani build sa zmena nedotýka, `./mvnw verify` teda nie je relevantné.

**Čo našiel review:** `spring-reviewer` sa nespúšťal — ide o `.claude/` skilly a Markdown, nie o Spring kód. Vlastná poznámka: fáza 7 je pre tento skill zlý kandidát (mieša Swagger, logging filter, README, AI_USAGE a voliteľné CI — to nie je jedna téma a split je tam namieste), dobre sadnú fázy 1, 4 a 5.

### Fáza 3 — Bezpečnosť a autentifikácia (kroky 9–13)

**Čo generoval Claude:** `SecurityConfig` (stateless, CSRF off, `/api/auth/**` permitAll, explicitne zostavený `DaoAuthenticationProvider` + `BCryptPasswordEncoder`), `security/` (`JwtProperties` cez `@ConfigurationProperties` s `@NotBlank` na secrete, `JwtService` na vydávanie/parsovanie tokenu knižnicou `jjwt` — subject email, claim `role` —, `CustomUserDetailsService`, `JwtAuthenticationFilter`, `RestAuthenticationEntryPoint`/`RestAccessDeniedHandler` so zdieľaným `SecurityErrorResponseWriter`), `auth/` (`AuthController` + `AuthService` pre `POST /api/auth/register` a `/login`, DTO ako recordy). K tomu `pom.xml` (`jjwt-api/-impl/-jackson`), `application.yml`/`.env.example` (`app.jwt.secret`/`expiration`), `@ConfigurationPropertiesScan` na hlavnej triede a handler pre `AuthenticationException` v `GlobalExceptionHandler`. Bežalo cez `/develop-phase 3`.

**Čo bolo overené:** `./mvnw verify` zelené. Aplikácia bola reálne naštartovaná proti bežiacej Postgres (docker compose) a otestovaná naživo cez `curl`, nie len prečítaním kódu: registrácia s vloženým `"role":"ADMIN"` v tele requestu skončila ako `USER` (`AuthService.register` rolu z requestu vôbec nečíta); duplicitný email v inej veľkosti písmen → 409; prihlásenie s emailom v inej veľkosti písmen, ako akou sa registroval, prešlo (normalizácia funguje obojsmerne); zlé heslo aj neexistujúci email vrátili identickú `401 {"message":"Invalid email or password"}`; request bez tokenu, s neplatným tokenom a s platným tokenom na neexistujúci endpoint vrátili tri odlišné, ale rovnako tvarované `ErrorResponse` (401/401/500 — posledné je fallback handler z kroku 8, nie chyba tejto fázy); admin aj user zo seed dát sa prihlásili so správnou rolou v claim-e tokenu. Testovacie riadky po overení z DB zmazané.

**Čo našiel review:** Dva nálezy, ani jeden nepovažujem za blokujúci. (1) Chýbajúci regresný test na tvar 401/403 z filter chainu — review ho pripísal ku commitu 11 podľa jeho vlastného odseku v pláne, ale `docs/COMMIT_PLAN.md` pri commite 24 hovorí explicitne „to je regresný test na commit 11": patrí teda do Fázy 6, kde ešte len vzniká Testcontainers infraštruktúra, nie do tejto fázy. (2) `HttpMessageNotReadableException` (nevalidný JSON v tele requestu) padá na fallback handler a vracia 500 namiesto 400 — potvrdené naživo, ale ide o už zapísanú medzeru z kroku 8 (`GlobalExceptionHandler` vtedy zámerne nepokryl každú MVC výnimku); táto fáza ju len prvýkrát sprístupnila na reálnych endpointoch. Zostáva otvorená rovnako ako pri kroku 8.

### Fáza 4 — Správa používateľov (kroky 14–16)

**Čo generoval Claude:** `user/dto/UserResponse.java` (rovnaký tvar ako `auth.dto.RegisterResponse`, ale bez hesla, samostatný typ pre doménu `user`), `user/dto/UpdateUserRequest.java` (`role` pole je v DTO pre self-service aj admin update, reálne ho smie uplatniť len ADMIN — vynucuje to `UserService`), `user/UserMapper.java` (ručné mapovanie, MapStruct v projekte nie je), `user/UserService.java` (centrálna `assertCanAccess(target, currentUser)` pred každou operáciou nad konkrétnym `id`; zmena roly iným než ADMIN je explicitné 403, nie ticho ignorovaná — rovnaký princíp ako pri cudzom `ownerId` pri tasku, R4) a `user/UserController.java` (`GET /api/users` za `@PreAuthorize("hasRole('ADMIN')")`, ostatné tri endpointy len autentifikované, ownership rieši service). Bežalo cez `/develop-phase 4`.

Oproti kroku 14 v pláne som vynechal `CreateUserRequest` — cez `WebFetch` na originál zadania GoodRequestu som overil, že „create" v CRUD nad `User` je už pokryté verejnou registráciou a krok 16 žiadny `POST /api/users` nemá; DTO bez endpointu, ktorý by ho použil, by bol mŕtvy kód.

**Čo bolo overené:** `./mvnw clean verify` zelené (32 zdrojových súborov, zatiaľ bez testov — tie pribudnú vo fáze 6). Na rozdiel od fázy 3 som endpointy nespúšťal naživo cez `curl` — overenie je zatiaľ len kompilačné, reálne správanie autorizačnej logiky preverí až unit testy vo fáze 6.

**Čo našiel review:** `spring-reviewer` vrátil tri nálezy, dva potvrdené a opravené priamo v tejto fáze. (1) `role: "SUPERADMIN"` (neplatná hodnota enumu v tele requestu) by pred `@Valid` spadla ako `HttpMessageNotReadableException` bez handlera → 500; presne toto je medzera zapísaná už vo Fáze 3 vyššie ako otvorený dlh z kroku 8 — táto fáza ju prvýkrát reálne vyvolala cez nové `role` pole, tak som ju teraz zavrel pridaním handlera do `GlobalExceptionHandler` → 400. (2) Heslo zložené len z medzier by prešlo cez `@Size(min=8)` (počíta surovú, nie orezanú dĺžku) a zahashovalo by sa ako reálne nové heslo; `UserService.update` teraz taký vstup posudzuje rovnako ako `null` (ponechá pôvodné heslo). Tretí nález som nechal bez zásahu: autentifikovaný `USER` vie postupným skúšaním `id` v `GET/PUT/DELETE /api/users/{id}` rozlíšiť 404 (neexistuje) od 403 (nie je moje), teda zistiť, ktoré ID v systéme existujú. `CLAUDE.md` takýto únik rieši explicitne len pri logine (pravidlo 8, iný typ dát — prihlasovacie údaje); pre sekvenčné číselné ID ide o bežné REST správanie, nie o porušenie pravidla.

### Fáza 5 — Správa úloh (kroky 17–21)

**Čo generoval Claude:** `task/dto/` (`CreateTaskRequest` bez poľa `status` — nová úloha vždy vzniká ako `NEW`, `UpdateTaskRequest` len pre title/description, `ChangeStatusRequest`, `ReassignTaskRequest` s `@NotNull ownerId`, `TaskResponse` s vnoreným `UserSummary` namiesto celého `User`), `task/TaskMapper.java` (ručné mapovanie, rovnaký štýl ako `UserMapper`), `task/TaskSpecifications.java` (`hasOwner`, `hasStatus`, `titleContains`, `fetchOwner` — explicitný `JOIN FETCH` cez `root.fetch(...)` s podmienkou na `query.getResultType() != Long.class`, aby sa fetch nepridal aj do COUNT dopytu, ktorý si Spring Data pýta pre `totalElements`), `task/TaskService.java` (`create` rieši R4 cez `resolveOwnerForCreate` — `USER` smie poslať len `null`/vlastné `ownerId`, inak 403; `findAll` skladá `Specification` podľa role a voliteľných filtrov, `USER` dostane vlastníka pridaného v service, nie z requestu; `buildPageable`/`parseSort` riešia R5 — `size` capnuté na 100, `sort` len z whitelistu polí, neplatná hodnota oboch potichu spadne na default namiesto 400; centrálna `assertCanAccess` pre find/update/delete/changeStatus; `reassignOwner` bez `currentUser` parametra, lebo ADMIN-only kontrolu už robí `@PreAuthorize` na controlleri), `task/TaskController.java` (CRUD + `PATCH /status` + `PATCH /owner`, 201 s `Location` header pri create, 204 pri delete), `common/PagedResponse.java` (vlastný obal namiesto surového `Page<T>` — R5). `findAll` skladá filtre cez `Specification.allOf(...)` nad `List<Specification<Task>>` namiesto reťazenia `.and(...)` — rovnaký efekt, ale bez potreby riešiť prázdny zoznam ako špeciálny prípad. Bežalo cez `/develop-phase 5`.

**Čo bolo overené:** Priebeh fázy (vrátane prípadného živého testovania cez `curl`/SQL logu) nemám k dispozícii v tejto konverzácii — implementácia aj `/develop-phase 5` prebehli v predchádzajúcej relácii. V tejto konverzácii som znova spustil `./mvnw verify` proti aktuálnemu stavu stromu (vrátane opravy `GlobalExceptionHandler` popísanej nižšie) — zelené, bez zásahu do kódu.

**Čo našiel review:** Záznam o behu `spring-reviewer` pre túto fázu nemám k dispozícii v tejto konverzácii. Pri príprave tohto záznamu som si diff prešiel sám a všimol si medzeru rovnakého typu, akú v kroku 8 nechal review otvorenú pre `HttpMessageNotReadableException` a Fáza 4 ju zavrela: `GET /api/tasks?status=neplatna-hodnota` aj `GET /api/tasks/abc` (nečíselné `{id}`) padajú ako `MethodArgumentTypeMismatchException` mimo `@Valid`, bez handlera v `GlobalExceptionHandler`, teda do fallbacku ako 500. `status` a `{id}` v task endpointoch sú prvé miesta v API, kde klient posiela hodnotu, ktorú Spring konvertuje na enum/číslo mimo tela requestu — medzera sa preto prejavila až teraz. Pridaný `@ExceptionHandler(MethodArgumentTypeMismatchException.class)` → 400 s menom parametra v hláške; overené `./mvnw verify` vyššie.

### Fáza 6 — Testy (kroky 22–24)

**Čo generoval Claude:** Unit testy `TaskServiceTest` (autorizácia podľa vlastníctva, R4 cudzí `ownerId`, R5 capovanie `size` a whitelist `sort`), `UserServiceTest` (ownership, R3 duplicitný email pri update, eskalácia roly, R2 mazanie usera s taskami) a `AuthServiceTest` (bezpečnostné pravidlo 1 pri registrácii, normalizácia emailu, overenie hesla výhradne cez `AuthenticationManager`) — všetky nad mockovanými repozitármi, `*Mapper` sa nemockuje. Integračná infraštruktúra `AbstractIntegrationTest` + `TestcontainersConfiguration` (PostgreSQL 16 ako Spring `@Bean` so `@ServiceConnection`, nie `@Testcontainers`/`@Container`, aby kontajner zdieľal životný cyklus s cachovaným Spring kontextom naprieč testovacími triedami). Nad ňou `AuthApiIntegrationTest`, `UserApiIntegrationTest`, `TaskApiIntegrationTest` (celý HTTP tok cez `MockMvc` vrátane R2–R5 naživo, nie proti mockom) a regresné testy na tvar chybovej odpovede spred `DispatcherServlet`u: `GlobalExceptionHandlerTest` (fallback 500 bez úniku detailu, poistka na `DataIntegrityViolationException`, bezpečnostné pravidlo 8), `SecurityErrorHandlerTest` (`RestAuthenticationEntryPoint`/`RestAccessDeniedHandler` volané priamo — `RestAccessDeniedHandler` je pri dnešnej `SecurityConfig`, ktorá pozná len `permitAll()`/`authenticated()`, z HTTP nedosiahnuteľný) a `SecurityErrorResponseIntegrationTest` (chýbajúci/expirovaný/sfalšovaný token, zhoda tvaru 401 z filter chainu s 404 z controllera — regresia na krok 11). `pom.xml`: `spring-boot-testcontainers` a `testcontainers-postgresql` v `test` scope.

**Čo bolo overené:** V tejto konverzácii som spustil `./mvnw verify` proti aktuálnemu stavu stromu — BUILD SUCCESS, 92 testov, 0 zlyhaní, vrátane integračných testov proti reálnemu PostgreSQL 16 v Testcontainers (lokálny Docker daemon, bez závislosti na bežiacom `docker compose`). Priebeh samotnej implementácie vrátane prípadného ladenia počas `/develop-phase 6` nemám k dispozícii v tejto konverzácii — session bola vyčistená pred spustením `/commit-message`.

**Čo našiel review:** Záznam o behu `spring-reviewer` pre túto fázu nemám k dispozícii v tejto konverzácii.

### Krok 25 — feat(api): add openapi documentation with swagger ui

**Čo generoval Claude:** `config/OpenApiConfig.java` (`@OpenAPIDefinition` s info + `@SecurityScheme` `bearerAuth` — HTTP bearer, formát JWT), `@Tag`/`@Operation`/`@ApiResponse` anotácie na `AuthController`/`UserController`/`TaskController` (dokumentujú aj doménové 403/404/409 cez `ErrorResponse` schému), `@SecurityRequirement(name="bearerAuth")` na úrovni `UserController` a `TaskController`, závislosť `springdoc-openapi-starter-webmvc-ui` v `pom.xml` a povolenie `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**` v `SecurityConfig`. Bežalo cez `/develop-step 25`.

Dve rozhodnutia stoja za zdôvodnenie. (1) Verzia springdocu je **3.0.3**, nie bežnejší rad 2.x: projekt beží na Spring Boot 4.1 / Jackson 3, na ktorý cieli až rad 3.x — 2.x je stavaný pre Boot 3 / Jackson 2. (2) `@SecurityRequirement` je na úrovni jednotlivých chránených controllerov, nie globálne v `@OpenAPIDefinition` — vďaka tomu zostanú verejné `/api/auth/**` endpointy v Swagger UI bez zámku, presne ako sú bez tokenu dostupné aj v `SecurityConfig`; globálna požiadavka by na login/register vešala zavádzajúci zámok.

**Čo bolo overené:** `./mvnw verify` zelené (92 testov, 0 zlyhaní). Vhodnosť springdocu 3.0.3 pre Boot 4 som overil na springdoc.org a z resolvnutého POM v `.m2` (závisí na modulárnych Boot 4 artefaktoch a `swagger-core-jakarta`), nie odhadom podľa 2.x. Anotácie som nepreklikal cez Swagger UI, ale ich súlad so správaním service vrstvy skontroloval review (nižšie).

**Čo našiel review:** `spring-reviewer` bez nálezov. Potvrdil, že povolené swagger cesty neodhaľujú žiadny biznis endpoint (`anyRequest().authenticated()` zostáva posledné), že rozsah ciest nie je príliš široký a že `@ApiResponse` kódy sedia s reálnym správaním service vrstvy. Vedomý kompromis: `/v3/api-docs/**` sprístupní kontrakt API (zoznam endpointov, nie dáta) bez tokenu — nutné, aby sa cez UI dal token vôbec získať; zdokumentované v javadocu `OpenApiConfig`.
