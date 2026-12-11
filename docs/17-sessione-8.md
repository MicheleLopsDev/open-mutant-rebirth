# Sessione 8: salvataggio, partita completa e prima versione di prova

*Scritto l'11 dicembre 2026. È solo il piano: il codice si scrive dopo il via del maintainer.* Dopo la sessione 7 l'introduzione, il menu e il primo tratto di gioco girano identici al riferimento, con il suono e la tastiera nella finestra del PC. Questa sessione porta quello che serve per giocare davvero sul PC e prepara la prima versione di prova da pubblicare.

Come le sessioni 6 e 7 è divisa in **blocchi brevi**: un obiettivo e un punto di controllo per blocco, poi un resoconto breve e l'attesa del via.

## 1. Cosa manca

Delle istruzioni del riferimento ne mancano 36, nessuna usata finora:

| Gruppo | Codici | Quando servono |
| --- | --- | --- |
| Scrittura dei file | `0x72` `create_empty`, `0x73` `delete_file`, `0x75`, `0x76`, `0x78` (scrittura), modi di apertura `0xe00` | Salvare e caricare una partita (LOAD nel menu) |
| Testo battuto | `0xb0`, `0xb1` | Il nome del salvataggio, forse i codici |
| Telecamera | `0x38` `camera_move`, `0x39` `camera_to` | Probabilmente nei livelli che scorrono |
| Disegno | `0x79` `plot`, `0x7c` `box`, `0x7d`-`0x81`, `0xad` | Da misurare |
| Puntatore e mouse | `0x84`-`0x88` | Da misurare; il gioco si usa da tastiera |
| Driver e valori ignorati | `0xae`, `0xaf`, `0x82`, `0xbb`, `0xc8`, `0xc9`, `0xcd`, `0xce`, `0xd3`-`0xd6`, `0xd9`, `0xda` | Da misurare |

Per sapere quali servono davvero si misura, come nelle sessioni 6 e 7, con partite più lunghe nel riferimento (tasti dati per frame), anche oltre il primo livello. Una partita lunga a mano è difficile; il primo blocco prova anche il menu TRAINING, che forse porta più in fretta ai livelli successivi.

## 2. Blocchi

| Blocco | Obiettivo | Punto di controllo |
| --- | --- | --- |
| 8a | Misura: partite più lunghe nel riferimento (TRAINING, LOAD, più livelli), elenco delle istruzioni che servono | Elenco nel documento, con il primo frame di ognuna |
| 8b | Salvataggio e caricamento: scrittura dei file, modi di apertura, testo battuto (`type_text` di `game.js`); i file salvati nella cartella dei dati dell'utente, mai in quella del gioco | Un salvataggio fatto da noi è identico byte per byte a quello del riferimento e si ricarica |
| 8c | Le istruzioni misurate in 8a (telecamera, disegno, altro) | Le partite lunghe identiche al riferimento sui tre display |
| 8d | La finestra del PC: muto e volume, pausa, scelta del display (EGA, CGA, VGA) nelle impostazioni (`java.util.Properties`) | Prova a mano sul PC del maintainer |
| 8e | Prima versione di prova `0.1.0-test`: zip portabile per Windows con Java incluso (`jpackage`, Temurin 21), note brevi e SHA-256, come per Z-Machine Rebirth | Lo zip parte su un PC senza Java; release su GitHub solo con l'ok scritto del maintainer |

Android (tocco al posto della tastiera, suono con `AudioTrack`) resta per la sessione dopo, come deciso: prima il PC.

## 3. Punti di attenzione

- **Salvataggi**: il gioco scrive nella sua cartella; da noi i file vanno nella cartella dei dati dell'utente, perché la cartella del gioco può essere di sola lettura e i file originali non si toccano mai.
- **Pausa con Esc**: oggi la pausa ferma anche lo schermo e il suono, come sull'originale; va bene, ma la finestra deve restare chiudibile.
- **Registrazioni**: le partite lunghe occupano molto (circa 0,8 MB per frame sui tre display). Si registrano solo gli intervalli che il blocco controlla.

## 4. Scelte del maintainer

Decise l'11 dicembre 2026 (vedi [Decisioni](01-decisioni.md)):

1. La prima versione di prova esce alla fine di questa sessione, prima di Android.
2. Il blocco 8d (muto, volume, pausa, scelta del display) si fa prima dello zip della versione di prova.

## Stato del lavoro

| Blocco | Stato |
| --- | --- |
| 8a | Fatto, 11 dicembre 2026 |
| 8b | Fatto, 11 dicembre 2026 |
| 8c | Niente da portare per ora (vedi 8a) |
| 8d | Fatto, 11 dicembre 2026 |
| 8e | Zip pronto in locale; release in attesa dell'ok del maintainer |

### Blocco 8a, fatto

Ho giocato nel riferimento con i tasti dati per frame, guardando le schermate VGA, e ho registrato le letture e le scritture dei file:

| Percorso | Tasti | Cosa succede | Istruzioni mancanti |
| --- | --- | --- | --- |
| TRAINING | destra, Invio al frame 1100 | Il livello della giungla | Nessuna fino al frame 1800 |
| LOAD | destra due volte, Invio | Legge `SOS.FIC` (161 byte, sui floppy) e riparte dal livello arancione | Nessuna fino al frame 5000, con salti, spari, morte e ritorno al menu |
| START | come nella sessione 7 | Il primo livello | Nessuna fino al frame 4700 |
| Pausa (Esc) | Esc, poi un tasto qualsiasi | Il gioco riprende; nessun file | Nessuna |
| Tasti F1-F10 e lettere durante il gioco | | Nessun effetto sui file | Nessuna |

