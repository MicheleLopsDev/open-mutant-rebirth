# Sessione 2: memoria, tabelle e ambiente DOS

*Scritto il 10 dicembre 2026.* Prima parte della fase 1 (memoria e avvio, vedi [Architettura](08-architettura.md#6-piano-a-fasi)). Si porta da `metal-mutant-web` la base su cui girerà tutto il motore: la memoria da 2 MB, le tabelle del programma originale e l'ambiente che DOS preparava prima di avviare il gioco. Il gioco non parte ancora.

Come sempre: qui sotto la lista di classi e risorse. **Il maintainer sceglie quelle che vuole scrivere**; per quelle riceve una traccia e poi una revisione. Il resto lo scrive l'assistente.

## 1. Perché la fase 1 è divisa in due sessioni

Nel motore di riferimento l'avvio (`boot.js`) non è isolato: per arrivare alla prima passata degli script carica `MAIN.IO` come livello e crea l'oggetto 0, usando pezzi dell'interprete (`vm.js`), del caricatore di livelli (`ops_life.js`), dei file (`ops_io.js`) e degli interrupt (`interrupts.js`). Portarlo tutto insieme sarebbe una sessione troppo grande da verificare.

| Sessione | Cosa | Si verifica |
| --- | --- | --- |
| **2 (questa)** | Memoria, aritmetica, tabelle del programma, `Machine`, ambiente DOS | La memoria dopo ambiente e tabelle è identica, byte per byte, a quella del riferimento |
| 3 | Registri della VM, impostazione dell'hardware, caricamento di `MAIN.IO`, avvio completo | La memoria alla prima passata degli script è identica a quella del riferimento |

## 2. Classi

Tutte in `:engine-alis`, pacchetto `io.github.michelelopsdev.openmutantrebirth.engine`, salvo dove indicato.

| # | Classe | Da | Cosa fa | Difficoltà |
| --- | --- | --- | --- | --- |
| 1 | `MemoryLayout` | `boot.js`, `vm.js` | Costanti con un nome: dimensione della memoria (2 MB), segmento del motore (`0x1040`, base lineare `CS = 0x10400`), segmento del PSP (`0xFF0`), indirizzo dello stub `IRET`, fine del motore. Ogni costante ha accanto l'indirizzo originale | Facile |
| 2 | `EngineMath` | `errors.js` | Le poche operazioni intere dove JavaScript e Kotlin differiscono: scorrimento a destra oltre 32 bit, `hex` per i messaggi. Divisione e modulo verso meno infinito usano `floorDiv` e `mod` della libreria standard di Kotlin, senza riscriverli | Facile |
| 3 | `EngineException` | `errors.js` | Le eccezioni del motore. Dove basta, quelle standard di Kotlin (`IndexOutOfBoundsException`, `IllegalArgumentException`, `ArithmeticException`); in più una sola eccezione nostra per le parti non ancora portate (`NotPortedYet`), con il nome della routine originale | Facile |
| 4 | `Memory` | `memory.js` | Un `ByteArray` con le regole del riferimento: `read8`, `write8`, `read16`, `write16` little endian; indirizzi negativi contati dalla fine; fuori dai limiti un errore preciso; una scrittura a 16 bit sull'ultimo byte scrive il byte basso prima dell'errore | Facile |
| 5 | `MemoryImage` | `boot.js` (`Image`) | La memoria vista come `segmento:offset`, con l'offset a 16 bit che "gira" dentro il segmento; lettura e scrittura dei vettori di interrupt | Facile |
| 6 | `ProgramData` | `program_data.js` | Le tabelle che il motore legge dal programma originale. Parte calcolata con formule (potenze di dieci, direzioni, passi Fibonacci, maschere dei bordi EGA, inversione dei bit, tabelle CGA, divisori del timer) e parte scritta come dati (tasti, schemi dello speaker, palette iniziale, codici dei display, stringhe e messaggi di errore). `install` le scrive nel segmento del motore | Media |
| 7 | `Machine` | `boot.js` | Il PC "finto" che risponde all'avvio: adattatore video, memoria, unità, mouse, joystick, conteggi del timer; più il registro dei servizi chiesti. `forDisplay` sceglie la macchina adatta a VGA, EGA o CGA | Facile |
| 8 | `DosEnvironment` | `boot.js` (`load_environment`) | Quello che DOS preparava: tutti i 256 vettori di interrupt sullo stub `IRET`, i byte del BIOS (modo video, contatore del timer), il PSP con `INT 20h` e la riga di comando | Facile |
| 9 | `ReferenceImage` | nuovo, in `:tools-extractor` | Legge un'immagine di memoria registrata dal riferimento e la confronta con la nostra: primo indirizzo diverso, segmento, offset, valori attesi e trovati, e il nome della tabella se l'indirizzo cade in una tabella di `ProgramData` | Media |
| 10 | `Main` (modifica) | `:tools-extractor` | Nuovo comando `--compare-memory <file>`: costruisce ambiente e tabelle e li confronta con il file del riferimento | Facile |

## 3. Risorse e strumenti

| Cosa | Dove | Note |
| --- | --- | --- |
| `dump-reference.mjs` | `tools-extractor/reference/` | Script Node di poche righe: importa il motore di `metal-mutant-web` da una cartella locale, costruisce ambiente e tabelle e salva la memoria in un file. Nella sessione 3 salverà anche la memoria all'avvio completo |
| Immagini di riferimento | `games/metal-mutant/reference/` | File binari da 2 MB generati sul PC del maintainer. Esclusi da git come tutta `games/` |
| Copia di `metal-mutant-web` | `C:\PERSONALE\metal-mutant-web` | Clone del repository MIT, fuori dal nostro repository, solo per generare i riferimenti |

**Prerequisito**: Node.js sul PC del maintainer (una versione LTS recente). Lo script non si esegue nel nostro build: si lancia a mano una volta, quando cambia la parte da verificare.

## 4. Test

| Test | File del gioco o riferimento? |
| --- | --- |
| `Memory` legge e scrive parole little endian | No |
| `Memory` con indirizzo negativo legge dalla fine | No |
| `Memory` fuori dai limiti dà l'errore, e la scrittura a cavallo dell'ultimo byte scrive solo il byte basso | No |
| `MemoryImage` con offset oltre `0xFFFF` resta nel segmento | No |
| `ProgramData`: la tabella di inversione dei bit trasforma `0x01` in `0x80` | No |
| `ProgramData`: le potenze di dieci partono da 1, 10, 100 | No |
| `ProgramData`: nessuna tabella si sovrappone a un'altra | No |
| `DosEnvironment`: tutti i vettori puntano allo stub e lo stub contiene `IRET` (`0xCF`) | No |
| `DosEnvironment`: il PSP comincia con `INT 20h` (`0xCD 0x20`) | No |
| Ambiente e tabelle identici al riferimento, byte per byte | Sì: percorso da `local.properties` (`omr.reference.dir`); se manca, il test non fa nulla |

## 5. Punti di attenzione

- **Interi**: in JavaScript i numeri sono in virgola mobile e `>>` lavora a 32 bit; in Kotlin si usano `Int` con le maschere `and 0xFF` e `and 0xFFFF` copiate tutte dal riferimento. È il punto dove è più facile sbagliare.
- **Dati del programma originale**: `ProgramData` contiene alcune costanti di `METAL.EXE` (tasti, palette, stringhe, messaggi). Sono le stesse, e nella stessa forma, del riferimento MIT, e sono il minimo che serve perché il motore funzioni con i file dell'utente. Si cita la fonte in cima al file.
- **Nota MIT**: ogni file portato dice in cima da quale file di `metal-mutant-web` viene; il testo della licenza MIT va in `engine-alis/LICENSE-metal-mutant-web.txt`.

## 6. Da scegliere

Il maintainer indica i numeri delle classi che vuole scrivere lui, oppure dice "fai tutto tu". Classi consigliate per allenarsi: **4 `Memory`** (array di byte, little endian, casi limite) e **6 `ProgramData`**, almeno le tabelle calcolate con formule.

Serve anche un sì per il prerequisito: **installare Node.js e clonare `metal-mutant-web` in `C:\PERSONALE`**, oppure fare la verifica in un altro modo.

## 7. Implementazione

*10 dicembre 2026.* Il maintainer ha chiesto all'assistente di scrivere tutto (anche nelle prossime sessioni) e di guardare il codice alla fine. Ogni file portato dice in cima da quale file di `metal-mutant-web` viene; la licenza MIT del riferimento è in `engine-alis/LICENSE-metal-mutant-web.txt`.

| Modulo | File |
| --- | --- |
| `:engine-alis` | `MemoryLayout.kt`, `EngineMath.kt`, `EngineException.kt`, `Memory.kt`, `MemoryImage.kt` (con `FarPointer`), `ProgramData.kt` (con `ProgramTable`), `Machine.kt` (con `DisplayAdapter` e `ServiceNote`), `DosEnvironment.kt` (con `environmentAndTables`); test `MemoryTest`, `MemoryImageTest`, `EngineMathTest`, `ProgramDataTest`, `DosEnvironmentTest` |
| `:tools-extractor` | `ReferenceImage.kt` (con `MemoryDifference`), `Main.kt` con `--compare-memory`, `reference/dump-reference.mjs`; test `ReferenceImageTest` |

Scelte nel porting:

- `Memory` lavora sull'array che riceve, senza copiarlo: è il `Memory.wrap` del riferimento, l'unico modo in cui lo usa `Image`. I messaggi d'errore sono quelli del riferimento.
- `EngineException.kt` contiene solo `NotPortedYet`: per gli altri errori del riferimento bastano le eccezioni standard di Kotlin, come previsto.
- `Machine` è una classe con parametri con nome e valori predefiniti, al posto dell'oggetto di impostazioni: un'impostazione sconosciuta non compila, quindi non serve l'errore del riferimento.
- `DosEnvironment` non imposta ancora la cartella corrente di DOS (`LIFE.DOS.cwd`): arriva nella sessione 3, con la lettura dei file.

Test: 62 in tutto il progetto (33 nuovi in questa sessione), tutti verdi.

**Confronto con il riferimento**: la memoria dopo ambiente DOS e tabelle (display EGA, `machine_for(3)`) è **identica byte per byte** a quella di `metal-mutant-web`, al primo tentativo. Lo dicono sia `--compare-memory` sia il test `ambiente e tabelle sono identici al riferimento`.

Per rigenerare il riferimento (dalla cartella del progetto, con `metal-mutant-web` clonato in `C:\PERSONALE`):

```
node tools-extractor/reference/dump-reference.mjs C:/PERSONALE/metal-mutant-web games/metal-mutant/reference
gradlew.bat :tools-extractor:run --args="--compare-memory games/metal-mutant/reference/environment-and-tables.bin"
```

Dalla sessione 3 lo script riceve la cartella di uscita (e, se c'è, quella del gioco per i riferimenti dell'avvio). In `local.properties` serve la riga `omr.reference.dir=games/metal-mutant/reference`. L'immagine resta fuori da git come tutta `games/`.

Resta da verificare con il riferimento, nella sessione 3: registri della VM, impostazione dell'hardware, caricamento di `MAIN.IO` e la memoria alla prima passata degli script.
