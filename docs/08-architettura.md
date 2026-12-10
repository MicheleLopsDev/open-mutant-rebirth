# Architettura

*Scritto il 10 dicembre 2026.* Come è fatto il progetto: moduli, versioni, come si porta `metal-mutant-web` in Kotlin, come si verifica, e il piano a fasi. Parte dall'[Analisi tecnica](02-analisi-tecnica.md) e dalle scelte in [Decisioni](01-decisioni.md): solo Metal Mutant, porting guidato del motore di riferimento.

## 1. Com'è fatto il motore di riferimento

`metal-mutant-web` non è un motore "ad alto livello": riproduce il programma originale **istruzione per istruzione sulla sua stessa memoria**. Questo spiega la sua fedeltà e decide come lo portiamo.

- **Una memoria da 2 MB** con la disposizione del PC originale: il segmento dati del motore, i record degli oggetti, gli script caricati, le pagine video. Ogni routine scrive gli stessi byte, agli stessi indirizzi, dell'originale.
- **Avvio senza `METAL.EXE`**: la memoria iniziale si costruisce dai file del gioco più poche tabelle del programma, quasi tutte calcolate con formule.
- **Uno scheduler**: a ogni passata ogni oggetto esegue il suo script; poi la *fine del frame* aggiorna lo schermo. Il timer gira a **50 Hz**, e un frame avanza dei tick che l'originale aspetterebbe.
- **Niente hardware**: lo speaker, la tastiera e i file DOS sono sostituiti da strutture in memoria. I suoni finiscono in un registro che un modulo audio separato trasforma in campioni.

| File JS | Righe | Contenuto |
| --- | --- | --- |
| `memory.js`, `errors.js` | 150 | Memoria a byte, eccezioni, aritmetica intera |
| `program_data.js`, `boot.js` | 970 | Tabelle del programma e avvio dai file del gioco |
| `vm.js` | 410 | Interprete degli script, registri, scheduler |
| `ops_flow.js`, `ops_expr.js` | 980 | Istruzioni di flusso, assegnazioni, espressioni |
| `ops_objects.js`, `ops_life.js`, `ops_search.js` | 2.360 | Oggetti, creazione e distruzione, caricamento dei livelli, collisioni e ricerche |
| `ops_view.js`, `render.js`, `frame_end.js` | 3.650 | Viste, nodi di disegno, palette, disegno EGA/VGA e CGA, fine del frame |
| `ops_io.js`, `interrupts.js`, `audio.js` | 2.090 | Suono, file, tastiera, timer, PC speaker |
| `files.js`, `game.js`, `index.js` | 250 | File in memoria, ciclo di gioco, punto di ingresso |
| **Totale** | **circa 10.800** | Più `main.js` (480), l'interfaccia web con autosave e impostazioni |

### Conseguenza per lo stile del codice

Un porting fedele è pieno di indirizzi (`cs:[0x512]`) e di numeri di istruzione. È il prezzo della fedeltà byte per byte, e non si può "semplificare" senza perderla. Per restare leggibili:

- gli indirizzi che il codice usa più volte diventano **costanti con un nome** (`FRAME_WAIT_TICKS = 0x512`), con l'indirizzo originale accanto;
- ogni file Kotlin dice in cima da quale file JS viene;
- la parte "da principiante" è tutto il resto: interfaccia, input, audio, salvataggi, impostazioni.

## 2. Moduli

| Modulo | Tipo | Contenuto | Dipende da |
| --- | --- | --- | --- |
| `:engine-alis` | Kotlin Multiplatform, solo codice comune | Il motore portato: memoria, avvio, interprete, istruzioni, rendering in un framebuffer 320x200, registro dei suoni, sintesi PCM dello speaker, controllo SHA-256 dei file | Solo la libreria standard |
| `:content-pack` | Kotlin Multiplatform, solo codice comune | Riconoscimento dei file del gioco e, più avanti, pacchetti di traduzione (come in Z-Machine Rebirth) | `:engine-alis` |
| `:shared-ui` | Kotlin Multiplatform + Compose Multiplatform | Schermata di gioco (Canvas con pixel nitidi), menu di pausa, impostazioni (video, audio, autosave), ciclo di gioco a 50 Hz, autosave | `:engine-alis` |
| `:desktop` | Kotlin JVM + Compose Desktop | `main()`, finestra, scelta della cartella, audio con `javax.sound.sampled`, tastiera | `:shared-ui` |
| `:app` | Applicazione Android | `MainActivity`, scelta della cartella con Storage Access Framework, audio con `AudioTrack`, HUD touch | `:shared-ui` |
| `:tools-extractor` | Kotlin JVM, riga di comando | Strumenti per il PC: verifica dei file, confronto con il motore di riferimento (vedi 5) | `:engine-alis` |

Rispetto all'analisi iniziale si aggiungono `:shared-ui`, perché schermata e menu sono uguali su Android e PC (come in Z-Machine Rebirth), e `:tools-extractor` per le verifiche. I nomi dei moduli e delle cartelle sono gli stessi di Z-Machine Rebirth (`engine-alis` al posto di `engine-zmachine`), con il pacchetto base `io.github.michelelopsdev.openmutantrebirth`.

Le parti che cambiano tra piattaforme sono poche e stanno solo nei moduli `app-*`: scelta della cartella, uscita audio, cartella dei dati. Si passano a `:shared-ui` come parametri, senza `expect`/`actual` dove basta una funzione.

## 3. Versioni

Valgono le regole di Z-Machine Rebirth: **versioni stabili e collaudate, non per forza le ultime**. Sono le stesse di Z-Machine Rebirth, già provate in Android Studio sul PC del maintainer.

