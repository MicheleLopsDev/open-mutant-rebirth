# Decisioni

Registro delle scelte di progetto. Ogni nuova decisione si aggiunge in cima alla tabella "Prese".

## Prese

| Data | Decisione | Motivo |
| --- | --- | --- |
| 2026-12-11 | Pubblicata la pre-release `v0.2.0-test` per Android (APK di debug); il PC resta alla `0.1.0-test` | Ok scritto del maintainer: "fai tutte le publicazioni" |
| 2026-12-11 | Android: tasti a schermo facoltativi (interruttore nella barra, si nascondono da soli con un gamepad o una tastiera), ridotti a croce, Spazio e Shift nelle bande ai lati del gioco, con i tasti rari in un menu "Tasti"; si possono spostare ("Sposta", "Blocca", "Ripristina") e le posizioni si salvano | Prova del maintainer sul telefono: i primi tasti coprivano il gioco e non gli piacevano |
| 2026-12-11 | Android: si sceglie la cartella del gioco (Storage Access Framework), solo orizzontale, croce a sinistra e pulsanti a destra sopra il gioco, APK di debug come pre-release come Z-Machine Rebirth, versione `0.2.0-test` (vedi [Versione Android](19-android.md)) | Scelte del maintainer, tutte quelle consigliate |
| 2026-12-11 | Regola fissa: prima di iniziare una traduzione si valuta quanto testo c'è e se ne vale la pena; si traduce solo dopo la valutazione e l'ok del maintainer (vedi [Flusso di lavoro](README.md#flusso-di-lavoro)) | Richiesta del maintainer: Metal Mutant è un gioco d'azione con poco da leggere |
| 2026-12-11 | La traduzione del gioco è sospesa: niente blocchi 18b-18e né repository delle traduzioni; `--strings` e `--export-csv` restano come strumenti | Decisione del maintainer: le scritte sono poche (262) e non conviene tradurle |
| 2026-12-11 | Traduzioni come in Z-Machine Rebirth: pacchetti in un repository separato `open-mutant-rebirth-translations`, chiave il testo inglese, accenti scritti con l'apostrofo dopo la vocale (`E'`), scaricamento dall'app già nel blocco 18e; il foglio CSV ha le colonne di Z-Machine Rebirth (vedi [Traduzioni](18-traduzioni.md)) | Scelte del maintainer; il carattere del gioco non ha accenti |
| 2026-12-11 | Icona dell'app: l'immagine fornita dal maintainer, così com'è, logo di Kotlin compreso (vedi [Licenze e marchi](04-licenze-e-marchi.md#5-icona)) | Scelta del maintainer: il disegno è inventato e il logo dice che il porting è in Kotlin |
| 2026-12-11 | I file scritti dal gioco (il salvataggio `SOS.FIC`) stanno in `saves/<gioco>/` nella cartella dei dati e al prossimo avvio vanno sopra a quelli installati; le impostazioni della finestra (suono, volume, scheda video) in `settings.properties` | I file installati e verificati non cambiano mai; stesso formato delle impostazioni di Z-Machine Rebirth |
| 2026-12-11 | Prima versione di prova `0.1.0-test` per PC alla fine della sessione 8; prima dello zip il blocco 8d (muto, volume, pausa, scelta EGA/CGA/VGA) | Scelta del maintainer: una versione per PC presto, ma già con muto e pausa |
| 2026-12-11 | Il suono sul PC usa `javax.sound.sampled` della libreria standard; su Android per ora nessun suono | Nessuna libreria nuova; la scelta per Android (`AudioTrack` o Oboe) è ancora aperta |
| 2026-12-11 | Nella finestra i tasti si consegnano anche durante una passata, quando lo script legge la tastiera (`beforeKeyRead`); nei confronti con il riferimento no | Sul PC vero il tasto arriva in qualunque momento: la pausa con Esc aspetta un tasto dentro una passata |
| 2026-12-11 | Ogni blocco si confronta con registrazioni del riferimento fatte da un frame di partenza, anche con i tasti dati per frame; il suono si confronta campione per campione | Le registrazioni complete sarebbero troppo grandi; così il motore resta identico al riferimento |
| 2026-12-11 | Le sessioni di sviluppo si dividono in blocchi brevi: un obiettivo e un punto di controllo per blocco; alla fine l'assistente si ferma, manda un resoconto breve e aspetta il via | Richiesta del maintainer: seguire tutta una sessione di fila è troppo faticoso |
| 2026-12-11 | La finestra avvia il gioco installato in VGA e mostra lo schermo alla scala intera più grande che ci sta, senza filtri | Pixel nitidi come sull'originale; VGA ha i colori migliori |
| 2026-12-10 | Il gioco si riconosce dalle impronte SHA-256 dei singoli file (`.IO`, `CAC40.FIC`), non dello zip o dell'archivio | Decisione del maintainer: il gioco è difficile da reperire e ogni copia arriva in un archivio diverso |
| 2026-12-10 | Versioni stabili e collaudate, le stesse di Z-Machine Rebirth (Kotlin 2.4.21, Compose Multiplatform 1.11.1, AGP 9.2.1, Gradle 9.4.1, SDK 36, minSdk 23); supera la scelta delle ultime versioni | Il maintainer: valgono sempre le regole classiche; con le ultime la build non partiva |
| 2026-12-10 | Prima il PC, poi Android (il contrario di Z-Machine Rebirth) | Il debug sul PC è più comodo; per il resto stesso modo di lavorare |
| 2026-12-10 | Stessa struttura di cartelle e moduli di Z-Machine Rebirth (`engine-alis`, `content-pack`, `shared-ui`, `app`, `tools-extractor`, `desktop`, `games`), pacchetto base `io.github.michelelopsdev.openmutantrebirth` | Richiesta del maintainer: stesso modo di lavorare, si ritrova tutto dove se lo aspetta |
| 2026-12-10 | Versione supportata: MS-DOS inglese dai floppy del maintainer, riconosciuta dalle impronte SHA-256 dei file `.IO` e di `CAC40.FIC` (vedi [Versione del gioco](07-versione-del-gioco.md)) | È la copia disponibile; le impronte garantiscono che il motore lavori sui file attesi |
| 2026-12-10 | Solo Metal Mutant: porting guidato in Kotlin di `metal-mutant-web`, senza pensare per ora ad altri giochi ALIS né a Ultima VIII | Il traguardo più vicino e più sicuro; le altre idee restano documentate ([Revisione](03-revisione-analisi.md#51-come-usare-i-progetti-di-riferimento), [Ultima VIII](06-valutazione-ultima8.md)) |
| 2026-12-10 | Licenza GPLv3, come ScummVM e come il progetto precedente del maintainer | Chi modifica e ridistribuisce il motore deve restare open source; il codice MIT di riferimento si può usare dentro un progetto GPLv3 mantenendo la nota di copyright |
| 2026-12-10 | Nessun file del gioco nel repository, nei test o nei pacchetti: l'utente indica la cartella con i suoi file originali | Il gioco non è libero |
| 2026-12-10 | Nessuna emulazione di PC o MS-DOS: si reimplementa la macchina virtuale ALIS | Approccio ScummVM, codice più piccolo e portabile |
| 2026-12-10 | Kotlin Multiplatform con Compose Multiplatform, Gradle Kotlin DSL e version catalog; progetto pienamente compatibile con Android Studio | Un solo motore per Android e PC; Android Studio è l'ambiente del maintainer |
| 2026-12-10 | Il codice è un esempio per chi inizia con Kotlin: poche astrazioni, pochi commenti, niente framework di dependency injection (vedi [Stile del codice](05-stile-del-codice.md)) | Il progetto deve essere facile da seguire |
| 2026-12-10 | Prima l'analisi, poi il codice; un documento per aspetto, più stato e decisioni aggiornati a ogni passo | Facile riprendere il lavoro e verificare lo stato |
| 2026-12-10 | Commit preparati dall'assistente; push, release e pubblicazioni solo con l'ok scritto del maintainer | Il maintainer controlla cosa diventa pubblico |
| 2026-12-10 | Prima di ogni sessione di sviluppo l'assistente presenta la lista di classi e risorse; il maintainer sceglie quelle che vuole scrivere | Allenamento nella scrittura Kotlin, con traccia e revisione |
| 2026-12-10 | Nome "Open Mutant Rebirth", senza il marchio completo "Metal Mutant" | Il marchio non è libero; il nome del gioco compare solo per dire con cosa è compatibile |

## Aperte

Vedi [Revisione dell'analisi](03-revisione-analisi.md#5-decisioni-da-prendere).
