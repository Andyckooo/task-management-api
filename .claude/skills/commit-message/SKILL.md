---
name: commit-message
description: Vypíš návrh Conventional Commit hlášky na základe aktuálnych zmien. Necommituje.
disable-model-invocation: true
---

Pozri sa na aktuálne zmeny a **vypíš návrh commit hlášky**. Nič necommituj a nič nemeň —
používateľ si hlášku prečíta, prípadne upraví, a commitne sám.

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
ktoré súbory doň patria a samostatnú hlášku. Rozhodnutie nechaj na používateľovi.

## 3. Napíš hlášku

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

## 4. Vypíš výsledok

Hlášku daj do jedného code blocku, aby sa dala skopírovať celá naraz. Pod ním jednou vetou
zhrň, na základe čoho si telo napísal — nech používateľ vidí, či si zmenu pochopil správne.

## Dôležité

- **Necommituj.** Ani keď hláška vyzerá hotovo. `CLAUDE.md`: commituje sa len na výslovnú žiadosť.
- **Nikdy nedávaj do hlášky heslá, tokeny ani secrety**, aj keby boli v diffe — hláška ide
  do histórie natrvalo.
- Žiadne „wip", „fixes", „update" ani chvála vlastnej práce. Sú to fakty, nie report.