| Componente | Versione | Note |
| --- | --- | --- |
| Kotlin | 2.4.21 | Come in Z-Machine Rebirth |
| Compose Multiplatform | 1.11.1 | La 1.12 e la 1.13 portano androidx.compose che richiede compileSdk 37 o 37.1 |
| Android Gradle Plugin | 9.2.1 | Richiede Gradle 9.4.1 o superiore e JDK 17 |
| Gradle | 9.4.1 | Come in Z-Machine Rebirth |
| kotlinx-coroutines | 1.11.0 | Solo in `:shared-ui`, per il ciclo di gioco |
| kotlinx-serialization | 1.12.0 | Solo se servono file JSON (traduzioni, impostazioni), come in Z-Machine Rebirth |
| compileSdk / targetSdk | 36 / 36 | Come in Z-Machine Rebirth |
| minSdk | 23 | Come in Z-Machine Rebirth |
| JDK | 21 (toolchain Temurin) | Serve `jpackage` per il pacchetto del PC, come in Z-Machine Rebirth |

Prova del 10 dicembre 2026: con Kotlin 2.5.0, Compose 1.13.0 e AGP 9.5.3 la build si fermava, perché androidx.compose 1.13 richiede compileSdk 37.1.

### Prima il PC, poi Android

In Z-Machine Rebirth si è partiti da Android e poi si è fatto il PC; qui è il contrario. Le fasi da 1 a 6 si provano sul PC (`:desktop:run`, configurazione di avvio **desktop** già pronta in Android Studio), Android arriva alla fase 7. Il modulo `:app` resta nel progetto e si compila sempre, così non si rompe nulla strada facendo.


## 4. Come si porta un file

1. Si sceglie un file JS (o un gruppo piccolo), nell'ordine del piano (punto 6).
2. Si scrive il file Kotlin corrispondente, con lo stesso nome tradotto (`ops_flow.js` → `FlowStatements.kt`), le stesse funzioni e lo stesso ordine delle scritture in memoria.
3. Gli interi: JavaScript usa numeri a 64 bit in virgola mobile, Kotlin `Int` a 32 bit. Le maschere (`& 0xffff`) si copiano tutte; le divisioni e i modulo usano le funzioni di `errors.js` portate (arrotondamento verso meno infinito).
4. Si aggiungono i test del file (punto 5).
5. Nota MIT in cima al file e nel `LICENSE` del modulo (vedi [Licenze e marchi](04-licenze-e-marchi.md)).

## 5. Come si verifica

La regola: **il motore Kotlin deve produrre la stessa memoria del motore di riferimento, frame per frame.**

- **Registrazioni di riferimento**: uno script Node esegue `metal-mutant-web` sui file del maintainer, con una sequenza di tasti fissa, e salva per ogni frame l'impronta della memoria (e ogni tanto la memoria intera). Le registrazioni restano sul PC, perché contengono dati del gioco.
- **Test di confronto** in `:tools-extractor`: il motore Kotlin rifà la stessa partita e confronta le impronte; al primo frame diverso dice quale indirizzo è cambiato.
- **Test unitari** per le parti piccole: aritmetica, memoria, tabelle generate, palette, decodifica dei suoni.
- I test che usano i file del gioco leggono il percorso da `local.properties`; se manca, non fanno nulla.

Lo script Node va eseguito sul PC del maintainer (serve Node.js), oppure dall'assistente con una sessione sul PC: qui nel cloud l'esecuzione del codice di riferimento è stata bloccata.

## 6. Piano a fasi

| Fase | Cosa | File JS portati | Si vede |
| --- | --- | --- | --- |
| 0 | Scheletro per Android Studio, version catalog, moduli vuoti; lettura della cartella del gioco e controllo SHA-256 | `files.js` | I test passano, l'app dice "gioco riconosciuto" |
| 1 | Memoria e avvio | `errors.js`, `memory.js`, `program_data.js`, `boot.js` | La memoria iniziale è identica a quella di riferimento |
| 2 | Interprete e istruzioni | `vm.js`, `ops_*.js` | Le passate degli script coincidono, frame per frame, senza schermo |
| 3 | Schermo | `render.js`, `frame_end.js` | Titolo e introduzione sul PC, in VGA, EGA e CGA |
| 4 | Input e timer | `interrupts.js`, `game.js` | Si gioca sul PC con la tastiera |
| 5 | Audio | `audio.js` | Il PC speaker si sente |
| 6 | Salvataggi e comodità | da `main.js`: autosave, cartella dei salvataggi, impostazioni | Salvataggio ai moduli, autosave a ogni scena, scelta del video |
| 7 | Android | - | Si gioca sul telefono con l'HUD touch |
| 8 | Rifiniture e release | - | Versione di prova su GitHub, PC e Android |

Prima di ogni fase: lista di classi e risorse; il maintainer sceglie quelle che vuole scrivere.

## 7. Punti da decidere più avanti

- **Gamepad sul PC**: Compose Desktop non legge i gamepad. Servirà una libreria (da scegliere alla fase 6); su Android i gamepad arrivano già come tasti.
- **Traduzioni dei messaggi**: il gioco ha pochi testi; si valuta dopo la fase 6.
- **Disposizione dell'HUD touch**: documento dedicato prima della fase 7.

## Fonti

- [metal-mutant-web](https://github.com/kznsq/metal-mutant-web)
- [Compose Multiplatform, compatibilità e versioni](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)
- [Novità di Compose Multiplatform 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)
- [Android Gradle Plugin 9.5](https://developer.android.com/build/releases/agp-9-5-0-release-notes)
- [Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)