**Il salvataggio** è automatico: nella memoria del menu c'è il codice che, finito il primo livello, scarica le classi, apre `sos.fic` con la modalità `0x202` (crea il file se manca), scrive con `0x75` e chiude prima di caricare `hamlet.IO`. Il caricamento è LOAD, che legge lo stesso file con `0x70`, `0x74`, `0x77`. Non ho trovato altri file scritti (il file `HIGH` dei punteggi non compare nel codice caricato fin qui). Arrivare alla fine del primo livello con i tasti a frame fissi è difficile: le istruzioni di scrittura si provano con i test e si confronteranno con una partita vera quando ci si arriva.

**Confronto** con due registrazioni nuove (fuori da git): TRAINING, frame 0-1799, e LOAD, frame 0-2499, identici al riferimento su EGA, CGA e VGA.

Quindi il blocco 8c (istruzioni misurate) per ora non ha istruzioni da portare: telecamera, disegno e mouse non si usano nei percorsi provati. Il blocco 8b porta la scrittura dei file.

### Blocco 8b, fatto

- `IoStatements`: creazione di un file vuoto `0x72`, cancellazione `0x73`, scrittura di una parola `0x75`, di una stringa `0x76`, di un blocco `0x78`; le modalità di apertura `0x200` (crea se manca), `0x400` (svuota se c'è) e `0x800` (va alla fine, con l'errore dell'originale); `DosFile` scrive, taglia, si sposta e riporta i byte nella cartella dei salvataggi.
- I file scritti dal gioco vanno nella copia dei file (`saveFiles`), mai in quelli installati. `GameFiles.onChange` avvisa di ogni file scritto o cancellato; la finestra li tiene nella cartella dei dati, in `saves/metal-mutant/`, e `GameInstaller.installedFiles` li rimette sopra a quelli installati al prossimo avvio. Così LOAD riprende dal salvataggio vero dopo aver chiuso la finestra.
- Test: quattro casi nuovi in `IoStatementsTest` (modalità `0x200` e `0x400`, scrittura di parola, stringa e array di parole, cancellazione) e uno in `GameInstallerTest`.
- Controllo: LOAD, frame 0-2499, ancora identico al riferimento. La scrittura vera (fine del primo livello) si confronterà con il riferimento quando una partita ci arriva.

### Blocco 8d, fatto

- In cima alla finestra una barra: **Suono** sì o no, **volume** da 0 a 100 a passi di 10, **Pausa** e **Riprendi**, la scheda video **CGA**, **EGA** o **VGA**. Cambiare scheda riavvia il gioco, come sul PC vero; i salvataggi restano.
- Le scelte stanno in `settings.properties` nella cartella dei dati (`java.util.Properties`, come in Z-Machine Rebirth), lette e scritte da `GameSettings`.
- Il volume moltiplica i campioni prima dell'uscita: il motore e il suono calcolato restano identici al riferimento. In pausa il gioco non avanza e i tasti battuti non contano.
- La finestra si apre a 980 x 680, così il gioco sta alla scala 3 sotto la barra.
- Test: `GameSettingsTest` (3 casi); il test della finestra prova anche la pausa e il passaggio a EGA (schermate `build/screenshot-sessione-8-vga.png` e `-ega.png`).

### Blocco 8e, zip pronto (non pubblicato)

- `desktop/build.gradle.kts`: `nativeDistributions` con Temurin 21 (toolchain, come in Z-Machine Rebirth), moduli `java.desktop`, `java.instrument`, `jdk.unsupported`, e il compito `packageZip`. La versione `0.1.0-test` compare nel titolo della finestra.
- `gradlew.bat :desktop:packageZip` crea `desktop/build/dist/open-mutant-rebirth-0.1.0-test-windows.zip` (57 MB). Dentro ci sono il programma e Java, e nessun file del gioco.
- Prova: scompattato in una cartella nuova e lanciato con un PATH senza Java, il programma parte e resta aperto.
- Manca un'icona: per ora quella predefinita di Java.
- Build completa, `:app:assembleDebug` e **172 test**, tutti verdi.

Bozza delle note della release (da pubblicare solo con l'ok scritto del maintainer, tag `v0.1.0-test`, pre-release):

```
Open Mutant Rebirth 0.1.0-test (versione di prova per Windows)

Il motore ALIS in Kotlin per giocare la propria copia di Metal Mutant (MS-DOS, versione inglese).
Il gioco non è incluso: al primo avvio si sceglie la cartella con i file originali, riconosciuti dalle impronte SHA-256.

- Introduzione, menu, START, TRAINING e LOAD identici al motore di riferimento su CGA, EGA e VGA
- Suono dello speaker, tastiera (frecce, Invio, Shift, spazio, Ctrl, Alt, Esc per la pausa)
- Salvataggio automatico di fine livello nella cartella dei dati
- Barra in alto: suono, volume, pausa, scheda video

Uso: scompattare lo zip e avviare "Open Mutant Rebirth.exe" (Java è incluso).

SHA-256
open-mutant-rebirth-0.1.0-test-windows.zip  33e8295641c77be22f9865b48e3f5127fd1ffa48372dbfad732aa70e692e98f8
```
