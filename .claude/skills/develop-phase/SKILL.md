---
name: develop-phase
description: Implementuj celú fázu z docs/COMMIT_PLAN.md naraz (všetky jej kroky), over build a sprav review. Necommituje.
disable-model-invocation: true
argument-hint: <číslo fázy>
---

Implementuj **celú fázu $1** z `docs/COMMIT_PLAN.md` — teda **všetky kroky, ktoré do nej patria**, ako
jednu súvislú zmenu.

> `$1` je číslo **fázy**, nie kroku. Číslovanie sa prekrýva (fáza 3 = commity 9–13), takže si to over
> v pláne skôr, než začneš písať kód.

Toto je alternatíva k `/develop-step` pre prípad, keď sú kroky fázy tak previazané, že samostatné
commity by boli umelé (napr. migrácie + entity + repozitáre). Cena za to je hrubšia história —
z 5 commitov ostane 1. Ak si nie si istý, že to používateľ chce, **radšej sa spýtaj**, či nemá ísť
`/develop-step` krok po kroku.

**Tento skill nič necommituje a nič nestagne.** Končí zhrnutím, aby si používateľ zmeny sám prezrel.
Commit rieši `/commit-message`, ktorý spúšťa používateľ manuálne až vtedy, keď je so zmenami spokojný.

## 1. Načítaj zadanie fázy

Prečítaj `docs/COMMIT_PLAN.md` a nájdi sekciu `## Fáza $1 — …`. Ak taká fáza neexistuje, skonči
a vypíš zoznam dostupných fáz.

Prečítaj aj `CLAUDE.md` — pravidlá projektu platia pre každý krok.

Vypíš používateľovi, ktoré kroky do fázy patria a v akom poradí ich ideš robiť. Nech hneď na začiatku
vidí rozsah, ktorý sa chystá skontrolovať.

Ak sa niektorý krok odvoláva na rozhodnutie R1–R7 zo sekcie „Rozhodnutia, ktoré treba spraviť skôr než
sa na ne narazí", drž sa ho presne.

## 2. Implementuj kroky v poradí podľa plánu

Poradie krokov v pláne nie je náhodné — kroky v rámci fázy na sebe stávajú (migrácia → entita →
repozitár). Nepreskakuj ich a nezlučuj do jedného ťahu; iba ich necommituj zvlášť.

Hranica rozsahu sa oproti `/develop-step` posúva z kroku na **fázu**:

- V rámci fázy `$1` sa kroky môžu voľne odvolávať na seba navzájom.
- Kód z **neskoršej fázy** nepredbiehaj. Ak ho na dokončenie potrebuješ, **zastav sa a povedz to** —
  buď má plán chybu v poradí (tak ju oprav v `COMMIT_PLAN.md` ako samostatnú zmenu), alebo si rozsah
  zle pochopil.

Ak niektorý krok zlyhá alebo narazíš na rozhodnutie, ktoré plán nerieši, **zastav sa na ňom**
a povedz to. Nedokončuj zvyšné kroky naslepo — používateľ potrebuje vedieť, kde presne fáza zastala.

## 3. Over build

Na konci fázy musí prejsť `./mvnw verify`. Ak zlyhá, oprav príčinu — necommituj červený strom.

Verify stačí spustiť **raz na záver celej fázy**, nie po každom kroku: fáza je jeden commit, takže
zelený musí byť až jej výsledok. Výnimka je krok, po ktorom je rýchla kontrola lacnejšia než hľadanie
príčiny neskôr (typicky prvá Liquibase migrácia alebo zmena `pom.xml`) — tam over hneď.

Ak vo fáze ešte nie sú žiadne testy, stačí, že prejde kompilácia.

## 4. Review

Spusti agenta `spring-reviewer` na diff **celej fázy** (`git diff` + `git diff --staged`, pri prvom
commite `git status`).

Potvrdené nálezy oprav. Pri nálezoch označených ako podozrenie sa rozhodni a zdôvodni, prečo ich
neriešiš.

## 5. Zhrň, čo vzniklo

Používateľ musí vedieť obhájiť každý riadok kódu na pohovore — a pri fáze je toho naraz viac než pri
jednom kroku, takže zhrnutie je o to dôležitejšie. Napíš:

- **po krokoch:** čo ktorý krok pridal a načo to je (krátko, pár riadkov na krok)
- **za celú fázu:** ktoré rozhodnutia si spravil a aké alternatívy boli zamietnuté
- čo vo fáze zostalo úmyselne nedorobené (rieši to neskoršia fáza)

Buď konkrétny a stručný. Toto nie je changelog, ale podklad na pochopenie.

## 6. Zastav sa — necommituj

Tu skill končí. **Nespúšťaj `git add` ani `git commit`** a nespúšťaj `/log-ai-usage` — zápis do
`docs/AI_USAGE.md` je súčasťou `/commit-message`.

Dôvod: používateľ si chce zmeny najprv prezrieť a prípadne upraviť. Keby sa commitovalo tu, prezeral
by už hotovú históriu a záznam v `AI_USAGE.md` by opisoval kód, ktorý sa ešte môže zmeniť.

Pripomeň používateľovi:

- `/commit-message` — až keď sú zmeny v poriadku; zapíše do `docs/AI_USAGE.md` jeden záznam za celú
  fázu a navrhne commit hlášku
- `/explain <trieda>` — nechať si vysvetliť kľúčovú triedu z tejto fázy

Ak si počas review alebo implementácie zistil, že fáza obsahuje **dve nesúvisiace veci**, povedz to
tu a navrhni, ktoré súbory patria do ktorého commitu. `/commit-message` píše hlášku len pre staged
zmeny, takže používateľ vie fázu rozdeliť tak, že si postupne nastagne jednotlivé časti.
