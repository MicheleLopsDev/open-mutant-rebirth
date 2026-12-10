# Revisione dell'analisi

*Scritto il 10 dicembre 2026.* Verifica dell'[Analisi tecnica](02-analisi-tecnica.md) di partenza: cosa è confermato, cosa va corretto, quali progetti esistenti aiutano e quali scelte restano da fare. Le fonti sono i README pubblici dei progetti citati; il loro codice non è ancora stato studiato.

## 1. Cosa è confermato

| Punto dell'analisi | Verifica |
| --- | --- |
| Il gioco gira su una macchina virtuale a bytecode | Confermato. Silmarils la chiamava **ALIS** (*Actor Language Integrated System*), come riporta il progetto `maestun/alis` |
| Bastano `MAIN.IO`, gli altri `.IO`, `CAC40.FIC` e `SOS.FIC`; `METAL.EXE` non serve | Confermato da `metal-mutant-web`, che legge solo questi file |
| Le poche tabelle di `METAL.EXE` (tasti, maschere pixel, pattern dello speaker, palette iniziale, messaggi) si ricostruiscono nel motore | Confermato: `metal-mutant-web` le tiene nel motore, quasi tutte calcolate con formule |
| Tre modalità video VGA, EGA, CGA | Confermato |
| Salvataggio ai moduli di sopravvivenza | Confermato: in piedi sotto il modulo si preme **Shift + Fine** |
| Autosave a ogni nuova scena | Fattibile: `metal-mutant-web` lo fa chiedendo al gioco di salvare all'inizio di ogni scena, esattamente come un modulo di sopravvivenza |
| Esiste un riferimento open source MIT | Confermato: `kznsq/metal-mutant-web` |

## 2. Correzioni e precisazioni

| Nell'analisi | Correzione |
| --- | --- |
| "Licenza permissiva come MIT o GPL" | La GPL non è permissiva. Scelta: **GPLv3** (vedi [Decisioni](01-decisioni.md)) |
| Macchina virtuale "Silmarils" | Si chiama ALIS. Nel codice useremo nomi in inglese chiari (`ScriptInterpreter`, `VmMemory`), con ALIS citato nei documenti |
| Comandi del gioco | Dall'originale: frecce per camminare, arrampicarsi, abbassarsi; Home, PagSu, Fine, PagGiù per le diagonali; Shift per sparare e usare; **F1, F2, F3 per cambiare forma**; Invio e Spazio nei menu; Esc per la pausa. Il pad touch deve coprire tutto questo |
| Tick logico "20-30 Hz" | Da verificare sul motore di riferimento: la frequenza giusta è quella del timer originale, non una scelta nostra |
| "Ultime versioni Android" | Le versioni esatte di Kotlin, Compose Multiplatform, AGP e SDK si fissano nel documento di architettura, verificate quel giorno, e si scrivono nel version catalog |

## 3. Progetti esistenti

| Progetto | Linguaggio | Licenza | Cosa offre |
| --- | --- | --- | --- |
| [kznsq/metal-mutant-web](https://github.com/kznsq/metal-mutant-web) | JavaScript | MIT | Motore di Metal Mutant riscritto routine per routine dal programma originale. Dichiara memoria e schermo identici all'originale, byte per byte, su registrazioni di 3.000 frame in VGA, EGA e CGA. Ha autosave, scelta del video, salvataggi nel browser |
| [maestun/alis](https://github.com/maestun/alis) | C (SDL2) | MIT | Reimplementazione generica della VM ALIS per molti giochi Silmarils (Metal Mutant, Ishar 1-3, Transarctica, Storm Master...). Metal Mutant risulta "Playable" su PC, Atari ST e Amiga |
| [maestun/silm-depack](https://github.com/maestun/silm-depack) | - | MIT | Decompressione degli script Silmarils |
| [skruug/silm-extract](https://github.com/skruug/silm-extract) | - | MIT | Estrazione di sprite, palette e video dai giochi Silmarils |
| [pelotasplus/ishar-remake](https://github.com/pelotasplus/ishar-remake) | Kotlin, Compose Multiplatform | MIT | Remake di Ishar, non un interprete. Utile solo come esempio di progetto KMP |

Il codice MIT si può usare in un progetto GPLv3, conservando la nota di copyright e il testo della licenza MIT originale (vedi [Licenze e marchi](04-licenze-e-marchi.md)).

## 4. Rischi aggiornati

- **Fedeltà**: il rischio più grande dell'analisi (opcode sbagliati) si riduce molto, perché `metal-mutant-web` dichiara un confronto byte per byte con l'originale. Un buon metodo di test è lo stesso: registrare una partita e confrontare memoria e schermo frame per frame.
- **Tempi del game loop**: resta valido quanto scritto nell'analisi. Il tick della VM va separato dal refresh dello schermo e non deve mai bloccare il thread della UI.
- **Diagonali su touch**: resta valido. Il pad deve riconoscere 8 direzioni e servono anche Shift + direzione (per esempio Shift + Fine per salvare).
- **Versioni del gioco**: non sappiamo ancora quante versioni MS-DOS esistono né se i file cambiano tra loro. Serve la copia del maintainer per calcolare le impronte SHA-256 e fissare la versione supportata, come in Z-Machine Rebirth.
- **Marchi**: "Metal Mutant" e "Silmarils" non sono liberi. Vedi [Licenze e marchi](04-licenze-e-marchi.md).

## 5. Decisioni da prendere

### 5.1 Come usare i progetti di riferimento

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. Porting guidato da `metal-mutant-web`** (consigliata): riscrivere in Kotlin, file per file, il motore JavaScript, con la nota MIT | Il più rapido e il più sicuro; fedeltà già verificata; un solo gioco, codice più piccolo | Il nostro codice dipende dalle scelte di struttura di un altro progetto; serve citare la fonte in ogni file portato |
| B. Scrittura da zero, con i riferimenti usati solo come documentazione e per i test | Codice tutto nostro, strutturato come vogliamo | Molto più lento; ogni opcode va capito e riverificato |
| C. Motore ALIS generico a partire da `maestun/alis` | Apre la strada a Ishar, Transarctica e altri giochi Silmarils | Molto più ambizioso; C più difficile da portare in Kotlin leggibile; esce dall'obiettivo del progetto |

### 5.2 Primo obiettivo

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. PC prima** (consigliata, come la roadmap) | Debug più comodo, niente installazioni sul telefono a ogni prova | Il telefono arriva dopo |
| B. Android prima | Si gioca subito sul telefono | Prove più lente |

In entrambi i casi il motore sta nel modulo comune fin dal primo giorno.

### 5.3 Audio su Android

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. `AudioTrack`** (consigliata) | API standard, niente codice nativo, basta per un PC speaker | Latenza un po' più alta |
| B. Oboe | Latenza minima | Richiede NDK e C++: contro la regola della semplicità |

### 5.4 `minSdk` di Android

| Opzione | Pro | Contro |
| --- | --- | --- |
| **A. 23 (Android 6)** (consigliata, come Z-Machine Rebirth) | Massima compatibilità | Qualche controllo di versione in più |
| B. 26 (Android 8) | API più comode | Esclude dispositivi vecchi |

### 5.5 Versione del gioco supportata

Serve sapere da dove arriva la copia del maintainer (dischetti originali, archivio) per calcolare le impronte e scrivere nel README dove procurarsi il gioco. Al momento Metal Mutant non risulta in vendita sui negozi digitali (su GOG è solo nella lista dei desideri).
