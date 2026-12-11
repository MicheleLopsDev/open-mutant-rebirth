# Sessione 7: suono, file e tastiera

*Scritto l'11 dicembre 2026. È solo il piano: il codice si scrive dopo il via del maintainer.* Quarta sessione della fase 2 (vedi [Fase 2](12-fase-2-interprete.md#4-divisione-in-sessioni)). La sessione 6 si ferma al frame 186, il primo che usa l'audio (`tone_fade`, `0x6d`). Questa sessione porta il resto dell'introduzione senza tasti e poi la tastiera, per arrivare a una partita breve con i tasti.

Come la sessione 6, è divisa in **blocchi brevi**: un obiettivo e un punto di controllo per blocco. Alla fine di ogni blocco l'assistente si ferma, manda un resoconto breve e aspetta il via.

## 1. Cosa serve davvero

Ho misurato con il riferimento (VGA, senza tasti) quali istruzioni esegue l'introduzione nei primi 6000 frame e le ho confrontate con le tabelle del nostro motore. Mancano solo queste; dopo il frame 1076 non ne compare nessuna nuova (l'introduzione probabilmente aspetta un tasto).

| Primo frame | Codice | Gestore nel riferimento | File |
| --- | --- | --- | --- |
| 186 | `0x6d` | `tone_fade` | `ops_io.js` |
| 516 | `0x3f` | `deactivate_self` | `ops_objects.js` |
| 517 | `0xde` | `destroy_now` | `ops_life.js` |
| 517 | `0x3d` | `unload` | `ops_life.js` |
| 532 | `0x4d` | `_position(true)` | `ops_objects.js` |
| 535 | `0x9d` | `_play_sound(false)` | `ops_io.js` |
| 643 | `0xa1` | `stop_sample` | `ops_io.js` |
| 970 | `0x96` | `music_stop` | `ops_io.js` |
| 1070 | `0x61` | `send` (un messaggio a un altro oggetto) | `ops_objects.js` |
| 1070 | `0x32` | `_interrupt_call(3)` | `ops_objects.js` |
| 1071 | `0x34` | `set_48d` | `ops_objects.js` |
| 1073 | `0x70`, `0x74`, `0x77`, `0x71` | `open_file`, `read_word`, `read_block`, `close_file` | `ops_io.js` |
| 1076 | `0xd8` | `_two_values` | `ops_io.js` |

Il primo suono arriva al frame 186. In più, negli interrupt manca il lettore dei campioni sullo speaker (`sample_tick`, 0x8b4e), che oggi ferma il gioco con `NotPortedYet`. Per la tastiera mancano `bios_keyboard` di `interrupts.js` e, in `game.js`, `key`, i tasti battuti per le istruzioni di testo e `parse_keys` (tasti dati per frame, come `"FRAME:SCANCODE:DURATA,..."`).

Sentire davvero il suono (`audio.js`: lo speaker e il filtro che producono i campioni PCM) è un lavoro a sé, legato alla piattaforma: lo propongo come ultimo blocco, che il maintainer può spostare in una sessione propria.

## 2. Registrazioni

Le registrazioni di 186 frame occupano 87 MB; per 1100 frame sarebbero circa 500 MB. Per questo il primo blocco allarga `dump-reference.mjs` con un **frame di partenza**: si registra solo l'intervallo che il blocco controlla (per esempio 186-520), sempre fuori da git. Il confronto dal nostro avvio (`--compare-frames`) usa le registrazioni delle fini dei frame, che sono più piccole.

Lo stato fuori dalla memoria cresce: oltre a palette e memoria video si confronta anche il **registro dei suoni** (`sound_log` del riferimento: ogni suono che parte o si ferma).

## 3. Blocchi

