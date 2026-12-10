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

#### Dati misurati il 10 dicembre 2026

| | `metal-mutant-web` | `maestun/alis` |
| --- | --- | --- |
| Linguaggio | JavaScript | C (SDL1/SDL2, Atari) |
| Dimensione del motore | circa 10.800 righe in 19 file | circa 75.600 righe; per il solo PC, senza Atari e 3D, circa 30-40.000 |
| File più grandi | rendering 1.400, opcode di vista 1.300, input/output 1.350, oggetti 1.300 | opcode 13.800, immagini 7.800, motore 3D di Deus 5.000, sistema 2.600 |
| Giochi | Solo Metal Mutant | 20 giochi Silmarils, da Manhattan Dealers (1987) a Deus (1996) |
| Fedeltà su Metal Mutant | Dichiarata identica all'originale, byte per byte, su 3.000 frame in VGA, EGA e CGA | "Playable": giocabile, nessun difetto grave trovato, non verificato fino in fondo |
| Audio | Solo PC speaker | PC speaker, campioni, musica a tracker, emulatore AdLib (OPL), video FLI |
| Ultimo aggiornamento | ottobre 2026 | ottobre 2026 |

#### Le versioni di ALIS

ALIS non è un motore unico: ogni generazione cambia memoria, contesto degli script e sprite. `maestun/alis` lo gestisce con molti controlli sul numero di versione e sul gioco.

| Versione | Giochi |
| --- | --- |
| 1.x | Manhattan Dealers, Mad Show, Windsurf Willy, Targhan, Le Fétiche Maya, Colorado |
| **2.x** | **Metal Mutant**, Starblade, Storm Master, Crystals of Arborea, Boston Bomb Club, Bunny Bricks, Transarctica, Ishar 1 e 2 |
| 3.x | Ishar 3, Robinson's Requiem (con motore 3D) |
| 4.x e oltre | Deus, Time Warriors e altri, in gran parte non funzionanti nemmeno in `maestun/alis` |

Metal Mutant è nella generazione 2.x, la stessa di Ishar 1 e 2 e di Transarctica: estendere il motore a quella famiglia è realistico, mentre 3.x e successive sono un progetto a sé.

#### Quanto è difficile un motore ALIS generico

Rispetto al porting di `metal-mutant-web` serve in più:

1. **Tre o quattro volte il codice**: circa 30-40.000 righe di C da capire e riscrivere, contro circa 11.000 di JavaScript.
2. **Le differenze tra versioni**: ogni opcode e ogni struttura possono cambiare tra 1.x, 2.x e 3.x; il codice C le gestisce con condizioni sparse ovunque, difficili da rendere leggibili.
3. **Audio molto più ricco**: gli altri giochi usano campioni, musica e la scheda AdLib, che richiede un emulatore OPL (in Kotlin non ne esiste uno pronto e collaudato).
4. **Formati in più**: compressione degli script in più varianti, video FLI, file big endian delle versioni Atari e Amiga.
5. **Fedeltà da verificare da soli**: `maestun/alis` non dichiara un confronto byte per byte, quindi per ogni gioco servono prove complete.
6. **Un file originale per ogni gioco** da procurarsi e verificare.

In sintesi: il porting di `metal-mutant-web` è un progetto da una persona, con un traguardo chiaro; un ALIS generico completo è un progetto da anni, come quello di `maestun/alis`, che ha più autori.

#### Opzioni

| Opzione | Pro | Contro |
| --- | --- | --- |
| A. Porting guidato da `metal-mutant-web`, solo Metal Mutant | Il più rapido e il più sicuro; fedeltà già verificata | Struttura legata a un solo gioco; estenderlo dopo richiede di riorganizzare |
| B. Scrittura da zero, con i riferimenti usati solo come documentazione e per i test | Codice tutto nostro | Molto più lento; ogni opcode va capito e riverificato |
| C. Motore ALIS generico, a partire da `maestun/alis` | Tutti i giochi Silmarils | Tre o quattro volte il lavoro, audio AdLib, versioni diverse, fedeltà da verificare; Metal Mutant arriva molto più tardi |
| **D. Ibrida** (consigliata): porting di `metal-mutant-web`, ma con un motore ALIS 2.x separato dai dati del gioco, e `maestun/alis` come riferimento | Metal Mutant giocabile presto e fedele; nome e struttura pronti per Ishar 1-2, Transarctica e gli altri 2.x, uno alla volta | Un po' più di lavoro di progettazione all'inizio; ogni nuovo gioco resta un lavoro a parte (audio, verifiche) |

Con l'opzione D il motore si chiamerebbe per quello che è (per esempio `:alis-vm` invece di `:core-vm`), le poche tabelle specifiche di Metal Mutant starebbero in un file di dati per gioco, e le parti che `metal-mutant-web` scrive solo per Metal Mutant verrebbero segnate per il confronto con `maestun/alis`.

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
