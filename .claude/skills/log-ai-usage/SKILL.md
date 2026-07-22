---
name: log-ai-usage
description: Zapíš do docs/AI_USAGE.md, ako vznikla aktuálna zmena
disable-model-invocation: true
argument-hint: [číslo kroku]
---

Zapíš do `docs/AI_USAGE.md`, ako vzniká aktuálna zmena — **predtým**, než sa commitne.

Argument `$1` je číslo kroku z `docs/COMMIT_PLAN.md` — alebo názov fázy, ak zmena vznikla cez
`/develop-phase`. Je **voliteľný**: ak chýba, odvoď si z diffu a z plánu, čoho sa zmena týka,
a zvoľ opisný názov záznamu (viď bod 2).

Za celú fázu píš **jeden** záznam, nie záznam na každý jej krok — commit je tiež jeden.

Bežne tento skill volá `/commit-message`, ktorý ho spúšťa tesne pred tým, než navrhne hlášku.
Priamo ho spúšťaj len vtedy, keď chceš zapísať záznam bez toho, aby si riešil commit hlášku.

Zadanie od GoodRequestu vyžaduje: *„aby bola celá metodika viditeľná alebo zdokumentovaná v repozitári spolu so zdrojovým kódom."* Tento súbor je ten doklad.

Píše sa priebežne pred každým commitom zámerne — dokument napísaný spätne na konci projektu je vágny, lebo detaily sa zabudnú. Zápis pred commitom (nie po ňom) zároveň znamená, že záznam sa dá zaradiť do **toho istého** commitu ako kód, ktorý opisuje, namiesto vlastného dobiehajúceho „docs" commitu.

> **Presadené hookom.** `.claude/settings.json` má PreToolUse hook (`require_ai_usage_log.py`), ktorý blokuje skutočný `git commit`, pokiaľ `docs/AI_USAGE.md` nie je súčasťou toho istého commitu. Hook sa pýta priamo git indexu (`git diff --cached --name-only`), takže kontroluje reálny obsah commitu, nie to, či sa súbor náhodou nedávno editoval. Ak commit zlyhá s touto hláškou, spusti tento skill a commit zopakuj.

## Postup

1. Zisti, čo sa **chystá byť commitnuté** — nie hotová história:
   - Ak je niečo v indexe: `git diff --staged` (+ `git status --short` pre kontext) — analyzuj **len staged** zmeny.
   - Ak je index prázdny: `git diff` + untracked súbory (`git status --short`) — analyzuj **všetky** aktuálne zmeny.
   - Diff si naozaj prečítaj — nepíš záznam z názvov súborov.
2. Over rozsah voči `docs/COMMIT_PLAN.md` — ak si dostal `$1`, tak voči kroku (alebo fáze) `$1`, inak nájdi krok, ktorému zmena zodpovedá. Ak zmena nezodpovedá presne číslovanému kroku (napr. drobná dokumentačná oprava mimo plánu), použi namiesto čísla krátky opisný názov (`Krok 2b — …`, `Mimo plánu — …`). Pri celej fáze je nadpisom `Fáza <číslo> — <názov fázy>` a v zázname vymenuj, ktoré kroky plánu pokrýva.
3. Pripoj nový záznam **na koniec** `docs/AI_USAGE.md`. Predchádzajúce záznamy neprepisuj ani neupravuj.
4. **Zaraď `docs/AI_USAGE.md` do rovnakého commitu:** `git add docs/AI_USAGE.md`. Nie je to formalita — presne toto PreToolUse hook kontroluje, takže bez `git add` commit neprejde.

## Formát záznamu

```markdown
### Krok <číslo alebo opisný názov> — <názov commitu>
<!-- pri celej fáze: ### Fáza <číslo> — <názov fázy> (kroky <od>–<do>) -->

**Čo generoval Claude:** <súbory a rozsah, jedna veta>

**Čo som zmenil ja:** <úpravy používateľa jednou vetou na úpravu; ak nič, vynechaj celý riadok>

**Čo bolo overené:** <čo a ako sa overilo, jedna vec = jedna veta>

**Čo našiel review:** <nález a oprava, jedna veta na nález; ak nič, napíš „bez nálezov">
```

Každá odrážka je **niekoľko krátkych viet, nie odstavec.** Píš tak, aby recenzent pochopil, čo
sa stalo a prečo, na prvé prečítanie — nie ako prepis priebehu konverzácie. Vynechaj vedľajšie
detaily, medzikroky ladenia a technické cesty, ktoré k výsledku neviedli; zostáva len to, čo je
k pochopeniu rozhodnutia potrebné. Konkrétne mená súborov, príkazov a chybových hlášok patria do
záznamu len vtedy, keď bez nich vec nedáva zmysel.

## Dôležité

**Záznam musí byť úprimný, vrátane prípadov, keď niečo nevyšlo na prvý raz.**

Log, v ktorom všetkých 30 krokov prebehlo bezchybne, pôsobí ako fikcia a recenzent to rozozná. Log, kde je vidno, že review zachytil chybu a opravila sa, je naopak dôkaz, že proces reálne funguje. To isté platí pre veci, ktoré Claude navrhol zle a používateľ ich prepísal — práve tie sú najsilnejším argumentom, že autor kódu rozumie.

**Úprimnosť a stručnosť nie sú v rozpore.** Nález alebo chyba sa dá zapísať jednou-dvoma vetami
rovnako presvedčivo ako odstavcom — stačí uviesť, čo sa stalo, prečo, a ako sa to vyriešilo.

Nepridávaj hodnotenia typu „úspešne implementované" ani chválu. Sú to fakty, nie report.