| Blocco | Obiettivo | Classi | Punto di controllo |
| --- | --- | --- | --- |
| 7a | Il primo suono: `0x6d` `tone_fade`, il registro dei suoni e `sample_tick`; registrazioni da un frame di partenza | `IoStatements`, `Interrupts`, `ScriptVm` (registro), `dump-reference.mjs` | Dallo stato del riferimento, le passate dei frame 186-515 identiche su EGA, CGA e VGA, registro dei suoni compreso |
| 7b | Fine della vita degli oggetti e suoni: `0x3f`, `0xde`, `0x3d`, `0x4d`, `0x9d`, `0xa1`, `0x96` | `ObjectStatements`, `LifeStatements`, `IoStatements` | Passate dei frame 516-1069 identiche sui tre display |
| 7c | Messaggi e file: `0x61` `send`, `0x32`, `0x34`, `0x70`, `0x74`, `0x77`, `0x71`, `0xd8` | `ObjectStatements`, `IoStatements` | Passate dei frame 1070-1500 identiche; poi `--compare-frames` dal nostro avvio fino al frame 1500, memoria video e registro dei suoni compresi |
| 7d | La tastiera: `bios_keyboard`, `Game.key`, tasti battuti, `parse_keys`; le istruzioni nuove che servono con i tasti, misurate all'inizio del blocco | `Interrupts`, `Game`, `tools-extractor` (`--keys`) | Una partita breve con gli stessi tasti dati per frame: frame identici al riferimento sui tre display |
| 7e | Sentire il suono: porting di `audio.js` (speaker, filtro) e riproduzione sul PC | `Speaker`, `SpeakerSound`, `:desktop` | I campioni PCM di un tratto dell'introduzione uguali a quelli del riferimento (entro l'arrotondamento); si sente il suono nella finestra |
| 7f | Chiusura | Nessuna classe nuova | Tastiera nella finestra del PC, build completa, sezione Implementazione, ok del maintainer per la push |

