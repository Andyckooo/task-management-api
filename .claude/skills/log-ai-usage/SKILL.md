---
name: log-ai-usage
description: Zapíš do docs/AI_USAGE.md, ako vznikol krok N
disable-model-invocation: true
argument-hint: <číslo kroku>
---

Zapíš do `docs/AI_USAGE.md`, ako vznikol krok **$1**.

Zadanie od GoodRequestu vyžaduje: *„aby bola celá metodika viditeľná alebo zdokumentovaná v repozitári spolu so zdrojovým kódom."* Tento súbor je ten doklad.

Píše sa priebežne po každom kroku zámerne — dokument napísaný spätne na konci projektu je vágny, lebo detaily sa zabudnú.

## Postup

1. Pozri sa, čo sa v kroku `$1` reálne dialo — `git show` pre daný commit, prípadne priebeh konverzácie.
2. Pripoj nový záznam **na koniec** `docs/AI_USAGE.md`. Predchádzajúce záznamy neprepisuj ani neupravuj.

## Formát záznamu

```markdown
### Krok $1 — <názov commitu>

**Čo generoval Claude:** <konkrétne súbory a rozsah>

**Čo som zmenil ja:** <úpravy používateľa; ak nič, tak vynechaj">

**Čo bolo overené:** <čo sa overovalo v dokumentácii alebo testami, nie odhadom>

**Čo našiel review:** <nálezy agenta spring-reviewer a ako sa vyriešili; ak nič, napíš „bez nálezov">
```

## Dôležité

**Záznam musí byť úprimný, vrátane prípadov, keď niečo nevyšlo na prvý raz.**

Log, v ktorom všetkých 30 krokov prebehlo bezchybne, pôsobí ako fikcia a recenzent to rozozná. Log, kde je vidno, že review zachytil chybu a opravila sa, je naopak dôkaz, že proces reálne funguje. To isté platí pre veci, ktoré Claude navrhol zle a používateľ ich prepísal — práve tie sú najsilnejším argumentom, že autor kódu rozumie.

Nepridávaj hodnotenia typu „úspešne implementované" ani chválu. Sú to fakty, nie report.
