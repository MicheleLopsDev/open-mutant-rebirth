# Sessione 6: le istruzioni dell'introduzione

*Scritto l'11 dicembre 2026.* Terza sessione della fase 2 (vedi [Fase 2](12-fase-2-interprete.md#4-divisione-in-sessioni)). L'obiettivo è far girare l'introduzione **dal nostro avvio** fino al frame 185, identica al riferimento, memoria video compresa, su EGA, CGA e VGA. Il frame 186 è il primo che usa l'audio (`tone_fade`, `0x6d`): l'audio è della sessione 7.

Come le precedenti, la scrive l'assistente, salvo le classi che il maintainer sceglie di scrivere lui. È divisa fin da subito in **blocchi brevi**: ognuno ha un solo obiettivo e un punto di controllo; alla fine di un blocco l'assistente si ferma, manda un resoconto breve e aspetta il via.

## 1. Cosa serve davvero

Per non portare codice che l'introduzione non usa, ho misurato quali istruzioni esegue il riferimento nei primi 300 frame (VGA) e le ho confrontate con le tabelle del nostro motore. Mancano solo queste:

| Codice | Gestore nel riferimento | File | Primo frame |
| --- | --- | --- | --- |
| espressione `0x9c` | `file_exists` | `ops_expr.js` | 3 |
| `0x40` | `create` (con `spawn`) | `ops_life.js` | 3 |
| `0x45` | `load` | `ops_life.js` | 3 |
| `0x47` | `set_view` | `ops_objects.js` | 3 |
| `0x62`, `0x64` | spengono i bit 0 e 1 del byte -0x24 dell'oggetto | `ops_objects.js` | 3 |
| `0x66` | `flush_messages` | `ops_objects.js` | 3 |
| `0x6a` | `frame_ticks` | `ops_objects.js` | 3 |
| `0x4e` | `show_view` | `ops_view.js` | 3 |
| `0x68` | `palette` | `ops_view.js` | 3 |
| `0xbe` | `palette_record` | `ops_view.js` | 3 |
| `0xba` | `font` | `ops_view.js` | 3 |
| `0x49`, `0xa7` | `_draw` (aggiunge un nodo da disegnare) | `ops_view.js` | 3, 8 |
| `0x4b` | `_remove_slot_nodes` | `ops_view.js` | 4 |
| `0x6d` | `tone_fade` | `ops_io.js` | 186: sessione 7 |

