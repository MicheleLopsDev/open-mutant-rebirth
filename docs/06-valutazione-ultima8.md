# Valutazione: Ultima VIII: Pagan come ultimo passo

*Scritto il 10 dicembre 2026.* Il maintainer chiede quanto sarebbe difficile aggiungere Ultima VIII: Pagan (Origin, 1994), un gioco più facile da reperire di Metal Mutant, come ultimo passo del progetto.

## 1. Il gioco e dove si trova

- **Reperibilità**: *Ultima 8 Gold Edition* è in vendita su [GOG](https://www.gog.com/en/game/ultima_8_gold_edition), con la versione MS-DOS originale. Molto più facile di Metal Mutant, che non è in vendita sui negozi digitali.
- **Il motore non ha niente in comune con ALIS**: Origin usava un proprio motore isometrico con una macchina virtuale chiamata *Usecode*. Nulla del lavoro su Metal Mutant si riusa, tranne l'impostazione del progetto (moduli, interfaccia, input, audio di base).

## 2. Riferimenti esistenti

| Progetto | Linguaggio | Licenza | Note |
| --- | --- | --- | --- |
| Motore `ultima8` di ScummVM | C++ | GPLv3 o successive | Discende da Pentagram. Gioca Ultima 8 e i due Crusader, che usano lo stesso motore. Compatibile con la nostra GPLv3 |
| Pentagram | C++ | GPLv2 o successive | Progetto storico, confluito in ScummVM |

**Attenzione**: ScummVM esiste già su Android e su PC e fa già giocare Ultima 8. Un porting in Kotlin avrebbe valore come progetto didattico e per un'interfaccia touch pensata apposta, non perché il gioco oggi sia ingiocabile.

## 3. Dimensione, misurata sul codice di ScummVM

| Parte | Righe C++ | Cosa contiene |
| --- | --- | --- |
| Mondo | 33.000 | Oggetti, attori, combattimento, fisica, gravità, ordinamento isometrico, percorsi |
| Interfaccia (gump) | 15.500 | Inventario, libri, dialoghi, menu, barre, mappa |
| Grafica | 8.800 | Shape, palette, animazioni, filmati |
| Usecode | 7.000 | La VM degli script e le centinaia di funzioni native (*intrinsics*) che il gioco chiama |
| Varie, kernel, file, conversione | 11.000 | Processi, archivi Flex, conversione dei formati Crusader |
| Audio | 3.700 | Effetti, parlato compresso (Sonarc), musica XMIDI |
| Giochi, configurazione | 2.900 | Avvio, rilevamento delle versioni |
| **Totale** | **circa 85.000** | Di cui una parte (stimata un quarto) solo per Crusader |

A questo si aggiunge quello che ScummVM fornisce già e che noi dovremmo rifare: il lettore e il sintetizzatore della musica MIDI, l'emulazione AdLib, i salvataggi, la gestione delle finestre.

## 4. Confronto

| | Metal Mutant (porting di `metal-mutant-web`) | Ultima 8 (porting da ScummVM) |
| --- | --- | --- |
| Codice da riscrivere | circa 11.000 righe | circa 60-65.000 righe solo per Ultima 8 |
| Tipo di gioco | Azione a schermate fisse 320x200 | Mondo isometrico continuo, inventario, dialoghi, combattimento |
| Audio | PC speaker, si sintetizza in poche centinaia di righe | Musica MIDI (serve un sintetizzatore: su PC c'è `javax.sound.midi`, su Android non esiste un sintetizzatore software pronto senza codice nativo), effetti e parlato |
| Interfaccia touch | Pad a 8 direzioni e pochi tasti | Il gioco è pensato per il mouse: trascinare oggetti, aprire contenitori, cliccare su persone. Sul telefono va ripensata |
| Fedeltà | Riferimento verificato byte per byte | ScummVM è maturo ma non ha un confronto di questo tipo |
| Difficoltà relativa | 1 | circa 6-8 volte |

## 5. Valutazione

- **Fattibile, ma è un progetto più grande di tutto Metal Mutant messo insieme**, da affrontare dopo, con calma.
- **Non conviene come "ultimo passo" dello stesso repository**: il motore è completamente diverso e appesantirebbe un progetto nato su ALIS. Meglio un **repository separato**, che riusa le regole, l'impostazione di Gradle e il modo di lavorare.
- **I punti più difficili**: le centinaia di intrinsics dell'Usecode (ognuna va capita e provata), l'ordinamento degli oggetti nella vista isometrica, la musica MIDI su Android e l'interfaccia touch.
- **Un buon ordine**, se si fa: prima un visualizzatore di mappe e shape su PC (si vede presto qualcosa), poi la VM Usecode, poi il movimento dell'Avatar, poi interfaccia, combattimento e audio.

## 6. Decisione aperta

Se e quando fare Ultima 8, e se in un repository separato (consigliato). Non cambia nulla delle scelte su Metal Mutant.

## Fonti

- [ScummVM, motore ultima8](https://github.com/scummvm/scummvm/tree/master/engines/ultima/ultima8)
- [Ultima 8 Gold Edition su GOG](https://www.gog.com/en/game/ultima_8_gold_edition)
