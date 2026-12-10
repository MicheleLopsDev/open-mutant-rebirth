# Sessione 4: interprete, flusso ed espressioni

*Scritto il 10 dicembre 2026.* Prima sessione della fase 2 (vedi [Fase 2](12-fase-2-interprete.md#4-divisione-in-sessioni)). Si porta l'interprete degli script con lo scheduler, tutte le istruzioni di flusso e tutti i codici di espressione, più le cinque istruzioni che il frame 0 usa fuori da questi. Alla fine le passate degli script dei frame 0, 1 e 2 devono dare la stessa memoria del riferimento, byte per byte, per EGA, CGA e VGA.

Come chiesto dal maintainer, scrive tutto l'assistente; il maintainer guarda il codice alla fine.

## 1. Classi

Tutte in `:engine-alis`, salvo dove indicato. Regola delle sessioni precedenti: i file hanno già il nome definitivo e contengono solo quello che serve ora; quello che un gestore chiama e non è ancora portato lancia `NotPortedYet` con l'indirizzo della routine.

| # | Classe o file | Da | Cosa fa | Difficoltà |
| --- | --- | --- | --- | --- |
| 1 | `ScriptVm` (aggiunte) | `vm.js` | Lettura dello script (`fetch8`, `fetch16` e varianti con segno), accesso al record dell'oggetto (`object8`, `object16`, ...), pila delle chiamate dello script, interprete (`runScript`), valutatore (`evaluate`, `evaluateKeep`, `evalNext`, `evalItem`), pila dei valori, i flag `objectGone` e `restartPass`, la palette inviata | Media |
| 2 | `Scheduler` | `vm.js` | `scriptPass` (una passata su tutti gli oggetti), `objectTurn` (il turno di un oggetto: script degli eventi, principale e di ogni frame), `savePosition`, `moveAttached` | Media |
| 3 | `OpcodeTables` | `vm.js` (`STATEMENTS`, `EXPRESSIONS`) | Le tabelle dei gestori, costruite in un posto solo nello stesso ordine del riferimento | Facile |
| 4 | `FlowStatements` (aggiunte) | `ops_flow.js` | Tutte le istruzioni `0x00-0x2f`: salti, chiamate e ritorni, condizioni, assegnazioni con le destinazioni (tabelle di memorizzazione e somma), stampa su console, array, seme casuale, cicli, switch | Difficile |
| 5 | `Expressions` | `ops_expr.js` | Tutti i codici di espressione: costanti, variabili e array, pila dei valori, operatori (divisione con segno dell'80286), numeri casuali, tastiera, joystick, messaggi, informazioni di sistema, stringhe | Difficile |
| 6 | `ViewStatements` | `ops_view.js` | Solo `0x46` definisci vista (con `appendView` e `crossProduct`), `0xbc` palette di base, `0xcf` priorità, `0xd7` blocco della palette | Facile |
| 7 | `ObjectStatements` | `ops_objects.js` | Solo `0x42`, fine del turno | Facile |
| 8 | `dump-reference.mjs` (estensione) | `:tools-extractor` | Per ogni display e per i frame chiesti: memoria prima e dopo la passata (gzip) e un JSON con registri e palette | Facile |
| 9 | `PassReference` e `Main` (modifica) | `:tools-extractor` | Comando `--compare-pass <cartella del gioco> <cartella dei riferimenti> <frame>`: per ogni display e frame parte dallo stato del riferimento, esegue la nostra passata e confronta memoria, registri e palette | Facile |

## 2. Cosa resta fuori

- Le altre istruzioni di `ops_view.js`, `ops_objects.js`, `ops_life.js`, `ops_search.js`, `ops_io.js`: sessioni 6 e 7.
- L'espressione `0x9c` (un file esiste?) usa la ricerca dei file di `ops_io.js`: per ora lancia `NotPortedYet`; arriva nella sessione 6, insieme ai modelli con i caratteri jolly.
- La fine del frame e il ciclo del gioco: sessione 5.
- Gli strumenti di diagnosi del riferimento (`trace`, `step_limit`, `interrupt_hook`): si aggiungono quando servono.

## 3. Test

| Test | File del gioco o riferimento? |
| --- | --- |
| `Expressions`: la divisione con segno tronca verso lo zero e il resto ha il segno del dividendo | No |
| `Expressions`: una divisione per zero divide per 1, come l'originale | No |
| `Expressions`: un quoziente troppo grande dimezza il dividendo due volte, come il gestore 0x7731 | No |
| `Expressions`: `random` segue il generatore dell'originale | No |
| `FlowStatements`: un salto con offset negativo torna indietro nello script | No |
| `FlowStatements`: un'assegnazione scrive nella variabile dell'oggetto | No |
| `FlowStatements`: `switch_sorted` trova la chiave e, se manca, va oltre la tabella | No |
| `Scheduler`: un oggetto inattivo non esegue il suo script | No |
| Passate dei frame 0, 1 e 2 identiche al riferimento per EGA, CGA e VGA | Sì: `omr.game.dir` e `omr.reference.dir` in `local.properties`; se mancano, il test non fa nulla |

## 4. Punti di attenzione

- I gestori restituiscono `SKIP` quando la routine originale scarta l'indirizzo di ritorno del chiamante (`ADD SP,2 ; RET`): la catena di ritorni va riprodotta esattamente, perché decide dove riprende lo script nel frame dopo.
- Le moltiplicazioni degli indici degli array e di `random` sono a 32 bit: in Kotlin con `Long` o con attenzione al segno.
- `vm.dx`, `vm.cx` e `vm.bx` sono registri condivisi: ogni gestore li lascia come li lascia l'originale, anche dove sembra inutile (per esempio `left` che usa BX come variabile temporanea).

## 5. Verifica

1. `node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco 3` registra anche le passate dei frame 0, 1 e 2.
2. `--compare-pass games/metal-mutant/gioco games/metal-mutant/reference 3` e il test di confronto devono dire "identica" per ogni frame e display.
3. Build completa con tutti i test verdi; `:app:assembleDebug` e `:desktop:run` funzionano ancora.

## Implementazione

*10 dicembre 2026.* Scritta tutta dall'assistente. Ogni file portato dice in cima da quale file di `metal-mutant-web` viene.

| Modulo | File |
| --- | --- |
| `:engine-alis` | `OpcodeTables.kt` (con `Handler`, `SKIP`, `CONTINUE`), `ScriptVm.kt` (interprete e valutatore), `Scheduler.kt`, `FlowStatements.kt` (tutto `ops_flow.js`, con `ValueKind`), `Expressions.kt` (tutto `ops_expr.js`), `ViewStatements.kt`, `ObjectStatements.kt`; test `ExpressionsTest`, `ScriptTest` |
| `:tools-extractor` | `PassReference.kt` (con `VmState`), `Main.kt` con `--compare-pass`, `reference/dump-reference.mjs` con le registrazioni delle passate; test `PassReferenceTest` |

Scelte nel porting:

- I gestori sono funzioni `(ScriptVm) -> Boolean` che restituiscono `SKIP` o `CONTINUE`, al posto del simbolo `SKIP` e di `undefined` del riferimento.
- Le tabelle dei gestori si costruiscono in `OpcodeTables`, nello stesso ordine dei moduli del riferimento: i codici `0xe0`, `0xe2` e `0xe4` di `Expressions` sostituiscono quelli delle destinazioni, come in `metal-mutant-web`. Le ho controllate con le tabelle del riferimento in esecuzione.
- La divisione con segno e le moltiplicazioni degli indici e di `random` usano `Long`.
- `ScriptVm.runStatement` esegue una sola istruzione: la usa `runScript` e serve ai test.
- L'espressione `0x9c` lancia `NotPortedYet`: la ricerca dei file arriva nella sessione 6.

Test: 98 in tutto il progetto (13 nuovi), tutti verdi; i confronti con il riferimento hanno girato sui file veri. `:app:assembleDebug` e `:desktop:run` funzionano ancora.

**Confronto con il riferimento**: le passate degli script dei frame 0, 1 e 2, ognuna partendo dallo stato del riferimento, danno **memoria, registri, contatore del timer e palette identici byte per byte** per EGA, CGA e VGA, al primo tentativo. Anche la passata del frame 0 partendo dal nostro avvio è identica. Lo dicono `--compare-pass` e i test di `PassReferenceTest`.

Per rigenerare le registrazioni e confrontare:

```
node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco 3
gradlew.bat :tools-extractor:run --args="--compare-pass games/metal-mutant/gioco games/metal-mutant/reference 3"
```

Il frame 3 cambia livello e usa istruzioni delle sessioni 6 e 7: lì il nostro motore si ferma con `NotPortedYet`. La prossima è la sessione 5, la fine del frame, che permette di far girare i frame 0-2 dall'avvio senza ripartire dallo stato del riferimento.