I gestori sono corti (da 2 a 18 righe), ma chiamano routine di aiuto più lunghe (`spawn`, l'inserimento dei nodi per profondità, le palette): le elenca ogni blocco quando parte.

Oggi, partendo dallo stato del riferimento, le passate VGA dei frame 0-185 vanno così: **123 già identiche**, 60 si fermano su `0x49`, una su `0x4b` (frame 4), una su `0xa7` (frame 8), una su `file_exists` (frame 3, che poi usa quasi tutte le altre).

Restano fuori, perché l'introduzione non li usa: `ops_search.js` (la ricerca degli oggetti) e il resto di `ops_objects.js`, `ops_life.js` e `ops_view.js`. Arriveranno quando servono alla partita.

## 2. Blocchi

| Blocco | Obiettivo | Classi | Punto di controllo |
| --- | --- | --- | --- |
| 6a | Il disegno degli oggetti: `0x49`, `0xa7`, `0x4b`, con l'inserimento dei nodi per profondità | `ViewStatements` (aggiunte) | Dallo stato del riferimento, le passate dei frame 4-185 identiche su EGA, CGA e VGA |
| 6b | Oggetti e vita: `0x9c` `file_exists`, `0x40` `create`, `0x45` `load`, `0x47`, `0x62`, `0x64`, `0x66`, `0x6a` | `Expressions`, `LifeStatements`, `ObjectStatements` (aggiunte) | La passata del frame 3 supera tutte queste istruzioni; ognuna ha il suo test |
| 6c | Viste, palette e carattere: `0x4e` `show_view`, `0x68` `palette`, `0xbe` `palette_record`, `0xba` `font` | `ViewStatements` (aggiunte) | Dallo stato del riferimento, le passate dei frame 0-185 tutte identiche, palette inviata compresa |
| 6d | L'introduzione dal nostro avvio | Nessuna classe nuova; registrazioni dei frame 0-185 | `--compare-frames` dei frame 0-185 dal nostro avvio identico (memoria, registri, tick, memoria video) e schermata della finestra a un frame dell'introduzione; build completa, sezione Implementazione, il maintainer dà l'ok per la push |

## 3. Verifica

- Le registrazioni di 186 frame per tre display occupano circa 85 MB; stanno in `games/metal-mutant/reference/`, fuori da git:

```
node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco 186
```

- `--compare-pass` dice per ogni frame se la passata è identica o su quale istruzione si ferma: è il controllo dei blocchi 6a-6c.
- `--compare-frames` fa girare i frame dal nostro avvio: è il controllo del blocco 6d.
- I test con il riferimento restano sui frame 0-2, veloci; i confronti lunghi si lanciano a mano.

## 4. Punti di attenzione

- Il frame 3 cambia livello: `load` carica una classe dal disco con il caricatore già portato nella sessione 3 (`LifeStatements`).
- `_draw` scrive i nodi che la fine del frame (sessione 5) poi proietta e disegna: un errore qui si vede anche nella memoria video, che il blocco 6d confronta.
- `file_exists` è la prima istruzione che guarda i file del gioco dallo script: deve leggere la stessa cartella del caricatore, senza scrivere nulla.

## Stato del lavoro

| Blocco | Stato |
| --- | --- |
| 6a | Fatto, 11 dicembre 2026 |
| 6b | Fatto, 11 dicembre 2026 |
| 6c | Fatto, 11 dicembre 2026 |
| 6d | Fatto, 11 dicembre 2026 |

### Blocco 6a, fatto

- `DisplayNodes.kt` (nuovo, da `ops_view.js`, parti "show graphics" e "remove nodes"): la grafica mostrata nei nodi di visualizzazione e la loro rimozione. Oltre a `0x49`, `0xa7` e `0x4b`, che usa l'introduzione, ho registrato tutta la famiglia con lo stesso codice nel riferimento: `0x48`, `0xa6`, `0xa8`-`0xab`, `0x4a`, `0x50`, `0xdb`-`0xdd`.
- `ViewStatements.loadPaletteRecord` (0x4a28), che serve quando un record di palette arriva per sbaglio a 0x2360; `OriginalCrash`, l'eccezione per i punti in cui l'originale va in crash.
- Registrazioni di 186 frame in `games/metal-mutant/reference/` (87 MB, fuori da git).
- Test: `DisplayNodesTest` (nodo nuovo in testa alla vista, lista dell'oggetto ordinata per posto, nodo disegnato tolto alla fine del frame e nodo nuovo tolto subito) e in `PassReferenceTest` le passate dei frame 4-10. In tutto 123 test, tutti verdi.

Punto di controllo: dallo stato del riferimento, **le passate dei frame 0-2 e 4-185 sono identiche** su EGA, CGA e VGA (555 su 558). Resta il frame 3, che si ferma su `file_exists`: è il blocco 6b.

### Blocco 6b, fatto

- `FilePattern.kt` (nuovo, da `ops_io.js`): i modelli dei nomi di file della ricerca di DOS (`*`, `?`, insiemi tra parentesi quadre). In `IoStatements` la ricerca del primo file (DOS 4Eh) e la routine 0x7037; in `Expressions` il codice `0x9c` (`file_exists`).
- `LifeStatements`: `createObject` (0x6d8b), le istruzioni `0x40` (`create`, con `spawn`) e `0x45` (`load`: una classe, oppure il cambio di livello 0x63ee); `Dos.changeDirectory` (int 21h AH=3Bh).
- `ObjectStatements`: `0x47` (vista dell'oggetto), `0x62` e `0x64` (bit 0 e 1 dello stato), `0x66` (svuota la coda dei messaggi), `0x6a` (tick di un frame). Le registrazioni seguono l'ordine del riferimento: prima gli oggetti, poi la vita.
- Test: `FilePatternTest`, `ObjectStatementsTest`, `file_exists` in `IoStatementsTest`, `changeDirectory` in `LifeStatementsTest`. In tutto 131 test, tutti verdi.

Punto di controllo: il frame 3, dallo stato del riferimento, ora supera tutte le istruzioni del blocco su EGA, CGA e VGA e si ferma su `0xba` (il carattere), che è nel blocco 6c; le altre passate restano identiche (555 su 558). Il nostro avvio è identico fino al frame 2 e si ferma nello stesso punto del frame 3.

### Blocco 6c, fatto

- `ViewStatements`: `0x4e` (`showView`, con `unlinkView`), `0x68` (`palette`) e `0xbe` (`paletteRecord`), che caricano un record di palette della classe, e `0xba` (`font`).
- Test: `ViewStatementsTest` (vista mostrata e spostata in fondo, vista tolta in mezzo alla lista, palette negativa, carattere) e in `PassReferenceTest` le passate dei frame 3-10. In tutto 135 test, tutti verdi.

Punto di controllo: dallo stato del riferimento, **tutte le 558 passate dei frame 0-185 sono identiche** su EGA, CGA e VGA, palette inviata compresa. In più, `--compare-frames` dice già che **i frame 0-185 dal nostro avvio sono identici** al riferimento sui tre display, memoria video compresa: al blocco 6d restano la schermata della finestra, la sezione Implementazione e la build completa.

### Blocco 6d, fatto

- La finestra (test `GameWindowTest`, VGA) parte dal nostro avvio, disegna tutto il logo Silmarils e si ferma al frame 186 con il messaggio "Non ancora portato: statement 0x6d", cioè `tone_fade`, il primo suono: è la sessione 7. Schermata in `build/screenshot-sessione-6.png`.
- Le schermate VGA dei frame 60, 120 e 185 dal nostro avvio sono identiche pixel per pixel a quelle di `metal-mutant-web` (`build/sessione-6-vga-N.png` e `build/riferimento-6-vga-N.png`, non versionate). Attenzione: `--screenshot` vuole il numero di frame eseguiti, `--reference-screenshot` il frame la cui fine è registrata; lo stesso schermo è `--screenshot ... 61` e `--reference-screenshot ... 60`.
- `gradlew build --rerun-tasks` e `:app:assembleDebug` passano; 135 test, tutti verdi.

## Implementazione

*11 dicembre 2026.* Scritta tutta dall'assistente, in quattro blocchi brevi (6a-6d). Ogni file portato dice in cima da quale file di `metal-mutant-web` viene.

| Modulo | File | Cosa fa |
| --- | --- | --- |
| `:engine-alis` | `DisplayNodes.kt` (nuovo) | La grafica mostrata nei nodi di visualizzazione: `0x48`, `0x49`, `0xa6`-`0xab`, inserimento per profondità; rimozione `0x4a`, `0x4b`, `0x50`, `0xdb`-`0xdd` |
| | `FilePattern.kt` (nuovo) | I modelli dei nomi della ricerca di DOS (`*`, `?`, insiemi) |
| | `ViewStatements.kt` | `0x4e` mostra una vista; `0x68` e `0xbe` palette da un record della classe; `0xba` carattere del testo; `loadPaletteRecord` |
| | `ObjectStatements.kt` | `0x47` vista dell'oggetto; `0x62`, `0x64` bit dello stato; `0x66` svuota i messaggi; `0x6a` tick di un frame |
| | `LifeStatements.kt` | `createObject`, `0x40` crea un oggetto (`spawn`), `0x45` carica una classe o cambia livello; `Dos.changeDirectory` |
| | `IoStatements.kt`, `Expressions.kt` | Ricerca del primo file (DOS 4Eh) ed espressione `0x9c` `file_exists` |
| | `EngineException.kt`, `OpcodeTables.kt` | `OriginalCrash`; registrazioni nell'ordine del riferimento (oggetti, vita, viste) |
| `:tools-extractor` | test `PassReferenceTest` | Passate dei frame 3-10 dallo stato del riferimento |
| `:desktop` | test `GameWindowTest` | La schermata della finestra fino al punto in cui si ferma |

Test nuovi: `DisplayNodesTest`, `FilePatternTest`, `ObjectStatementsTest`, `ViewStatementsTest`, più `file_exists` in `IoStatementsTest` e `changeDirectory` in `LifeStatementsTest`. In tutto **135 test, tutti verdi**.

**Confronto con il riferimento** (registrazioni di 186 frame in `games/metal-mutant/reference/`, fuori da git):

| Blocco | Cosa | Risultato |
| --- | --- | --- |
| 6a | Passate dei frame 0-185 dallo stato del riferimento | 555 su 558 identiche; il frame 3 si fermava su `file_exists` |
| 6b | Passata del frame 3 | Supera `file_exists`, `create`, `load` e le istruzioni sugli oggetti; si fermava su `0xba` |
| 6c | Passate dei frame 0-185 | **558 su 558 identiche** su EGA, CGA e VGA, palette inviata compresa |
| 6c-6d | Frame 0-185 dal nostro avvio (`--compare-frames`) | **Identici** su EGA, CGA e VGA: memoria, registri, tick, memoria video |
| 6d | Schermate VGA dei frame 60, 120, 185 | Identiche pixel per pixel; la finestra si ferma al frame 186 su `tone_fade` |

Per confrontare (i percorsi vanno dati assoluti, perché `run` parte dalla cartella del modulo):

```
gradlew.bat :tools-extractor:run --args="--compare-pass C:/PERSONALE/open-mutant-rebirth/games/metal-mutant/gioco C:/PERSONALE/open-mutant-rebirth/games/metal-mutant/reference 186"
gradlew.bat :tools-extractor:run --args="--compare-frames C:/PERSONALE/open-mutant-rebirth/games/metal-mutant/gioco C:/PERSONALE/open-mutant-rebirth/games/metal-mutant/reference 186"
```

La prossima è la [sessione 7](16-sessione-7.md): il suono, il resto dell'introduzione e la tastiera.
