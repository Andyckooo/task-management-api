---
name: develop-step
description: Implementuj krok N z docs/COMMIT_PLAN.md, over build a sprav review. Necommituje.
disable-model-invocation: true
argument-hint: <číslo kroku>
---

Implementuj krok **$1** z `docs/COMMIT_PLAN.md`.

Kroky vykonaj v tomto poradí. Ak niektorý zlyhá, zastav sa a povedz to — nepokračuj ďalej.

**Tento skill nič necommituje a nič nestagne.** Končí zhrnutím, aby si používateľ zmeny sám prezrel. Commit rieši `/commit-message`, ktorý spúšťa používateľ manuálne až vtedy, keď je so zmenami spokojný.

## 1. Načítaj zadanie kroku

Prečítaj `docs/COMMIT_PLAN.md` a nájdi krok číslo `$1`. Ak taký krok neexistuje, skonči a vypíš zoznam dostupných krokov.

Prečítaj aj `CLAUDE.md` — pravidlá projektu platia pre každý krok.

Ak sa krok odvoláva na rozhodnutie R1–R7 zo sekcie „Rozhodnutia, ktoré treba spraviť skôr než sa na ne narazí", drž sa ho presne.

## 2. Implementuj — výhradne rozsah tohto kroku

Sprav presne to, čo je v kroku `$1`, a nič viac.

Ak na dokončenie potrebuješ kód, ktorý plán zaraďuje do neskoršieho commitu, **zastav sa a povedz to** namiesto toho, aby si ho predbiehal. Buď plán obsahuje chybu v poradí (tak ju oprav v `COMMIT_PLAN.md` ako samostatnú zmenu), alebo si rozsah zle pochopil.

Toto pravidlo je dôležité: bez neho sa 30 čitateľných commitov zlepí do piatich veľkých a história stratí hodnotu.

## 3. Over build

`./mvnw verify` musí prejsť. Ak zlyhá, oprav príčinu — necommituj červený strom.

Ak v tomto kroku ešte nie sú žiadne testy, stačí, že prejde kompilácia.

## 4. Review

Spusti agenta `spring-reviewer` na aktuálny diff (`git diff` + `git diff --staged`, pri prvom commite `git status`).

Potvrdené nálezy oprav. Pri nálezoch označených ako podozrenie sa rozhodni a zdôvodni, prečo ich neriešiš.

## 5. Zhrň, čo vzniklo

Používateľ musí vedieť obhájiť každý riadok kódu na pohovore. Preto na záver stručne napíš:

- ktoré súbory pribudli alebo sa zmenili a načo sú
- ktoré rozhodnutie si spravil a aká alternatíva bola zamietnutá
- čo v tomto kroku zostalo úmyselne nedorobené (rieši to neskorší commit)

Buď konkrétny a stručný. Toto nie je changelog, ale podklad na pochopenie.

## 6. Zastav sa — necommituj

Tu skill končí. **Nespúšťaj `git add` ani `git commit`** a nespúšťaj `/log-ai-usage` — zápis do `docs/AI_USAGE.md` je súčasťou `/commit-message`.

Dôvod: používateľ si chce zmeny najprv prezrieť a prípadne upraviť. Keby sa commitovalo tu, prezeral by už hotovú históriu a záznam v `AI_USAGE.md` by opisoval kód, ktorý sa ešte môže zmeniť.

Pripomeň používateľovi:

- `/commit-message` — až keď sú zmeny v poriadku; zapíše `docs/AI_USAGE.md` a navrhne commit hlášku
- `/explain <trieda>` — nechať si vysvetliť kľúčovú triedu z tohto kroku
