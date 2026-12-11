# Stato del progetto

**Ultimo aggiornamento:** 11 dicembre 2026
**Fase attuale:** fase 2, interprete e istruzioni (fase 1 conclusa: memoria e avvio identici al riferimento per EGA, CGA e VGA). Obiettivo: solo Metal Mutant, con porting guidato di `metal-mutant-web`.

Questo documento dice a che punto è il progetto. Si aggiorna a ogni passo. I dettagli di ogni aspetto stanno nei documenti dedicati, elencati nell'[indice](README.md).

## In breve

Il repository è avviato con README, licenza GPLv3, `.gitignore`, `.gitattributes` e la cartella `docs/`. L'analisi tecnica di partenza è in [Analisi tecnica](02-analisi-tecnica.md) ed è stata verificata in [Revisione dell'analisi](03-revisione-analisi.md): esistono già due reimplementazioni del motore sotto licenza MIT che giocano Metal Mutant, utili come riferimento.

## Fatto

| Data | Cosa | Documento |
| --- | --- | --- |
| 2026-12-10 | Repository avviato: README, LICENSE GPLv3, `.gitignore`, `.gitattributes`, `games/LEGGIMI.md` | [README](../README.md) |
| 2026-12-10 | Analisi tecnica di partenza importata nei documenti | [Analisi tecnica](02-analisi-tecnica.md) |
| 2026-12-10 | Prima revisione dell'analisi e ricerca dei progetti esistenti | [Revisione dell'analisi](03-revisione-analisi.md) |
| 2026-12-10 | Valutazione di un motore ALIS generico: dati, versioni, difficoltà, opzione ibrida | [Revisione dell'analisi](03-revisione-analisi.md#51-come-usare-i-progetti-di-riferimento) |
| 2026-12-10 | Valutazione di un porting di Ultima VIII: Pagan | [Valutazione di Ultima VIII](06-valutazione-ultima8.md) |
| 2026-12-10 | Scelta: solo Metal Mutant, porting guidato di `metal-mutant-web` | [Decisioni](01-decisioni.md) |
| 2026-12-10 | Analisi della copia del gioco del maintainer: versione, file necessari, impronte SHA-256 | [Versione del gioco](07-versione-del-gioco.md) |
| 2026-12-10 | La copia del maintainer parte in `metal-mutant-web`: compatibile con il motore di riferimento | [Versione del gioco](07-versione-del-gioco.md#4-da-verificare) |
| 2026-12-10 | Architettura: moduli, ultime versioni verificate, metodo di porting e di verifica, piano a fasi | [Architettura](08-architettura.md) |
| 2026-12-10 | Scheletro per Android Studio: Gradle KTS, version catalog, wrapper, moduli `core-vm`, `shared-ui`, `app-desktop`, `app-android`, `tools` con una schermata di prova | [Architettura](08-architettura.md#2-moduli) |
| 2026-12-10 | Stessa struttura di cartelle e moduli di Z-Machine Rebirth: `engine-alis`, `content-pack`, `shared-ui`, `app`, `tools-extractor`, `desktop`; versioni collaudate di Z-Machine Rebirth | [Architettura](08-architettura.md#2-moduli) |
| 2026-12-10 | Lista di classi e risorse della sessione 1 (importazione del gioco sul PC) | [Sessione 1](09-sessione-1-importazione.md) |
| 2026-12-10 | Sessione 1 scritta dall'assistente: importazione del gioco sul PC con verifica dei singoli file, `--verify` e `--hashes`, 29 test; provata sul PC del maintainer | [Sessione 1](09-sessione-1-importazione.md#7-implementazione) |
| 2026-12-10 | Lista di classi e risorse della sessione 2 (memoria, tabelle del programma, ambiente DOS); fase 1 divisa in due sessioni | [Sessione 2](10-sessione-2-memoria.md) |
| 2026-12-10 | Sessione 2 scritta dall'assistente: memoria, tabelle del programma, macchina e ambiente DOS; memoria identica byte per byte a `metal-mutant-web`; 62 test | [Sessione 2](10-sessione-2-memoria.md#7-implementazione) |
| 2026-12-10 | Lista di classi e risorse della sessione 3 (avvio completo fino alla prima passata degli script) | [Sessione 3](11-sessione-3-avvio.md) |
| 2026-12-10 | Sessione 3 scritta dall'assistente: VM, interrupt, I/O, caricatore di livelli e avvio; memoria e registri alla prima passata identici byte per byte a `metal-mutant-web` per EGA, CGA e VGA; 85 test | [Sessione 3](11-sessione-3-avvio.md#implementazione) |
| 2026-12-10 | Analisi della fase 2: divisione in quattro sessioni, verifica di ogni passata dallo stato del riferimento; lista di classi della sessione 4 | [Fase 2](12-fase-2-interprete.md), [Sessione 4](13-sessione-4-interprete.md) |
| 2026-12-10 | Sessione 4 scritta dall'assistente: interprete, scheduler, flusso ed espressioni; passate dei frame 0-2 identiche byte per byte a `metal-mutant-web` per EGA, CGA e VGA; 98 test | [Sessione 4](13-sessione-4-interprete.md#implementazione) |
| 2026-12-10 | Lista di classi e risorse della sessione 5 (fine del frame, disegno, ciclo del gioco) | [Sessione 5](14-sessione-5-fine-del-frame.md) |
| 2026-12-11 | Sessione 5 scritta dall'assistente in quattro blocchi brevi: fine del frame, disegno EGA/VGA e CGA, ciclo del gioco, schermo nella finestra del PC; fine del frame identica al riferimento nei frame 0-99, frame 0-2 identici dal nostro avvio, logo Silmarils identico pixel per pixel; 119 test | [Sessione 5](14-sessione-5-fine-del-frame.md#implementazione) |
| 2026-12-11 | Lista di classi della sessione 6, divisa in blocchi brevi | [Sessione 6](15-sessione-6.md) |
| 2026-12-11 | Sessione 6 scritta dall'assistente in quattro blocchi brevi: disegno degli oggetti, oggetti e vita, viste, palette e carattere; l'introduzione gira dal nostro avvio fino al frame 185 identica al riferimento su EGA, CGA e VGA, memoria video compresa; 135 test | [Sessione 6](15-sessione-6.md#implementazione) |
| 2026-12-11 | Piano della sessione 7, diviso in blocchi brevi | [Sessione 7](16-sessione-7.md) |
| 2026-12-11 | Sessione 7, blocchi 7a-7c: il primo suono e il registro dei suoni, distruzione e scaricamento, messaggi e lettura dei file; tutta l'introduzione e il menu dal nostro avvio, frame 0-1500, identici al riferimento su EGA, CGA e VGA, memoria video e suoni compresi | [Sessione 7](16-sessione-7.md#stato-del-lavoro) |
| 2026-12-11 | Versione per PC portata a `0.2.0-test`: lo zip per Windows è allegato alla stessa pre-release | [Versione Android](19-android.md#blocco-19e) |
| 2026-12-11 | Android, blocco 19e: pre-release `v0.2.0-test` con l'APK; croce a 8 direzioni dentro la banda nera | [Versione Android](19-android.md#blocco-19e) |
| 2026-12-11 | Android, blocco 19d: solo orizzontale, schermo intero, notch | [Versione Android](19-android.md#blocco-19d) |
| 2026-12-11 | Diagonali del gioco (Home, PgSu, Fine, PgGiù) dalla croce, dal gamepad e dal tastierino; F1-F3 nel menu "Tasti" | [Versione Android](19-android.md#diagonali-e-cambio-di-forma) |
| 2026-12-11 | Android, blocco 19c, terzo giro: croce vera, trasparenza dei tasti, barra centrata che si nasconde, tasti del menu spostabili | [Versione Android](19-android.md#blocco-19c-terzo-giro) |
| 2026-12-11 | Android, blocco 19c, secondo giro: tasti a schermo facoltativi, ridotti e spostabili, nascosti con gamepad o tastiera | [Versione Android](19-android.md#blocco-19c-secondo-giro) |
| 2026-12-11 | Android, blocco 19c: comandi a tocco sopra il gioco e gamepad, con gli stessi tasti del PC | [Versione Android](19-android.md#blocco-19c) |
| 2026-12-11 | Android, blocco 19b: suono con `AudioTrack`, pausa quando l'app va in secondo piano, schermo acceso | [Versione Android](19-android.md#blocco-19b) |
| 2026-12-11 | Android, blocco 19a: scelta della cartella del gioco con lo Storage Access Framework; scelte del maintainer registrate | [Versione Android](19-android.md#blocco-19a) |
| 2026-12-11 | Analisi della versione Android: cosa c'è, cosa manca, blocchi 19a-19e | [Versione Android](19-android.md) |
| 2026-12-11 | Traduzione del gioco sospesa per decisione del maintainer: le scritte sono poche | [Traduzioni](18-traduzioni.md) |
| 2026-12-11 | Traduzioni, blocco 18a: `--strings` e `--export-csv`, 262 scritte come nel riferimento; scelte del maintainer registrate | [Traduzioni](18-traduzioni.md#blocco-18a-fatto) |
| 2026-12-11 | Pubblicata la pre-release `v0.1.0-test` (tag su 89587a3; zip aggiornato con l'icona, commit 48a3a22). Analisi delle traduzioni: circa 260 stringhe di testo in `TEXTE.IO`, carattere solo maiuscolo senza accenti | [Traduzioni](18-traduzioni.md) |
| 2026-12-11 | Sessione 8: misura di TRAINING e LOAD (8a), scrittura dei file e salvataggi (8b), barra della finestra con suono, volume, pausa e scheda video (8d), zip `0.1.0-test` per Windows pronto in locale (8e, non pubblicato); 172 test | [Sessione 8](17-sessione-8.md#stato-del-lavoro) |
| 2026-12-11 | Sessione 7 conclusa: blocco 7e (suono dello speaker identico al riferimento campione per campione, udibile sul PC) e 7f (tastiera nella finestra, pausa con Esc, sezione Implementazione); 164 test | [Sessione 7](16-sessione-7.md#implementazione) |
| 2026-12-11 | Piano della sessione 8: salvataggio, partita completa, prima versione di prova | [Sessione 8](17-sessione-8.md) |
| 2026-12-11 | Sessione 7, blocco 7d chiuso: una partita lunga con i tasti (gioco, morte, ritorno al menu), frame 0-4600, identica al riferimento sui tre display; nessuna istruzione manca fino al frame 4699 | [Sessione 7](16-sessione-7.md#blocco-7d-chiusura) |
| 2026-12-11 | Sessione 7, blocco 7d fino al primo controllo: tastiera (BIOS, `Game.key`, tasti per frame negli strumenti), ricerche e collisioni, testo, pagina di sfondo; una partita breve con i tasti, frame 0-2000, identica al riferimento sui tre display | [Sessione 7](16-sessione-7.md#stato-del-lavoro) |
| 2026-12-10 | Licenze e marchi, stile del codice | [Licenze e marchi](04-licenze-e-marchi.md), [Stile del codice](05-stile-del-codice.md) |

## In corso

- Nulla: la `0.1.0-test` è pubblicata come pre-release; si aspetta il via per le traduzioni.

## Prossimi passi

1. Android: fatto, pre-release `v0.2.0-test` con l'APK. Prossimi passi da decidere con il maintainer (per esempio un nuovo zip per PC con le novità comuni, Play Store o F-Droid) (vedi [Versione Android](19-android.md#stato-del-lavoro))

## Decisioni aperte

L'elenco completo, con pro e contro, è in [Revisione dell'analisi](03-revisione-analisi.md#5-decisioni-da-prendere).

1. Primo obiettivo: PC prima (consigliato) o Android prima.
2. Audio su Android: `AudioTrack` (consigliato) o Oboe.
3. `minSdk` di Android: 23 (consigliato) o 26.
4. Se e quando fare Ultima VIII, in un repository separato (vedi [Valutazione di Ultima VIII](06-valutazione-ultima8.md)).
