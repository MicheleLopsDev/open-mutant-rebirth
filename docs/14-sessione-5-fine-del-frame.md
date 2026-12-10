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
| `Palette`: un colore VGA di livello 7 è bianco pieno; l'attributo `0x420` è marrone | No |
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

*10 dicembre 2026, in pausa su richiesta del maintainer.* Tutto su `main`, nessun ramo a parte; il codice compila e i test passano.

Fatto (classi 1-4 della tabella):

- `EgaVideo.kt`: la memoria EGA e `pixelRange` (le regole degli intervalli del riferimento).
- `EgaRender.kt`: tutta la parte EGA/VGA di `render.js` (`follow`, bitmap, `edges`, cancellazione, copie, disegno di un nodo, puntatore del mouse).
- `CgaRender.kt`: tutta la parte CGA di `render.js` (blitter con maschera e opachi, allineati e spostati, specchiati, riempimento, copie).
- `Palette.kt`: palette EGA, VGA e CGA, `cgaPage`.

Da fare, in quest'ordine:

1. `FrameEnd.kt` da `frame_end.js` (tutto il file, a partire da `frame_end`), con la scelta tra `EgaRender` e `CgaRender` secondo cs:[0x422]; `ScriptVm.video`.
2. `Game.kt` da `game.js` (`tick`, `step`, `screen`).
3. `dump-reference.mjs` con le registrazioni delle fini dei frame, `FrameReference` e `--compare-frames`, `--screenshot`.
4. I test della tabella del punto 3.
5. `readFile`, `GameInstaller.installedFiles`, `GameScreen` e lo screenshot della finestra.
6. Build, test, sezione Implementazione, commit.

Nessuna di queste classi è ancora confrontata con il riferimento: lo diventa con il punto 3.
