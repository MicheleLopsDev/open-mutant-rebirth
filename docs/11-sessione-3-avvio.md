# Sessione 3: avvio completo fino alla prima passata

*Scritto il 10 dicembre 2026.* Seconda parte della fase 1 (memoria e avvio, vedi [Architettura](08-architettura.md#6-piano-a-fasi) e [Sessione 2](10-sessione-2-memoria.md#1-perché-la-fase-1-è-divisa-in-due-sessioni)). Si porta da `metal-mutant-web` l'avvio del motore: impostazione di DOS, BIOS e hardware, il campione di rumore, display, suono, timer, joystick e mouse, poi `MAIN.IO` caricato come livello e l'oggetto 0 creato. Alla fine la memoria deve essere identica, byte per byte, a quella del riferimento nel punto in cui l'originale sta per eseguire la prima passata degli script.

Il maintainer ha chiesto all'assistente di scrivere tutte le classi e di guardare il codice alla fine.

## 1. Perché, e quanto è grande

L'avvio (`boot.js`, funzione `boot(display)`) è il punto di partenza di tutto il resto: le istruzioni degli script (fase 2) lavorano sulla memoria che l'avvio prepara. Verificarlo prima, da solo, vuol dire che ogni differenza trovata dopo sta nelle istruzioni e non nell'avvio.

Lo studio delle funzioni che l'avvio chiama davvero dice che la sessione si può fare in una volta sola: non trascina né le istruzioni né il disegno né l'audio.

| File del riferimento | Righe in tutto | Righe che servono all'avvio |
| --- | --- | --- |
| `boot.js` | 737 | circa 450, quasi tutto |
| `ops_life.js` | 1286 | circa 520: DOS del caricatore, tabella delle classi, decompressione, conversione di grafica e suoni, caricamento del livello |
| `interrupts.js` | 371 | circa 200: gestore del timer, calibrazione, BIOS, tastiera |
| `ops_io.js` | 1346 | circa 150: contatore del timer, errore fatale, apertura, lettura e chiusura di un file, mouse |
| `ops_flow.js` | 478 | circa 40: stringhe terminate da zero, numero in decimale |
| `vm.js` | 410 | circa 60: registri, accesso alle variabili del motore, eccezioni |

Il pezzo più delicato è il caricamento del livello: `MAIN.IO` è compresso (bit reader e copie all'indietro) e la sua grafica viene convertita per il display scelto (2 bit per CGA, 4 piani per EGA e VGA). Un errore lì si vede subito nel confronto.

## 2. Classi

Tutte in `:engine-alis`, pacchetto `io.github.michelelopsdev.openmutantrebirth.engine`, salvo dove indicato. Regola: si porta solo quello che l'avvio chiama; dove un file del riferimento verrà portato tutto più avanti, il file Kotlin ha già il nome definitivo e per ora contiene solo queste funzioni.

| # | Classe o file | Da | Cosa fa | Difficoltà |
| --- | --- | --- | --- | --- |
| 1 | `EngineException.kt` (aggiunte) | `vm.js` | `ProgramExit` (il programma torna a DOS), `FatalError` (codice e testo di "Erreur"), `EngineHang` (l'originale aspetterebbe per sempre) | Facile |
| 2 | `ScriptVm` | `vm.js` (classe `VM`) | I registri dell'interprete (`es`, `bp`, `ds`, `si`, `dx`, `cx`, `bx`), l'accesso alle variabili del motore `cs:[x]` (`global8`, `global16`, `setGlobal8`, `setGlobal16`) e lo stato che il riferimento appende alla VM: contatore del timer, mouse, file aperti, uscita su console, macchina, file del gioco e cartella dei salvataggi, il DOS del caricatore | Facile |
| 3 | `FlowStatements` | `ops_flow.js` | `cstring` (byte fino allo zero), `latin1`, `formatNumber` (numero con segno in decimale, per i messaggi d'errore) | Facile |
| 4 | `IoStatements` | `ops_io.js` | `pitByte` (il contatore del timer, modello deterministico), `fatalError`, `openFileRoutine` (solo l'apertura semplice: le modalità di creazione arrivano con le istruzioni sui file), `dosOpen`, `dosRead`, `dosClose`, `closeFile`, `DosFile`, `Mouse`, `mouseRegisters`, `mouseSetPosition`, `waitSampleEnd` | Media |
| 5 | `Interrupts` | `interrupts.js` | Il gestore del timer a 50 Hz (contatore dei frame, canale più forte, avanzamento dei tre canali, puntatore del mouse, passaggio al BIOS), la calibrazione, `dispatchTimer`, `biosTimer`, `keyEvent`. Il lettore dei campioni sullo speaker resta fuori: all'avvio non suona nulla | Media |
| 6 | `LifeStatements` | `ops_life.js` | `Dos` e `LoaderFile` (i file letti dal caricatore, nomi senza distinzione di maiuscole), `farAdd`, tabella delle classi (`findClass`, `registerClass`), `initRecord`, lettura (`readFile`, `readPlain`, `loadBody`), decompressione (`decompress` con il suo lettore di bit), conversione della grafica (`convertGraphics`, `convertSprite`, `convertPlanar`) e dei suoni (`convertSounds`), livello (`initObjectTable`, `initDisplayPool`, `loadLevelBody`, `loadLevel`, `loadClass`), `STRING_BUFFERS` | Difficile |
| 7 | `Boot` | `boot.js` | L'avvio vero e proprio: opzioni della riga di comando, vettori di interrupt, cartella corrente, campione di rumore (`BLANCPC.IO`), controllo del paese, display (rilevamento, scelta senza menu, Hercules), canali del suono, calibrazione del timer, joystick, mouse, pulizia della pagina di lavoro, `MAIN.IO`, i tick del timer fino alla prima passata, i registri finali. `bootVm(display, files)` dà la VM pronta; `boot(display, files)` la memoria | Media |
| 8 | `dump-reference.mjs` (estensione) | `:tools-extractor` | Salva anche la memoria di `boot(display)` per i display 3 (EGA), 2 (CGA) e 5 (VGA), con i file del gioco, e i registri finali (`es`, `ds`, `si`, `bx`, `bp`) in un piccolo JSON | Facile |
| 9 | `BootReference` e `Main` (modifica) | `:tools-extractor` | Nuovo comando `--compare-boot <cartella del gioco> <cartella dei riferimenti>`: avvia il nostro motore per i tre display e confronta memoria e registri con il riferimento | Facile |

## 3. Cosa resta fuori

- **Le istruzioni degli script** (`ops_*.js` tranne le funzioni sopra), `script_pass` e lo scheduler: fase 2.
- **Il disegno** (`render.js`, `frame_end.js`, `ops_view.js`): l'avvio pulisce solo la pagina di lavoro, scrivendo zeri in memoria.
- **L'audio**: il lettore dei campioni sullo speaker (`sample_tick`) e l'avvio e l'arresto dei campioni. Se all'avvio un campione risultasse in riproduzione, il codice lancia `NotPortedYet` invece di fare finta di niente.
- **Il menu del display**: come nel riferimento non si mostra; il display si sceglie direttamente.
- **Le modalità di creazione dei file** (`0x200`, `0x400`, `0x800` di `open_file_routine`), la ricerca con i caratteri jolly e la scrittura: arrivano con le istruzioni sui file. All'avvio si apre solo `BLANCPC.IO` in lettura.

## 4. Differenze volute rispetto al riferimento

- **Niente stato globale**: nel riferimento la cartella del gioco (`files.store`) e il DOS del caricatore (`LIFE.DOS`) sono variabili globali. Qui stanno dentro `ScriptVm`, che riceve i `GameFiles` del gioco: due VM non si disturbano e i test sono indipendenti. Per questo `DosEnvironment` continua a non toccare la cartella corrente: un `Dos` nuovo parte già dalla radice.
- **La cartella dei salvataggi** è una copia dei file del gioco fatta al primo uso, come `save_dir()`; il gioco installato non si scrive mai.
- **`Machine`** resta quella della sessione 2; un display che il menu non può scegliere dà `IllegalArgumentException` (il `ValueError` del riferimento).

## 5. Test

| Test | File del gioco o riferimento? |
| --- | --- |
| `FlowStatements`: `formatNumber` scrive 0, 1234 e -5 come l'originale | No |
| `FlowStatements`: `cstring` si ferma allo zero | No |
| `IoStatements`: `pitByte` scende di `0x137` a ogni lettura | No |
| `Interrupts`: `keyEvent` segna il tasto premuto e lo traduce con la tabella | No |
| `Interrupts`: `biosTimer` riparte da zero dopo 24 ore e alza il flag di mezzanotte | No |
| `Interrupts`: il gestore del timer conta i frame e si ferma a `0xff` | No |
| `LifeStatements`: `Dos` trova i file senza distinzione di maiuscole e dà `null` se mancano | No |
| `LifeStatements`: `farAdd` normalizza segmento e offset come il motore | No |
| `Boot`: `menuKey` rifiuta un display che il menu non può dare | No |
| `Boot`: senza `MAIN.IO` l'avvio finisce con l'errore fatale 1 | No |
| Avvio EGA, CGA e VGA: memoria e registri identici al riferimento | Sì: `omr.game.dir` e `omr.reference.dir` in `local.properties`; se mancano, il test non fa nulla |

## 6. Punti di attenzione

- **Interi**: come nella sessione 2, maschere `and 0xFF` e `and 0xFFFF` copiate tutte dal riferimento; `s16` dove il riferimento confronta con segno.
- **Copie di memoria**: `Uint8Array.set` e `copyWithin` diventano `copyInto` su `ByteArray`.
- **Decompressione**: il lettore di bit ricarica il buffer a blocchi di `0x1f40` byte senza azzerarlo; va riprodotto così, anche dove sembra un errore.
- **Tick del timer**: il numero di interrupt dipende dal display (34 con la CGA, 35 altrimenti) ed entra nella memoria tramite il contatore del BIOS.

## 7. Verifica

1. `node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco` scrive le immagini del riferimento.
2. `--compare-boot games/metal-mutant/gioco games/metal-mutant/reference` e il test di confronto devono dire "identica" per i tre display.
3. Build completa con tutti i test verdi; `:app:assembleDebug` e `:desktop:run` funzionano ancora.

## Implementazione

*10 dicembre 2026.* Scritta tutta dall'assistente, come chiesto dal maintainer. Ogni file portato dice in cima da quale file di `metal-mutant-web` viene.

| Modulo | File |
| --- | --- |
| `:engine-alis` | `EngineException.kt` (più `ProgramExit`, `FatalError`, `EngineHang`), `ScriptVm.kt`, `FlowStatements.kt`, `IoStatements.kt` (con `DosFile` e `Mouse`), `Interrupts.kt`, `LifeStatements.kt` (con `Dos`, `LoaderFile`, `BitReader`), `Boot.kt`; test `FlowStatementsTest`, `IoStatementsTest`, `InterruptsTest`, `LifeStatementsTest`, `BootTest` |
| `:tools-extractor` | `BootReference.kt` (con `BootRegisters`), `Main.kt` con `--compare-boot`, `reference/dump-reference.mjs` esteso; test `BootReferenceTest`; il test riceve anche `omr.game.dir` da `local.properties` |

Scelte nel porting:

- Le classi seguono i file del riferimento e hanno già il nome definitivo; per ora contengono solo quello che l'avvio chiama. Dove il riferimento ha più strade e l'avvio ne usa una sola (modalità di creazione dei file, campione in riproduzione, lettore dei campioni sul timer), le altre lanciano `NotPortedYet` con l'indirizzo della routine.
- `ScriptVm` riceve i `GameFiles` e tiene il DOS del caricatore e la cartella dei salvataggi (copia fatta al primo uso): niente stato globale.
- `formatNumber` e `fatalError` sono portati anche se all'avvio servono solo in caso di errore: il messaggio "Erreur1 :open" è lo stesso dell'originale.
- `dump-reference.mjs` monta una cartella nuova per ogni display, come la nostra VM che riceve i suoi file.

Test: 85 in tutto il progetto (22 nuovi in questa sessione), tutti verdi. `:app:assembleDebug` e `:desktop:run` funzionano ancora.

**Confronto con il riferimento**: alla prima passata degli script la memoria (2 MB) e i registri `es`, `ds`, `si`, `bx`, `bp` sono **identici byte per byte** a quelli di `metal-mutant-web` per EGA, CGA e VGA, al primo tentativo. Lo dicono sia `--compare-boot` sia il test `l'avvio EGA, CGA e VGA è identico al riferimento`.

Per rigenerare i riferimenti e confrontare (dalla cartella del progetto, con `metal-mutant-web` clonato in `C:\PERSONALE`):

```
node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco
gradlew.bat :tools-extractor:run --args="--compare-boot games/metal-mutant/gioco games/metal-mutant/reference"
```

Con la fase 1 conclusa, la prossima è la fase 2: l'interprete degli script e le istruzioni, verificati passata per passata con il riferimento.
