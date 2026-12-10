# Sessione 1: importazione del gioco

*Scritto il 10 dicembre 2026.* Prima sessione di sviluppo della fase 0 (vedi [Architettura](08-architettura.md#6-piano-a-fasi)): sul PC si sceglie la cartella del gioco, l'app controlla che sia la versione supportata e la copia nella sua cartella dei dati. Il motore non parte ancora.

Come in Z-Machine Rebirth: qui sotto la lista di classi e risorse. **Il maintainer sceglie quelle che vuole scrivere**; per quelle riceve una traccia (cosa fa, ingressi e uscite, casi limite, test) e poi una revisione. Il resto lo scrive l'assistente.

## 1. Cosa deve succedere

1. Sul PC l'utente apre l'app e preme **Scegli la cartella del gioco**.
2. Sceglie la cartella `METALMUT` (o quella che contiene `MAIN.IO`).
3. L'app legge i file, controlla nomi e impronte SHA-256 con la versione supportata ([Versione del gioco](07-versione-del-gioco.md)).
4. Se è tutto giusto copia i file nella sua cartella dei dati e mostra **Gioco installato**. Altrimenti dice quali file mancano o sono diversi, e non copia nulla. Il controllo è **bloccante**, come in Z-Machine Rebirth.
5. Alla riapertura l'app trova il gioco già installato, senza ricontrollare.

**Il controllo è sui singoli file, non sull'archivio.** Metal Mutant è difficile da trovare e ogni copia in giro sta in un archivio diverso (zip, immagini di floppy, cartelle copiate): l'impronta dello zip del maintainer non serve a riconoscere il gioco. Contano solo i file `.IO` e `CAC40.FIC`, con i loro nomi, dimensioni e impronte SHA-256. Da qualunque archivio vengano, l'utente estrae la cartella e la sceglie nell'app.

Su Android la stessa logica arriverà alla fase 7; cambierà solo la scelta della cartella (Storage Access Framework).

## 2. Classi

| # | Classe | Modulo | Cosa fa | Difficoltà |
| --- | --- | --- | --- | --- |
| 1 | `GameFiles` | `:engine-alis` | I file del gioco in memoria, con i nomi in maiuscolo come in DOS: `read`, `write`, `has`, `names`, `copy`. È il `Directory` di `files.js`, portato | Facile |
| 2 | `Sha256` | `:content-pack` | Impronta SHA-256 di un array di byte, in esadecimale minuscolo. `expect`/`actual` di poche righe con `java.security.MessageDigest` per Android e PC | Facile |
| 3 | `SupportedGame` | `:content-pack` | Descrizione della versione supportata letta da `supported-game.json`: titolo, piattaforma, lingua, elenco dei file con dimensione e impronta, file esclusi dal controllo | Facile |
| 4 | `GameVerifier` | `:content-pack` | Confronta i file letti con `SupportedGame`. Risultato: `Recognized`, oppure `MissingFiles(nomi)`, oppure `DifferentFiles(nomi)` | Media |
| 5 | `GameInstaller` | `:content-pack` | Se la verifica passa, copia i file nella cartella dei dati (`games/metal-mutant/`) e scrive `game.properties` con versione e data; dice se il gioco è già installato | Media |
| 6 | `DataFolder` | `:desktop` | Cartella dei dati sul PC: `%APPDATA%\OpenMutantRebirth` su Windows, `~/Library/Application Support/OpenMutantRebirth` su macOS, `~/.local/share/open-mutant-rebirth` su Linux | Facile |
| 7 | `FolderPicker` | `:desktop` | Finestra "Scegli cartella" di sistema (`JFileChooser` in modalità cartelle: `FileDialog` di Windows non sceglie cartelle) | Facile |
| 8 | `GameFolderReader` | `:desktop` | Legge tutti i file di una cartella del PC in un `GameFiles`, ignorando le sottocartelle | Facile |
| 9 | `ImportScreen` | `:shared-ui` | Schermata Compose: pulsante, stato (nessun gioco, verifica in corso, installato, errore con l'elenco dei file) | Media |
| 10 | `App` (modifica) | `:shared-ui` | Mostra `ImportScreen` se il gioco non è installato, altrimenti la schermata nera di prova con "Gioco installato" | Facile |
| 11 | `Main` (modifica) | `:tools-extractor` | Due comandi: `--verify <cartella>` stampa il risultato di `GameVerifier`; `--hashes <cartella>` stampa nomi, dimensioni e impronte nel formato di `supported-game.json`, per aggiungere altre versioni in futuro | Facile |

Niente framework: gli oggetti si creano in `Main` e in `App` e si passano a mano.

## 3. Risorse

| Risorsa | Dove | Contenuto |
| --- | --- | --- |
| `supported-game.json` | `:content-pack`, risorse comuni | La versione MS-DOS inglese: 33 file `.IO` e `CAC40.FIC` con byte e SHA-256 (dalla tabella di [Versione del gioco](07-versione-del-gioco.md#3-impronte-dei-file-del-gioco)); `SOS.FIC` richiesto ma escluso dal controllo dell'impronta; `METAL.EXE`, `HIGH` e gli altri file ignorati |
| Testi della schermata | `:shared-ui` | In italiano, scritti nel codice per ora; le traduzioni dell'interfaccia si valutano più avanti |

Il JSON si legge con **kotlinx.serialization** (versione 1.12.0, la stessa di Z-Machine Rebirth), come da regola del progetto: dati in file JSON separati dal codice.

## 4. Test

| Test | Modulo | File del gioco? |
| --- | --- | --- |
| `GameFiles` legge un file con il nome in minuscolo o maiuscolo | `:engine-alis` | No |
| `GameFiles.copy` non condivide i byte con l'originale | `:engine-alis` | No |
| L'impronta di "abc" è quella nota dello standard SHA-256 | `:content-pack` | No |
| `supported-game.json` si legge e ha 34 file da controllare | `:content-pack` | No |
| `GameVerifier` dice quali file mancano (cartella finta) | `:content-pack` | No |
| `GameVerifier` dice quali file sono diversi (cartella finta) | `:content-pack` | No |
| `GameVerifier` ignora `SOS.FIC` modificato | `:content-pack` | No |
| `GameInstaller` non copia nulla se la verifica fallisce | `:content-pack` | No |
| La copia del maintainer è riconosciuta | `:desktop` o `:tools-extractor` | Sì: percorso da `local.properties` (`omr.game.dir=games/metal-mutant/gioco`); se manca, il test non fa nulla |

## 5. Casi limite

- Nomi dei file in minuscolo (copie da Linux o da altri archivi): si confrontano in maiuscolo.
- Cartella con file in più (`DP30.COM`, file di antivirus): si ignorano.
- `SOS.FIC` diverso perché contiene un salvataggio: si accetta.
- Cartella sbagliata (per esempio quella sopra `METALMUT`): messaggio "Non trovo `MAIN.IO` in questa cartella".
- Gioco già installato e nuova importazione: si sovrascrive solo dopo una verifica riuscita.

## 6. Da scegliere

Il maintainer indica i numeri delle classi che vuole scrivere lui (per esempio "1, 4"). Classi consigliate per allenarsi: **1 `GameFiles`** (strutture dati di base) e **4 `GameVerifier`** (logica con risultati diversi e test). Se dice "fai tutto tu", le scrive l'assistente.

## 7. Implementazione

*10 dicembre 2026.* Il maintainer ha chiesto all'assistente di scrivere tutte le classi. Le soluzioni già collaudate in Z-Machine Rebirth (SHA-256 e file con `expect`/`actual`, JSON con kotlinx.serialization, cartella dei dati, test con il percorso in `local.properties`) sono riprese così come sono, con i nomi adattati.

| Modulo | File |
| --- | --- |
| `:engine-alis` | `GameFiles.kt`; test `GameFilesTest.kt` |
| `:content-pack` | `Sha256.kt`, `ResourceReader.kt`, `FileStorage.kt` (comuni, con le versioni `jvm` e `android`), `SupportedGame.kt`, `GameVerifier.kt`, `GameInstaller.kt`, `GameFolderReader.kt` (solo `jvm`), risorsa `supported-game.json`; test `Sha256Test`, `SupportedGameTest`, `GameVerifierTest`, `GameInstallerTest`, `GameFolderReaderTest`, `MetalMutantCopyTest` |
| `:desktop` | `DataFolder.kt`, `FolderPicker.kt`, `Main.kt` |
| `:shared-ui` | `ImportScreen.kt` (con `ImportState` e `importStateFor`), `App.kt`; test `ImportStateTest` |
| `:app` | `MainActivity.kt`: passa a `App` la cartella privata; la scelta della cartella arriva con la fase 7 |
| `:tools-extractor` | `Main.kt` con `--verify` e `--hashes` |

Differenze dalla lista:

- **`GameFolderReader` sta in `:content-pack` (parte `jvm`) e non in `:desktop`**: serve anche a `:tools-extractor`, che non dipende da `:desktop`. Così non c'è codice doppio.
- **Niente stato "verifica in corso"**: la verifica di 34 file dura una frazione di secondo.
- `GameVerifier` controlla prima i file mancanti, poi quelli diversi. Il messaggio "Non trovo MAIN.IO in questa cartella" lo scrive la schermata quando fra i mancanti c'è `MAIN.IO`.
- `GameInstaller` copia solo i file richiesti (i 34 controllati più `SOS.FIC`) e scrive `game.properties` per ultimo: se l'installazione si interrompe, il gioco non risulta installato.
- `supported-game.json` è stato generato dai file della copia del maintainer e confrontato con la tabella di [Versione del gioco](07-versione-del-gioco.md#3-impronte-dei-file-del-gioco): tutti i 34 file coincidono.

Test: 29, tutti verdi, compreso `MetalMutantCopyTest` sulla copia vera (con `omr.game.dir=games/metal-mutant/gioco` in `local.properties`). `--verify games/metal-mutant/gioco` stampa "Riconosciuto: Metal Mutant, MS-DOS, lingua en".

**Prova sul PC del maintainer** (10 dicembre 2026, `:desktop:run`): scelta la cartella `games\metal-mutant\gioco`, l'app mostra "Gioco installato." e copia in `%APPDATA%\OpenMutantRebirth\games\metal-mutant` i 35 file richiesti, identici agli originali, più `game.properties`. Alla riapertura mostra subito "Gioco installato.".
