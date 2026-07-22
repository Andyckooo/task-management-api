---
name: commit-step
description: Implementuj krok N z docs/COMMIT_PLAN.md, over build, sprav review a commitni
disable-model-invocation: true
argument-hint: <číslo kroku>
---

Implementuj krok **$1** z `docs/COMMIT_PLAN.md`.

Kroky vykonaj v tomto poradí. Ak niektorý zlyhá, zastav sa a povedz to — nepokračuj ďalej.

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

## 5. Zhrň, čo vzniklo — pred commitom

Používateľ musí vedieť obhájiť každý riadok kódu na pohovore. Preto **pred commitom** stručne napíš:

- ktoré súbory pribudli alebo sa zmenili a načo sú
- ktoré rozhodnutie si spravil a aká alternatíva bola zamietnutá
- čo v tomto kroku zostalo úmyselne nedorobené (rieši to neskorší commit)

Buď konkrétny a stručný. Toto nie je changelog, ale podklad na pochopenie.

## 6. Commitni

Conventional Commits, presne v tvare z plánu:

```
<typ>(<scope>): <popis v imperatíve, malým písmenom, bez bodky>

<telo: PREČO, nie ČO>
```

Telo napíš po **anglicky** a využi ho na zdôvodnenie — zadanie hodnotí, či je jasné, aké rozhodnutia boli urobené. Ak plán pri kroku uvádza „Telo commitu:", použi to.

Do commitu daj len súbory patriace k tomuto kroku.

## 7. Na záver

Pripomeň používateľovi dva nadväzujúce kroky:

- `/explain <trieda>` — nechať si vysvetliť kľúčovú triedu z tohto commitu
- `/log-ai-usage $1` — zapísať, ako krok vznikol
