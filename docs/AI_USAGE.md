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

**Čo generoval Claude:** `src/main/resources/db/changelog/changes/001-create-users.yaml` (tabuľka `users` — `id` ako `autoIncrement`, `first_name`, `surname`, `email` s pomenovaným unique constraintom `uk_users_email`, `password`, `role`), `002-create-tasks.yaml` (tabuľka `tasks` + FK + indexy, rozdelené do troch samostatných changesetov) a prepis `db.changelog-master.yaml` z prázdneho `databaseChangeLog: []` na dva `include`y s cestami od classpath rootu. Do `docs/COMMIT_PLAN.md` pribudli dve poznámky ku krokom 7 a 13, ktoré vyplynuli z review (nižšie).

Tri rozhodnutia stoja za zmienku, lebo plán ich nepredpisoval. (1) FK `fk_tasks_owner` má `onDelete: RESTRICT` napísané **explicitne**, hoci Postgres by aj bez toho použil `NO ACTION` a mazanie by rovnako zablokoval — zámer R2 („dáta sa nemajú ticho strácať") má byť čitateľný priamo zo schémy, nie z znalosti defaultov. (2) Audit stĺpce sú `timestamp with time zone`, nie `timestamp`, aby hodnoty nezáviseli od timezone servera; entita ich v kroku 5 musí mapovať na `Instant`. (3) FK a indexy sú vlastné changesety, nie súčasť `createTable` — pri zlyhaní Liquibase presne povie, ktorý krok padol.

**Čo bolo overené:** `./mvnw verify` je zelené, ale samo o sebe nedokazuje nič — testy zatiaľ neexistujú a kompilácia Liquibase YAML nečíta. Changelogy som preto pustil proti reálnemu Postgresu 16 v odhoditeľnom kontajneri na porte 55432 (zámerne nie proti compose volume, aby v ňom nezostala história changesetov, ktorá by neskôr kolidovala pri úprave changesetu). Overené konkrétne: všetky štyri changesety sú v `databasechangelog` ako `EXECUTED`; `\d users` a `\d tasks` vracajú presne zamýšľanú schému; a R2 som netestoval čítaním DDL, ale pokusom — `INSERT` usera a tasku, potom `DELETE` toho usera, ktorý skončil na `violates foreign key constraint "fk_tasks_owner"`. Kontajner aj bežiaca aplikácia sú po overení zmazané.

Vedľajší nález z tohto behu: Liquibase na Postgrese 16 vygeneroval `id` ako `GENERATED BY DEFAULT AS IDENTITY`, nie ako `bigserial`.

**Čo našiel review:** Dva nálezy, oba mimo rozsahu tohto kroku, oba zapísané do plánu tam, kde sa na ne narazí.

Prvý sa týka sekvencie: explicitná hodnota `id` v inserte **neposunie** identity sekvenciu, takže seed dáta z kroku 7 s natvrdo zadanými `id` by spôsobili, že prvá reálna registrácia dostane `id = 1` a spadne na `pk_users` — používateľ by na validnú registráciu dostal 409 alebo 500. Poznámka aj s riešením (seed bez `id`, `owner_id` cez `valueComputed` subselect na email) je doplnená do kroku 7. Za zmienku stojí, že `spring-reviewer` odvodil z class súborov Liquibase, že vzniká `bigserial`; reálny beh ukázal `identity`. Mechanizmus je iný, dôsledok totožný — a nález platí, aj keď jeho zdôvodnenie bolo v detaile nepresné. Overenie proti bežiacej DB tu bolo rozdielom medzi „vyzerá to tak" a „viem to".

Druhý nález: `uk_users_email` je nad obyčajným `varchar`, teda case-sensitive. Bez normalizácie by `Ada@firma.sk` a `ada@firma.sk` boli dva účty a prihlásenie inou veľkosťou písmen by pri správnom hesle vrátilo 401. Rozhodol som sa **nezasahovať do schémy** (`citext` ani funkčný unique index nad `lower(email)`) a namiesto toho normalizovať email na lowercase v service vrstve — jedno pravidlo na jednom mieste, schéma zostáva prenositeľná a `findByEmail` funguje bez špeciálneho dopytu. Zapísané do kroku 13, s odkazom na kroky 12 a 15.

Čo zostáva otvorené: správnosť migrácií zatiaľ nestráži žiadny automatický test. Regresiu zachytia až integračné testy na Testcontainers v kroku 24 — do vtedy je jediným dôkazom manuálny beh popísaný vyššie.
