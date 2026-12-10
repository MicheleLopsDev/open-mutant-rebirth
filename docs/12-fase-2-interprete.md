# Fase 2: interprete e istruzioni

*Scritto il 10 dicembre 2026.* Analisi della fase 2 del [piano](08-architettura.md#6-piano-a-fasi): l'interprete degli script e le istruzioni, cioè `vm.js` e i file `ops_*.js` di `metal-mutant-web` (circa 5.000 righe di JavaScript). Qui si decide come dividerla in sessioni, ognuna verificabile byte per byte con il riferimento.

## 1. Come gira il gioco nel riferimento

`game.js` ripete, frame dopo frame, quello che fa lo scheduler dell'originale (`Game.step`):

1. **Una passata degli script** (`script_pass` in `vm.js`): si percorre la lista degli oggetti a partire dall'oggetto 0; per ognuno `object_turn` esegue lo script degli eventi, lo script principale (dal punto in cui si era fermato) e lo script di ogni frame. L'interprete (`run_script`) legge un codice d'istruzione alla volta e chiama il suo gestore; le istruzioni valutano espressioni con il valutatore (`evaluate`, `eval_item`).
2. **L'attesa del frame**: interrupt del timer finché il contatore `cs:[0x513]` arriva a `cs:[0x512]` (già portati nella sessione 3).
3. **La fine del frame** (`frame_end.js`, con il disegno in `render.js`): aggiorna i nodi di visualizzazione di ogni vista e ridisegna lo schermo. Scrive molta memoria del motore, non solo i pixel.

Fra un frame e l'altro arrivano gli interrupt della tastiera (`Game.key`).

## 2. Cosa usano i primi frame

Ho fatto girare il riferimento sui file del maintainer registrando le istruzioni eseguite. Nei primi 300 frame dell'introduzione, senza tasti, si usano 30 istruzioni e 27 codici di espressione.

| Frame | Istruzioni nuove fuori da flusso ed espressioni |
| --- | --- |
| 0 | `0x46` definisci vista, `0xbc` palette di base, `0xcf` priorità, `0xd7` blocco della palette, `0x42` (fine turno) |
| 1, 2 | nessuna: solo quelle del frame 0 |
| 3 | cambio di livello (`0x45`), creazione di oggetti, viste, palette, messaggi, font, e l'espressione `0x9c` (un file esiste?) |
| 4-300 | poche altre: nodi di visualizzazione (`0x49`, `0x4b`), `0xa7`, e dal frame 186 un tono (`0x6d`) |

## 3. La fine del frame serve già per confrontare?

**Non per confrontare le passate.** Se il riferimento registra la memoria **prima e dopo ogni passata degli script**, si può far partire la nostra passata dallo stato del riferimento e confrontare il risultato con lo stato dopo. Così ogni passata si verifica da sola, anche senza aver portato la fine del frame, e un errore si vede nel frame esatto in cui nasce.

Lo stato da registrare oltre alla memoria è piccolo: i registri della VM (`es` è quello che conta fra una passata e l'altra), il contatore del timer e la palette inviata (`vm.dac`). Le immagini da 2 MB sono quasi tutte zeri: compresse con gzip (Node `zlib`, Java `java.util.zip`, entrambe librerie standard) occupano circa 100 KB.

**La fine del frame serve invece per l'avvio continuo**, cioè per far girare il nostro motore da solo dall'avvio al frame N. Per questo ha una sessione propria; dopo di essa il confronto può essere anche "dall'avvio", senza ripartire dallo stato del riferimento.

Gli interrupt sono già portati (sessione 3): bastano per l'attesa del frame.

## 4. Divisione in sessioni

| Sessione | Cosa | File del riferimento | Si verifica |
| --- | --- | --- | --- |
| **4** | Interprete e scheduler, flusso, espressioni, e le cinque istruzioni del frame 0 | `vm.js` (VM, `run_script`, valutatore, `script_pass`, `object_turn`), `ops_flow.js`, `ops_expr.js`; da `ops_view.js` `define_view`, `base_palette`, `priority`, `palette_lock`; da `ops_objects.js` `0x42` | Le passate dei frame 0, 1 e 2, ognuna dallo stato del riferimento, per EGA, CGA e VGA; la passata 0 anche dal nostro avvio |
| 5 | Fine del frame e disegno, ciclo del gioco | `frame_end.js`, `render.js`, `game.js` (`step`, `tick`) | Le fini dei frame 0-2 dallo stato del riferimento; poi i frame 0-2 dall'avvio, senza aiuti, compresa la memoria video EGA |
| 6 | Oggetti, vita, ricerca, viste | `ops_objects.js`, il resto di `ops_life.js`, `ops_search.js`, il resto di `ops_view.js`, la ricerca dei file di `ops_io.js` | Le passate dell'introduzione senza tasti, frame dopo frame, fino al primo frame che usa l'audio o i file (circa 180 frame) |
| 7 | Suono, file, mouse, tastiera | il resto di `ops_io.js` | L'introduzione senza tasti per 300 frame dall'avvio, poi una partita breve con i tasti (`parse_keys` del riferimento) |

Ogni sessione ha prima la sua lista di classi e risorse (`docs/NN-sessione-N-*.md`), poi il codice, il confronto e la sezione Implementazione.

## 5. Metodo di verifica

- `dump-reference.mjs` si allarga con le **registrazioni delle passate**: per ogni display e per i frame chiesti salva la memoria prima e dopo la passata (gzip) e un JSON con i registri e la palette. Le registrazioni stanno in `games/metal-mutant/reference/`, fuori da git.
- `:tools-extractor` ha un comando e un test per ogni tipo di confronto (`--compare-pass`, più avanti `--compare-frame`). Il test non fa nulla se `local.properties` non indica le cartelle.
- Prima senza tasti (introduzione), poi con tasti dati per frame, come fa `parse_keys` del riferimento.

## 6. Rischi

- **Interi**: come nelle sessioni 2 e 3. In più qui ci sono moltiplicazioni a 32 bit e la divisione con segno dell'80286 con il gestore che dimezza il dividendo (`_idiv`): da portare con `Long`.
- **Tabelle dei gestori**: nel riferimento l'ultimo modulo che registra un codice vince (per esempio `0xe0`, `0xe2`, `0xe4` di `ops_expr` sostituiscono quelli di `ops_flow`). Qui le tabelle si costruiscono a mano in un posto solo; le ho ricavate dal riferimento in esecuzione.
- **Stato fuori dalla memoria**: palette inviata, testo su console, registro dei suoni, file aperti. Va confrontato anche quello, non solo la memoria.
- **`frame_end.js` e `render.js`** sono la parte più lunga e più legata ai dettagli dell'hardware EGA: per questo hanno una sessione da soli.
- **Dimensione delle registrazioni**: con gzip 300 frame per tre display stanno sotto i 200 MB; se serve si registrano solo i frame scelti.
