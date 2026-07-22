---
name: explain
description: Vysvetli triedu alebo súbor a vygeneruj kontrolné otázky na pohovor
disable-model-invocation: true
argument-hint: <názov triedy alebo cesta k súboru>
---

Vysvetli `$1` tak, aby to používateľ vedel obhájiť na technickom pohovore.

Kód v tomto projekte píše Claude, ale zadanie od GoodRequestu explicitne hovorí: *„je očakávané, že budete vedieť popísať a vysvetliť fungovanie celého zdrojového kódu, vrátane generovaných súčastí."* Tento skill je poistka, aby to platilo.

## Postup

1. Nájdi a prečítaj `$1`. Ak je to len názov triedy, dohľadaj súbor cez Glob/Grep.
2. Prečítaj aj súvisiace triedy — bez kontextu sa vysvetlenie nedá spraviť poriadne (napr. pri service aj jej repository, DTO a controller).
3. Napíš vysvetlenie **po slovensky** podľa štruktúry nižšie.
4. Pripoj ho do `docs/CODE_WALKTHROUGH.md` (súbor vytvor, ak neexistuje). Existujúce záznamy neprepisuj.

## Štruktúra vysvetlenia

### Čo to robí
Dve až tri vety. Bez omáčky.

### Kde to sedí v toku requestu
Ukáž cestu od HTTP requestu po odpoveď — cez filter chain, controller, service, repository, DB. Konkrétne mená tried a metód, nie abstraktný popis vrstiev.

### Prečo je to napísané takto
Kľúčové rozhodnutie a alternatíva, ktorá bola zamietnutá, aj s dôvodom. Ak sa rozhodnutie viaže na `CLAUDE.md` alebo na R1–R6 v `docs/COMMIT_PLAN.md`, odkáž naň.

### Kde je to krehké
Čo by túto triedu rozbilo. Aký vstup nie je ošetrený. Čo sa stane pri súbehu. Ktorý predpoklad platí len dovtedy, kým sa nezmení niečo inde.

### Otázky, ktoré môžu prísť na pohovore
Tri až päť otázok aj s odpoveďami. Cieľ nie sú ľahké otázky — píš tie, ktoré položí niekto, kto Spring pozná a hľadá slabé miesto.

## Dôležité

**Nepíš marketingové vysvetlenia.** Ak je niečo v kóde kompromis, slabina alebo vec spravená narýchlo, pomenuj to priamo. Vysvetlenie, ktoré všetko chváli, je na prípravu bezcenné — a pohovorujúci nájde presne to miesto, ktoré si obišiel.

Ak pri čítaní kódu nájdeš skutočnú chybu, povedz to hneď na začiatku výstupu, nie až medzi otázkami.
