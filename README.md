# Open Mutant Rebirth

Reimplementazione open source in Kotlin del motore di **Metal Mutant** (Silmarils, 1991), per giocare con i propri file originali su Android e PC, con comandi moderni e salvataggi automatici.

*An open source Kotlin reimplementation of the Metal Mutant (Silmarils, 1991) engine, to play your own copy of the original game on Android and PC. No game files included.*

> **Stato del progetto:** fase 0, scheletro del progetto. Il motore non è ancora iniziato.
> A che punto siamo: [Stato del progetto](docs/00-stato.md). La documentazione completa è nella cartella [`docs/`](docs/README.md).

---

## Cos'è

Metal Mutant è un action-adventure del 1991 in cui il giocatore guida un robot capace di trasformarsi in tre forme (Cyborg, Dino e Tank) sul pianeta Kronox. Il gioco non è scritto tutto in Assembly: gira su una **macchina virtuale a bytecode** creata da Silmarils, chiamata **ALIS** (*Actor Language Integrated System*).

Open Mutant Rebirth riscrive quella macchina virtuale in Kotlin, con l'approccio di ScummVM:

- **nessuna emulazione** del PC o di MS-DOS: si reimplementa il motore del gioco, non il processore;
- **gli script, la grafica e i suoni sono quelli originali**, letti dai file del giocatore;
- **comandi moderni**: tastiera e gamepad su PC, pad touch a 8 direzioni su Android, con i tasti per le tre forme;
- **salvataggio automatico** a ogni nuova scena, oltre ai salvataggi originali ai moduli di sopravvivenza;
- **pixel nitidi** con scalatura intera e scelta tra VGA, EGA e CGA;
- **traduzioni facoltative** dei messaggi del gioco tramite file esterni.

## Cosa NON contiene

Questo progetto **non include nessun file del gioco**: né script, né grafica, né suoni, né l'eseguibile originale. Contiene solo il codice del motore, scritto da zero.

Per giocare devi procurarti la versione originale per MS-DOS e indicare all'app la cartella che contiene i suoi file (`MAIN.IO` e gli altri `.IO`, `CAC40.FIC`, `SOS.FIC`). `METAL.EXE` non serve. La versione supportata è quella MS-DOS inglese descritta in [Versione del gioco](docs/07-versione-del-gioco.md).

"Metal Mutant" e "Silmarils" sono marchi dei rispettivi proprietari. Open Mutant Rebirth è un progetto indipendente, non affiliato né approvato da loro. Dettagli in [Licenze e marchi](docs/04-licenze-e-marchi.md).

> **Esclusione di responsabilità.** Open Mutant Rebirth non distribuisce file di gioco e non si assume alcuna responsabilità sui file che ti procuri, né sulla loro provenienza, liceità o sicurezza.

## Piattaforme

| Piattaforma | Stato |
| --- | --- |
| PC (Windows, macOS, Linux) | Primo banco di prova, come nella roadmap |
| Android | Obiettivo principale, con HUD touch |

## Tecnologie

- **Kotlin Multiplatform**, con il motore in un modulo di Kotlin puro
- **Compose Multiplatform** per l'interfaccia (Jetpack Compose su Android, Compose Desktop su PC)
- **Gradle Kotlin DSL** e *version catalog* (`gradle/libs.versions.toml`)
- Progetto pensato per **Android Studio**: si apre, si compila e si esegue da lì
- **Codice semplice e leggibile**, poche dipendenze, ultime versioni stabili delle librerie

## Struttura prevista

| Modulo | Ruolo |
| --- | --- |
| `:engine-alis` | Motore in Kotlin puro: file del gioco, memoria, interprete ALIS, scheduler, framebuffer 320x200, sintesi audio |
| `:content-pack` | Riconoscimento dei file del gioco e pacchetti di traduzione |
| `:shared-ui` | Interfaccia Compose comune: schermata di gioco, menu, impostazioni, autosave |
| `:desktop` | App per PC: finestra, scelta della cartella, audio, tastiera |
| `:app` | App Android: scelta della cartella del gioco, audio, HUD touch |
| `:tools-extractor` | Strumenti per il PC: verifica dei file e confronto con il motore di riferimento |

Dettagli in [Architettura](docs/08-architettura.md).

## Aprire il progetto

1. Clona il repository.
2. In Android Studio scegli **File > Open** e seleziona la cartella del progetto.
3. Attendi la sincronizzazione di Gradle (serve JDK 17 o superiore; quello incluso in Android Studio va bene).
4. Per il PC, che viene prima: scegli la configurazione **desktop** (task `:desktop:run`). Per il telefono o l'emulatore: la configurazione `app`.

## Documentazione

| Documento | Contenuto |
| --- | --- |
| [Stato del progetto](docs/00-stato.md) | A che punto siamo, prossimi passi, decisioni aperte |
| [Decisioni](docs/01-decisioni.md) | Le scelte già prese e quelle ancora aperte |
| [Analisi tecnica](docs/02-analisi-tecnica.md) | Il documento di partenza: gioco originale, architettura, roadmap |
| [Revisione dell'analisi](docs/03-revisione-analisi.md) | Verifiche, correzioni e progetti esistenti da usare come riferimento |
| [Licenze e marchi](docs/04-licenze-e-marchi.md) | Cosa è libero, cosa no, e cosa ne consegue |
| [Stile del codice](docs/05-stile-del-codice.md) | Come scriviamo il codice e i commenti |
| [Versione del gioco](docs/07-versione-del-gioco.md) | La copia supportata, i file necessari, le impronte SHA-256 |
| [Architettura](docs/08-architettura.md) | Moduli, versioni, porting, verifica, piano a fasi |
| [Sessione 1](docs/09-sessione-1-importazione.md) | Classi, risorse e test della prima sessione di sviluppo |
| [Sessione 2](docs/10-sessione-2-memoria.md) | Classi, risorse e test della prima parte della fase 1: memoria, tabelle, ambiente DOS |
| [Sessione 3](docs/11-sessione-3-avvio.md) | Classi, risorse e test della seconda parte della fase 1: avvio completo fino alla prima passata |
| [Fase 2](docs/12-fase-2-interprete.md) | Interprete e istruzioni: divisione in sessioni e verifica passata per passata |
| [Sessione 4](docs/13-sessione-4-interprete.md) | Classi, risorse e test della prima sessione della fase 2: interprete, flusso ed espressioni |
| [Sessione 5](docs/14-sessione-5-fine-del-frame.md) | Classi, risorse e test della seconda sessione della fase 2: fine del frame, disegno e ciclo del gioco |
| [Valutazione di Ultima VIII](docs/06-valutazione-ultima8.md) | Difficoltà di un eventuale porting di Ultima VIII: Pagan |

## Contribuire

Il codice vuole essere **un esempio per chi inizia a programmare in Kotlin**: semplice da seguire, con poche astrazioni e pochi commenti, solo dove spiegano un perché. Vedi [Stile del codice](docs/05-stile-del-codice.md).

Il progetto è nella fase di analisi. Le proposte sono benvenute tramite *issue*. Prima di proporre codice, leggi [Decisioni](docs/01-decisioni.md) e [Revisione dell'analisi](docs/03-revisione-analisi.md).

## Licenza

GPLv3, come ScummVM. Vedi [Licenze e marchi](docs/04-licenze-e-marchi.md).

## Ringraziamenti

- Silmarils, per aver creato Metal Mutant e il motore ALIS.
- Gli autori di [metal-mutant-web](https://github.com/kznsq/metal-mutant-web) e di [ALIS](https://github.com/maestun/alis), per il lavoro di reverse engineering pubblicato sotto licenza MIT.