Rispetto alla [Fase 2](12-fase-2-interprete.md#4-divisione-in-sessioni), che parlava di 300 frame, il traguardo senza tasti si allunga a circa 1500 frame: costa poche istruzioni in più e arriva fino al punto in cui l'introduzione aspetta il giocatore.

## 4. Punti di attenzione

- `tone_fade`, `_play_sound` e gli interrupt del timer lavorano insieme: un errore nel lettore dei campioni si vede solo qualche frame dopo, nei tick. Per questo il registro dei suoni si confronta a ogni passata.
- `unload` e `destroy_now` liberano memoria della classe e degli oggetti: la memoria si confronta tutta, quindi un errore si vede subito.
- `open_file` e `read_block` leggono i file del gioco dallo script: stessa cartella del caricatore, senza scrivere nulla (come `file_exists`).
- Il mouse resta fuori: l'introduzione non lo usa. Arriverà con la partita, quando serve.
- L'audio sul PC e su Android è una delle decisioni aperte (`AudioTrack` o Oboe): il blocco 7e tocca solo il PC.

## Stato del lavoro

| Blocco | Stato |
| --- | --- |
| 7a | Fatto, 11 dicembre 2026 |
| 7b | Fatto, 11 dicembre 2026 |
| 7c | Fatto, 11 dicembre 2026 |
| 7d | Fatto, 11 dicembre 2026 |
| 7e | Fatto, 11 dicembre 2026 |
| 7f | Fatto, 11 dicembre 2026 |

### Blocco 7a, fatto

- `Sound.kt` (nuovo, da `ops_io.js`): blocchi dei suoni, i tre canali dei toni, i campioni sullo speaker e sulla scheda, e le istruzioni dei toni e della musica (`0x6b`-`0x6e`, `0x95`-`0x98`, `0x9d`, `0x9e`, `0xa1`, `0xac`). Ogni suono che parte o si ferma va nel registro `vm.soundLog` (`SoundEvent`). Il lettore copiato nel campione non ha il codice, come nel riferimento senza l'immagine del programma: si scrivono solo i campi che servono.
- `Interrupts.sampleTick` (il lettore dei campioni a ogni interrupt) e `Game.tick`, che lo fa girare finché passa al gestore del gioco; `IoStatements.waitSampleEnd` ferma il campione; `cpuSpeed` passa da `Expressions` a `IoStatements`.
- `dump-reference.mjs`: un **primo frame** (si registrano solo i frame da quello in poi) e i **suoni** di ogni passata e di ogni frame nei JSON, uno per riga di testo. `--compare-pass` accetta il primo frame; `--compare-frames` confronta anche i suoni e salta i frame senza registrazione.
- Test: `SoundTest` (tono sul primo canale e nel registro, durata 0, dati in esadecimale, lettore che ruota lo schema, lettore che si ferma), in `GameTest` il tick con il lettore, in `PassReferenceTest` le passate dei frame 186-190.

Punto di controllo: dallo stato del riferimento, **le passate dei frame 186-515 sono identiche** su EGA, CGA e VGA, suoni compresi; si ferma il frame 516 su `0x3f` (blocco 7b). In più, **i frame 0-515 dal nostro avvio sono identici** al riferimento, memoria video e suoni compresi. Registrazioni dei frame 186-519: 151 MB, sempre in `games/metal-mutant/reference/`.

### Blocchi 7b e 7c, fatti

Li ho scritti di seguito, perché le registrazioni dei frame 520-1500 (1,2 GB in tutto nella cartella, fuori da git) servivano a tutti e due.

- `LifeStatements`: `destroyObject` (0x6ee4) con `removeObjectNodes`, le istruzioni `0x41` (distrugge), `0xde` (distrugge subito), `0x44` (si distrugge), `0x3d` (`unload`, con `unloadClass` e `moveParagraphs`); `findClass` restituisce anche la voce che segue (`LoadedClass`).
- `ObjectStatements`: `0x3f` (si spegne), `0x4c` e `0x4d` (posizione), `0x30`-`0x32` (chiamata che interrompe) e `0x33` (ritorno), `0x34`, `0x61` (`send`, i messaggi).
- `IoStatements`: `0x70` (apre un file), `0x71` (chiude), `0x74` (legge una parola), `0x77` (legge un blocco), `0x7a`, `0x7b`, `0xbd`, `0xd8` (due valori). Le modalità di apertura che creano un file restano per il salvataggio.
- Nel confronto delle passate lo stato dei tasti Shift, Ctrl e Alt della VM si prende dal byte del BIOS, come fa `Game`: senza, la passata del frame 1076 leggeva un valore diverso.
- Test: posizione e spegnimento in `ObjectStatementsTest`, `moveParagraphs` in `LifeStatementsTest`, `swap16`, due valori e lettura di un blocco in `IoStatementsTest`, in `PassReferenceTest` le passate 516-520 e 1070-1076.

Punto di controllo: dallo stato del riferimento **le passate dei frame 516-1500 sono identiche** su EGA, CGA e VGA; **dal nostro avvio i frame 0-1500 sono identici** al riferimento, memoria video e suoni compresi (43 secondi per i tre display).

### Blocco 7d, fino al primo controllo

Il maintainer ha chiesto di fermarsi e controllare prima della push; il blocco riprende da qui.

- Tastiera: `Interrupts.biosKeyboard` (il byte dei tasti speciali 0040:0017), `Game.key`, `Game.pressKeys` e `parseKeys` (formato `FRAME:SCANCODE:DURATA,...` di `parse_keys`). `--compare-frames` e `--screenshot` accettano i tasti come ultimo argomento; `dump-reference.mjs` come settimo.
- `Search` (nuovo, da `ops_search.js`): collisioni tra scatole, ricerche per distanza, maschera, classe, tipo, tutti gli oggetti, spostamento di una forma.
- `ObjectStatements`: il resto di `ops_objects.js` (lista dei risultati, direzioni e velocità, specchio, campi semplici). `LifeStatements`: `0x3c` (crea nel punto caldo). `ViewStatements`: il resto di `ops_view.js` (nascondi vista, assi, prospettiva, pagina di sfondo, testo nei modi 1 e 2, posizione del testo, una voce della palette).
- Il test della finestra del PC non aspetta più un'istruzione mancante: dopo 30 secondi il gioco gira ancora e salva `build/screenshot-sessione-7.png`.
- Test: `KeysTest`, velocità e specchio in `ObjectStatementsTest`.

Punto di controllo: con i tasti `1100:0x1c:3,1200:0x1c:3,1300:0x4d:150,1500:0x2a:5,1550:0x48:20,1600:0x4b:100,1750:0x4d:200` (Invio due volte per entrare nel gioco, poi destra, Shift, su, sinistra, destra) **i frame 0-2000 dal nostro avvio sono identici** al riferimento su EGA, CGA e VGA, memoria video e suoni compresi (registrazione dei frame 1100-2000 in `games/metal-mutant/reference-keys`, fuori da git). Senza tasti i frame 0-1500 restano identici.

### Blocco 7d, chiusura

- Partita lunga: con i tasti `1100:0x1c:3,1200:0x1c:3,1300:0x4d:400,1750:0x39:5,1800:0x48:20,1850:0x4d:300,2200:0x1d:5,2250:0x38:5,2300:0x4d:500,2850:0x48:10,2900:0x4b:200,3150:0x50:30,3200:0x4d:600,3850:0x39:5,3900:0x02:3,3950:0x03:3,4000:0x04:3,4050:0x4d:600` il personaggio entra nel gioco, cammina, spara e salta, muore contro il mostro tra i frame 2000 e 2500 e il gioco torna al menu. Misurata nel riferimento fino al frame 4699: **non manca nessuna istruzione né espressione**.
- Esc (scancode 0x01) al frame 4700 fa girare il riferimento senza fine dentro una passata: l'originale lì aspetta un tasto in un ciclo, che con i frame dati uno alla volta non arriva mai. Va guardato quando la tastiera arriva nella finestra del PC (7f).
- Test: `SearchTest` (collisione trovata, oggetto lontano, maschera senza bit in comune).

Punto di controllo: registrazione dei frame 1950-2500 (la morte) e 4000-4600 (il menu) in `games/metal-mutant/reference-long`, fuori da git; **dal nostro avvio i frame 0-4600 sono identici** al riferimento su EGA, CGA e VGA nei frame registrati, memoria video e suoni compresi. La memoria identica al frame 4000 dice anche che i frame non registrati in mezzo hanno fatto la stessa cosa.

### Blocco 7e, fatto

La via semplice c'era: `javax.sound.sampled` della libreria standard, nessuna libreria nuova.

- `SpeakerSound.kt` (nuovo, da `audio.js`): `Speaker` (il canale 2 del timer e i bit della porta 0x61, trasformati in tratti della linea), `integrate`, `SpeakerSound` (guarda gli interrupt del timer, rifà le scritture nelle porte, produce campioni a 44100 Hz con il filtro passa-alto a 10 Hz). Stessi calcoli in virgola mobile del riferimento.
- `Game.observer` (`TimerObserver`): vede ogni interrupt del timer prima e dopo il gestore, come `observer` di `game.js`. Il motore non cambia: il suono è solo un'uscita.
- `shared-ui`: `SoundPlayer` e `openSoundPlayer`; sul PC una `SourceDataLine` a 16 bit mono con un quarto di secondo di attesa, che scarta i campioni se è piena (il gioco non aspetta mai l'audio); su Android per ora nulla, perché la scelta di `AudioTrack` è ancora aperta. `GameScreen` passa i campioni di ogni frame e conta il tempo con l'orologio, così il suono non resta indietro.
- `tools-extractor`: `dump-sound.mjs` salva il suono del riferimento (float32), `--compare-sound` lo confronta con il nostro.
- Test: `SpeakerSoundTest` (linea bassa, onda quadra, byte del lettore, un tick senza suoni).

Punto di controllo: **il suono è identico campione per campione al riferimento**: i primi 1500 frame senza tasti (2 082 730 campioni, 47 secondi) e la partita con i tasti fino al frame 2600 (5 027 954 campioni, 114 secondi, con spari e salti). Sul PC del maintainer la linea audio si apre (44100 Hz, 16 bit, mono); il test della finestra gira 30 secondi con il suono acceso. Resta da sentirlo con le orecchie.

### Blocco 7f, fatto

- Tastiera nella finestra del PC: `PcKeyboard` (i tasti di Compose come scancode dell'insieme 1), `GameScreen` li riceve con `onKeyEvent` e li consegna al gioco con `Game.key`. Il frame gira fuori dal thread della finestra (`Dispatchers.Default`), così la finestra riceve i tasti anche durante una passata.
- Esc: nel menu mette il gioco in pausa, e la pausa è un ciclo dentro una passata che aspetta un tasto diverso da Esc. Su un PC vero il tasto arriva con l'interrupt della tastiera in qualunque momento; qui `ScriptVm.beforeKeyRead` consegna i tasti premuti nel frattempo quando lo script legge la tastiera (espressioni `0x6a`, `0x74`, `0x7a`). Nei confronti con il riferimento resta null, quindi il motore resta identico. Il riferimento, che dà i tasti solo tra un frame e l'altro, in quel ciclo gira senza fine.
- Test: `EscapeKeyTest` (Esc, poi Invio dentro la stessa passata: il frame finisce), `PcKeyboardTest`.

## Implementazione

*11 dicembre 2026.* Scritta tutta dall'assistente, in sei blocchi brevi (7a-7f). Ogni file portato dice in cima da quale file di `metal-mutant-web` viene.

| Modulo | File | Cosa fa |
| --- | --- | --- |
| `:engine-alis` | `Sound.kt` (nuovo) | Toni, rumore, campioni e musica (`0x6b`-`0x6e`, `0x95`-`0x98`, `0x9d`, `0x9e`, `0xa1`, `0xac`); il registro dei suoni `SoundEvent` |
| | `SpeakerSound.kt` (nuovo) | Lo speaker del PC: `Speaker`, `integrate`, `SpeakerSound` (campioni a 44100 Hz) |
| | `Search.kt` (nuovo) | Collisioni tra scatole, ricerche per distanza, maschera, classe, tipo; spostamento di una forma |
| | `LifeStatements.kt` | Distruzione e scaricamento (`0x41`, `0xde`, `0x44`, `0x3d`), creazione nel punto caldo (`0x3c`) |
| | `ObjectStatements.kt` | Chiamate che interrompono, messaggi, posizione, lista dei risultati, direzioni e velocità, specchio, campi semplici |
| | `ViewStatements.kt` | Nascondi vista, assi, prospettiva, pagina di sfondo, testo nei modi 1 e 2, posizione del testo, voce della palette |
| | `IoStatements.kt` | Apertura, lettura e chiusura dei file (`0x70`, `0x71`, `0x74`, `0x77`), due valori; `cpuSpeed` |
| | `Interrupts.kt`, `Game.kt` | Il lettore dei campioni `sampleTick`, `biosKeyboard`; `Game.key`, `pressKeys`, `parseKeys`, `observer` |
| | `ScriptVm.kt`, `Expressions.kt` | `soundLog`; `beforeKeyRead` per i tasti consegnati durante una passata |
| `:shared-ui` | `SoundPlayer.kt` (nuovo), `PcKeyboard.kt` (nuovo), `GameScreen.kt` | Uscita audio (sul PC `javax.sound.sampled`), tastiera, frame fuori dal thread della finestra e tempo con l'orologio |
| `:tools-extractor` | `dump-reference.mjs`, `dump-sound.mjs` (nuovo), `SoundReference.kt` (nuovo), `Main.kt`, `PassReference.kt`, `FrameReference.kt` | Registrazioni da un frame di partenza e con i tasti, suoni nello stato, `--compare-sound`, tasti in `--compare-frames` e `--screenshot` |

Test nuovi: `SoundTest`, `SpeakerSoundTest`, `SearchTest`, `KeysTest`, `EscapeKeyTest`, `PcKeyboardTest`, più casi in `ObjectStatementsTest`, `LifeStatementsTest`, `IoStatementsTest`, `GameTest`, `PassReferenceTest`. Il test della finestra non aspetta più un'istruzione mancante: dopo 30 secondi il gioco gira ancora. In tutto **164 test, tutti verdi**.

**Confronto con il riferimento** (registrazioni fuori da git in `games/metal-mutant/reference`, `reference-keys`, `reference-long`):

| Blocco | Cosa | Risultato |
| --- | --- | --- |
| 7a | Passate dei frame 186-515 dallo stato del riferimento | Identiche sui tre display, suoni compresi |
| 7b-7c | Frame 0-1500 dal nostro avvio, senza tasti | **Identici** su EGA, CGA e VGA |
| 7d | Partita breve con i tasti, frame 0-2000; partita lunga (gioco, morte, menu), frame 0-4600 | **Identiche** sui tre display |
| 7e | Suono dello speaker, 1500 frame senza tasti e 2600 con i tasti | **Identico campione per campione** |
| 7f | Esc e poi Invio dentro una passata | Il frame finisce |

Restano 36 istruzioni del riferimento non portate, nessuna usata finora: scrittura dei file e salvataggio, telecamera, primitive di disegno, puntatore e mouse, testo battuto (`0xb0`, `0xb1`), chiamate ai driver. Il piano della prossima fase è in [Sessione 8](17-sessione-8.md).
