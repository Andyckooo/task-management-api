---
name: commit-message
description: Zapíš docs/AI_USAGE.md a vypíš návrh Conventional Commit hlášky. Necommituje.
disable-model-invocation: true
---

Pozri sa na aktuálne zmeny, **zapíš záznam do `docs/AI_USAGE.md`** a **vypíš návrh commit hlášky**.
Necommituj — používateľ si hlášku prečíta, prípadne upraví, a commitne sám.

Tento skill spúšťa používateľ **manuálne**, až keď je so zmenami spokojný. `/develop-step` sa
zastaví pred gitom práve preto, aby bol medzi implementáciou a commitom priestor na kontrolu.

## 1. Zisti, čo sa zmenilo

```
git status --short
git diff --staged
git diff
```

- Ak je **niečo v indexe**, hlášku píš **len pre staged zmeny** — to je to, čo pôjde do commitu.
- Ak index je prázdny, vezmi nestagované zmeny aj untracked súbory.
- Ak nie sú žiadne zmeny, povedz to a skonči.

Diff si naozaj prečítaj. Hláška sa píše z toho, čo kód robí, nie z názvov súborov.

## 2. Over, či je to jedna logická zmena

`CLAUDE.md` hovorí: jeden commit = jedna logická zmena.

Ak zmeny pokrývajú viac nesúvisiacich vecí (napr. nová funkcia **a** oprava inej vrstvy),
**nevtláčaj ich do jednej hlášky.** Namiesto toho navrhni rozdelenie: pre každý commit uveď,
ktoré súbory doň patria a samostatnú hlášku. Rozhodnutie nechaj na používateľovi —
v takom prípade `docs/AI_USAGE.md` zatiaľ **nezapisuj**, počkaj, ako sa rozhodne deliť.

Výnimka: ak zmena vznikla cez `/develop-phase`, obsahuje viac krokov plánu **zámerne** a je to
jedna logická zmena, pokiaľ ich drží pohromade téma fázy (napr. „doména a persistencia").
Rozdelenie navrhni len vtedy, keď vo fáze naozaj sedí niečo, čo s ňou nesúvisí.

## 3. Zapíš docs/AI_USAGE.md

Spusti `/log-ai-usage`. Ak zmeny zodpovedajú číslovanému kroku z `docs/COMMIT_PLAN.md`,
odovzdaj mu jeho číslo (`/log-ai-usage 5`); ak pokrývajú celú fázu, odovzdaj mu jej názov
(`/log-ai-usage "Fáza 1 — Doména a persistencia"`) — vznikne **jeden** záznam za celú fázu,
nie záznam na každý krok. Inak ho spusti bez argumentu a nechaj ho zvoliť opisný názov.

Skill pripojí záznam na koniec `docs/AI_USAGE.md` a sám ho nastagne (`git add docs/AI_USAGE.md`),
takže pôjde do **toho istého** commitu ako kód, ktorý opisuje — nie do dobiehajúceho „docs" commitu.

Nie je to formalita: `.claude/settings.json` má PreToolUse hook, ktorý `git commit` zablokuje,
pokiaľ `docs/AI_USAGE.md` nie je medzi súbormi toho commitu. Bez tohto kroku používateľovi
commit v ďalšom kroku neprejde.

`docs/AI_USAGE.md` je **meta-záznam o procese** — v commit hláške ho nespomínaj a nepíš preň
vlastný commit.

## 4. Napíš hlášku

Formát a slovník sú v `CLAUDE.md` (sekcia „Konvencie commitov"). Zhrnutie:

```
<typ>(<scope>): <popis v imperatíve, malým písmenom, bez bodky>

<telo po anglicky: PREČO, nie ČO>
```

- Typy: `feat`, `fix`, `test`, `docs`, `build`, `chore`, `refactor`, `ci`
- Scopes: `db`, `domain`, `security`, `auth`, `user`, `task`, `error`, `api`, `docs`
  — ak žiadny nesedí, scope vynechaj, nevymýšľaj nový
- Predmet do ~72 znakov
- Ak krok zodpovedá kroku z `docs/COMMIT_PLAN.md`, použi hlášku odtiaľ vrátane poznámky
  „Telo commitu:", ak tam je

**Telo je to podstatné.** Zadanie sa hodnotí okrem iného podľa toho, či je jasné, aké rozhodnutia
boli urobené — a história commitov je na to najlepšie miesto. Do tela patrí:

- prečo je to riešené takto a **aká alternatíva bola zamietnutá**
- čoho sa zmena zámerne nedotkla, ak by to čitateľa napadlo
- odkaz na rozhodnutie R1–R7 z `COMMIT_PLAN.md`, ak sa ho commit týka

Do tela **nepatrí** výpočet zmenených súborov — ten je v diffe.

**Drž telo čo najstručnejšie.** Jedno rozhodnutie = jedna–dve vety, nie odstavec. Viac rozhodnutí
= viac krátkych odstavcov, každý na vlastné „prečo", žiadne dlhé rozprávanie o tom, ako sa k nemu
dospelo. Ak sa dá to isté povedať kratšie bez straty zdôvodnenia, skráť to. Cieľ je hláška, ktorú
si recenzent prečíta za pár sekúnd, nie záznam z konverzácie.

## 5. Vypíš výsledok

Hlášku daj do jedného code blocku, aby sa dala skopírovať celá naraz. Pod ním jednou vetou
zhrň, na základe čoho si telo napísal — nech používateľ vidí, či si zmenu pochopil správne.

Dopíš, ktoré súbory má používateľ dostagovať, ak v indexe zatiaľ nie sú.

## Dôležité

- **Necommituj.** Ani keď hláška vyzerá hotovo. `CLAUDE.md`: commituje sa len na výslovnú žiadosť.
- Jediné, čo tento skill stagne, je `docs/AI_USAGE.md` — a to preto, že bez toho hook commit
  zablokuje. Ostatné súbory nechaj tak, ako ich používateľ pripravil.
- **Nikdy nedávaj do hlášky heslá, tokeny ani secrety**, aj keby boli v diffe — hláška ide
  do histórie natrvalo.
- Žiadne „wip", „fixes", „update" ani chvála vlastnej práce. Sú to fakty, nie report.
