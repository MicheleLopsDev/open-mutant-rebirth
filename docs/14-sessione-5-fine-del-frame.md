# Sessione 5: fine del frame, disegno e ciclo del gioco

*Scritto il 10 dicembre 2026.* Seconda sessione della fase 2 (vedi [Fase 2](12-fase-2-interprete.md#4-divisione-in-sessioni)). Si porta la fine del frame, che aggiorna i nodi di visualizzazione e ridisegna lo schermo, con le routine di disegno EGA/VGA e CGA, e il ciclo del gioco (passata, attesa del timer, fine del frame). Alla fine i frame 0, 1 e 2 devono girare **dal nostro avvio, senza ripartire dallo stato del riferimento**, con memoria, registri e memoria video EGA identici al riferimento, per EGA, CGA e VGA.

Come nella sessione 4, scrive tutto l'assistente; il maintainer guarda il codice alla fine.

## 1. Classi

| # | Classe o file | Modulo | Da | Cosa fa | Difficoltà |
| --- | --- | --- | --- | --- | --- |
| 1 | `EgaVideo` | `:engine-alis` | `render.js` (`EGAVideo`) | I 64 KB della memoria EGA come un indice di colore per pixel; le tre pagine (mostrata `0`, di lavoro `0x2000`, di sfondo `0x4000`) | Facile |
| 2 | `EgaRender` | `:engine-alis` | `render.js` (parte EGA) | `follow` (puntatori a 32 bit relativi), lettura delle bitmap convertite, `edges`, cancellazione, copia sullo schermo con lo XOR `0x0d`, copia dalla pagina di sfondo, disegno di un nodo (riempimento, bitmap opache e con maschera, specchiate), puntatore del mouse | Difficile |
| 3 | `CgaRender` | `:engine-alis` | `render.js` (parte CGA) | Le stesse routine sul percorso CGA, che scrive nella memoria normale: tutte le varianti del blitter con spostamento di 0-3 pixel, specchiate e no, e il riempimento | Difficile |
| 4 | `Palette` | `:engine-alis` | `render.js` (palette, `cga_page`, `cga_rgb`) | I 16 colori mostrati: attributi EGA, DAC VGA, palette CGA; la pagina CGA come indici di colore | Facile |
| 5 | `FrameEnd` | `:engine-alis` | `frame_end.js` | La fine del frame `0x2d12`: viste, spostamento della telecamera, nodi nuovi, cambiati e rimossi, gruppi, inserimento per profondità, rettangoli da ridisegnare, proiezione prospettica, ridisegno con la pagina di sfondo | Difficile |
| 6 | `Game` | `:engine-alis` | `game.js` | `tick` (un tick del timer a 50 Hz), `step` (un frame), `screen` (indici di colore e palette dell'immagine mostrata) | Facile |
| 7 | `ScriptVm` (aggiunta) | `:engine-alis` | `frame_end.js` | `video`: la memoria EGA, creata alla prima fine del frame se il percorso è EGA/VGA | Facile |
| 8 | `readFile`, `GameInstaller.installedFiles` | `:content-pack` | — | Rilegge il gioco installato nella cartella dei dati | Facile |
| 9 | `GameScreen` | `:shared-ui` | — | Se il gioco è installato, lo avvia (VGA) e mostra lo schermo a pixel nitidi e scala intera; si ferma, con un messaggio, alla prima istruzione non ancora portata | Facile |
| 10 | `dump-reference.mjs` (estensione) | `:tools-extractor` | — | Per ogni display e frame: memoria e memoria video prima e dopo la fine del frame (gzip), più i tick del frame | Facile |
| 11 | `FrameReference` e `Main` (modifica) | `:tools-extractor` | — | `--compare-frames <gioco> <riferimenti> <frame>`: fine del frame dallo stato del riferimento, poi i frame dal nostro avvio con `Game.step`; `--screenshot <gioco> <display> <frame> <png>`: l'immagine dopo i frame chiesti | Facile |

## 2. Cosa resta fuori

- `render()` del riferimento, che compone lo schermo dalla sola memoria senza la fine del frame: serve a un interprete che non ha la fine del frame, noi l'abbiamo.
- `EGAVideo.from_planes` e `planes`: servono solo a confrontare con un emulatore DOS.
- I tasti (`Game.key`, `type_text`) e il campionatore del PC speaker nel tick: sessione 7, con il resto dell'I/O.
- L'opzione del riferimento "senza pixel" (`video = false`).

## 3. Test

| Test | File del gioco o riferimento? |
| --- | --- |
| `EgaRender`: `follow` aggiunge il puntatore a 32 bit e normalizza l'offset | No |
| `EgaRender`: un riempimento colora solo i pixel tra le maschere dei bordi | No |
| `EgaRender`: la copia sullo schermo applica lo XOR `0x0d` su EGA e nessuno su VGA | No |
| `CgaRender`: l'indirizzo di un pixel alterna le righe pari e dispari a `0x2000` | No |
| `Palette`: un colore VGA di livello 7 vale 56/63 nel DAC (227, non il bianco pieno: corretto nel blocco 5b); l'attributo `0x420` è marrone | No |
| `FrameEnd`: l'inserimento ordina per profondità, poi priorità e posto | No |
| Fine del frame 0, 1 e 2 dallo stato del riferimento, memoria e memoria video identiche | Sì |
| Frame 0, 1 e 2 dal nostro avvio con `Game.step`, memoria, registri, tick e memoria video identici | Sì |

## 4. Punti di attenzione

- Le pagine EGA si leggono e scrivono girando dentro i 64 KB (`and 0xFFFF`), come la memoria video vera.
- Le regole del riferimento sugli intervalli di pixel (estremi oltre la fine accorciati, inizio negativo contato dalla fine) vengono da Python e decidono cosa succede ai bordi: vanno riprodotte con `_slice`.
- Le divisioni della proiezione e dell'aggancio orizzontale lanciano un errore di divisione se il quoziente non sta in 16 bit, come l'originale.
- Su CGA la pagina mostrata è nella memoria a `B800:0000`: il confronto della memoria la copre già.

## 5. Verifica

1. `node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco 3` registra anche le fini dei frame.
2. `--compare-frames games/metal-mutant/gioco games/metal-mutant/reference 3` e il test di confronto devono dire "identico" per ogni frame e display.
3. La finestra per PC mostra l'immagine del gioco installato; uno screenshot in `build/screenshot-sessione-5.png` (non versionato).
4. Build completa con tutti i test verdi; `:app:assembleDebug` e `:desktop:run` funzionano.

## Stato del lavoro

**Sessione conclusa l'11 dicembre 2026.** Su richiesta del maintainer il resto della sessione è diviso in **blocchi brevi**: ognuno ha un solo obiettivo e un punto di controllo; alla fine di un blocco l'assistente si ferma, manda un resoconto breve e aspetta. Tutto su `main`, nessun ramo a parte.

Fatto prima della divisione (classi 1-4 della tabella):

- `EgaVideo.kt`: la memoria EGA e `pixelRange` (le regole degli intervalli del riferimento).
- `EgaRender.kt`: tutta la parte EGA/VGA di `render.js` (`follow`, bitmap, `edges`, cancellazione, copie, disegno di un nodo, puntatore del mouse).
- `CgaRender.kt`: tutta la parte CGA di `render.js` (blitter con maschera e opachi, allineati e spostati, specchiati, riempimento, copie).
- `Palette.kt`: palette EGA, VGA e CGA, `cgaPage`.

Blocchi:

| Blocco | Obiettivo | Punto di controllo | Stato |
| --- | --- | --- | --- |
| 5a | `FrameEnd.kt` da `frame_end.js`, con la scelta tra `EgaRender` e `CgaRender` e `ScriptVm.video`; registrazione delle fini dei frame in `dump-reference.mjs` | La memoria e la memoria video dopo la fine dei frame 0-2, partendo dallo stato del riferimento, sono identiche al riferimento (EGA, CGA, VGA) | Fatto |
| 5b | `Game.kt` (ciclo del gioco a 50 Hz, `tick`, `step`, `screen`) e `--compare-frames`; i test di `EgaRender`, `CgaRender` e `Palette` della tabella del punto 3 | I frame 0-2 completi dal nostro avvio sono identici, memoria video compresa | Fatto |
| 5c | Il framebuffer nella finestra per PC, pixel nitidi e scala intera (`readFile`, `GameInstaller.installedFiles`, `GameScreen`, `--screenshot`) | Screenshot del primo frame | Fatto |
| 5d | Build completa, sezione Implementazione, commit | Il maintainer dà l'ok per la push | Fatto (push dei blocchi 5a-5c già fatta l'11 dicembre con l'ok del maintainer) |

### Blocco 5a, fatto

- `FrameEnd.kt`: tutto `frame_end.js`; la scelta tra `EgaRender` e `CgaRender` segue cs:[0x422]. `ScriptVm.video` è la memoria EGA, creata alla prima fine del frame sul percorso EGA/VGA.
- `dump-reference.mjs` registra per ogni display e frame `end-<display>-<frame>-before/after.bin.gz` (memoria), `end-<display>-<frame>.json` (registri e tick del frame) e, per EGA e VGA, `end-<display>-<frame>-video-before/after.bin.gz` (memoria video, un indice di colore per pixel; prima del frame 0 non c'è ancora).
- `FrameReference` e `--compare-frame-end <gioco> <riferimenti> <frame>`: la fine del frame dallo stato del riferimento, confrontata con memoria e memoria video del riferimento.
- Test: `FrameEndTest` (ordine di inserimento, `shift32`, `divide32`) e `FrameReferenceTest` (frame 0-2).

Punto di controllo: identico per i frame 0, 1 e 2 su EGA, CGA e VGA. Nei frame 0-2 però la fine del frame scrive pochissimo (10-11 byte, nessun pixel): il gioco comincia a disegnare dal frame 3. Per questo il confronto è stato fatto anche sui frame 0-99, con registrazioni fuori dal repository, ed è identico per tutti e tre i display.

### Blocco 5b, fatto

- `Game.kt` da `game.js`: `tick` (il gestore del timer 0x70e1 e, se passa l'interrupt, il tick del BIOS), `step` (passata, attesa di cs:[0x512] tick, fine del frame) e `screen` (indici di colore e 16 colori della pagina mostrata). Con un campione sullo speaker il vettore del timer punta al lettore dei campioni: per ora `tick` si ferma con `NotPortedYet`, arriva con l'audio.
- `FrameReference.compareFrames` e `--compare-frames <gioco> <riferimenti> <frame>`: i frame dal nostro avvio con `Game.step`, e dopo ognuno memoria, registri, tick del frame e memoria video confrontati con il riferimento. Se il gioco arriva a un'istruzione non ancora portata, il confronto dice fino a quale frame è identico.
- Test: `GameTest` (tick, vettore del timer altrove, grandezza dello schermo), `RenderTest` (i test di `EgaRender`, `CgaRender` e `Palette` della tabella del punto 3) e il confronto dei frame 0-2 dal nostro avvio in `FrameReferenceTest`.

Punto di controllo: i frame 0, 1 e 2 dal nostro avvio sono identici al riferimento su EGA, CGA e VGA, memoria video compresa. Oltre non si può ancora andare: la passata del frame 3 usa `file_exists` (0x5cef), che arriva nella sessione 6; il frame 3 è proprio il primo in cui il gioco disegna. La fine del frame da sola resta verificata sui frame 0-99 (blocco 5a).

Nella tabella dei test, il colore VGA di livello 7 non è il bianco pieno, come c'era scritto, ma 56/63 nel DAC (227): così fanno il riferimento e il nostro codice.

### Blocco 5c, fatto

- `:content-pack`: `readFile` e `GameInstaller.installedFiles`, che rilegge il gioco installato.
- `:engine-alis`: `Screen.argb`, i pixel dello schermo come colori 0xAARRGGBB.
- `:shared-ui`: `GameScreen` avvia il gioco installato (VGA), fa girare i frame al ritmo del timer e mostra lo schermo; alla prima istruzione non ancora portata si ferma sull'ultima immagine con un messaggio in basso. `PixelPerfect` disegna l'immagine alla scala intera più grande che ci sta, al centro, senza filtri. `imageBitmapOf` (poche righe per PC e per Android) trasforma i colori in una bitmap. `App` mostra `GameScreen` quando il gioco è installato.
- `:tools-extractor`: `--screenshot <gioco> <display> <frame> <png>` (lo schermo dopo i frame dal nostro avvio) e `--reference-screenshot <gioco> <riferimenti> <display> <frame> <png>` (lo schermo del riferimento dopo la fine di un frame), PNG ingranditi 3 volte.
- `:desktop`: `GameWindowTest` fa le schermate della finestra con il test di Compose e controlla che ogni pixel del gioco diventi un quadrato 3 x 3 dello stesso colore.

Punto di controllo, schermate in `build/` (non versionate):

- `screenshot-sessione-5.png`: la finestra con il gioco installato. È nera, come deve: nei frame 0-2 il gioco non disegna ancora; in basso il messaggio "Fermo al frame 3", per `file_exists` (sessione 6).
- `screenshot-sessione-5-frame-99.png`: la finestra con il frame 99 del riferimento, il logo Silmarils a scala 3 e pixel nitidi.
- `riferimento-<display>-99.png` per EGA, CGA e VGA: il logo con i colori di ogni scheda. Confrontati con lo schermo di metal-mutant-web dopo 100 frame: identici pixel per pixel su tutti e tre.

## Implementazione

*11 dicembre 2026.* Scritta tutta dall'assistente, in quattro blocchi brevi (5a-5d). Ogni file portato dice in cima da quale file di `metal-mutant-web` viene.

| Modulo | File | Cosa fa |
| --- | --- | --- |
| `:engine-alis` | `EgaVideo.kt` | I 64 KB della memoria EGA, un indice di colore per pixel, con le tre pagine |
| | `EgaRender.kt` | Disegno EGA/VGA: cancellazione, copie (con lo XOR `0x0d` su EGA), disegno di un nodo, puntatore del mouse |
| | `CgaRender.kt` | Le stesse routine sul percorso CGA, nella memoria normale |
| | `Palette.kt` | I 16 colori mostrati da EGA, VGA e CGA; la pagina CGA come indici di colore |
| | `FrameEnd.kt` | La fine del frame `0x2d12`: viste, telecamera, nodi nuovi, cambiati e rimossi, proiezione, ridisegno |
| | `Game.kt` (con `Screen`) | Il ciclo del gioco: `tick` a 50 Hz, `step` (un frame), `screen` (l'immagine mostrata) |
| | `ScriptVm.kt` | `video`: la memoria EGA, creata alla prima fine del frame |
| `:content-pack` | `FileStorage` (`readFile`), `GameInstaller.installedFiles` | Rilegge il gioco installato |
| `:shared-ui` | `GameScreen.kt`, `PixelImage` (PC e Android), `App.kt` | Avvia il gioco installato (VGA) e mostra lo schermo a scala intera e pixel nitidi; si ferma con un messaggio alla prima istruzione non portata |
| `:tools-extractor` | `FrameReference.kt`, `Screenshot.kt`, `Main.kt`, `reference/dump-reference.mjs` | Registrazioni delle fini dei frame; `--compare-frame-end`, `--compare-frames`, `--screenshot`, `--reference-screenshot`; `--compare-pass` ora va avanti anche dopo una passata che si ferma su un'istruzione non portata |
| `:desktop` | test `GameWindowTest` | Le schermate della finestra con il test di Compose |

Test nuovi: `FrameEndTest`, `RenderTest`, `GameTest`, `FrameReferenceTest`, `GameWindowTest` e due in `GameInstallerTest`. In tutto il progetto **119 test, tutti verdi**; i confronti con il riferimento hanno girato sui file veri. `gradlew build` e `:app:assembleDebug` passano; `:desktop:run` apre la finestra con il gioco installato, che si ferma al frame 3 con il messaggio previsto.

**Confronto con il riferimento**:

| Blocco | Cosa | Risultato |
| --- | --- | --- |
| 5a | Fine del frame dallo stato del riferimento, frame 0-99 | Memoria e memoria video identiche su EGA, CGA e VGA |
| 5b | Frame completi dal nostro avvio con `Game.step` | Frame 0-2 identici (memoria, registri, tick, memoria video); il frame 3 usa `file_exists` (sessione 6) |
| 5c | Lo schermo del frame 99 (logo Silmarils) | Identico pixel per pixel allo schermo di `metal-mutant-web` su EGA, CGA e VGA |

Per rigenerare le registrazioni e confrontare:

```
node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference games/metal-mutant/gioco 3
gradlew.bat :tools-extractor:run --args="--compare-frame-end games/metal-mutant/gioco games/metal-mutant/reference 3"
gradlew.bat :tools-extractor:run --args="--compare-frames games/metal-mutant/gioco games/metal-mutant/reference 3"
```

La prossima è la [sessione 6](15-sessione-6.md): le istruzioni che l'introduzione usa fino al frame 185.
