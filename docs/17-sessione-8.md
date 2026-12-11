# Sessione 8: salvataggio, partita completa e prima versione di prova

*Scritto l'11 dicembre 2026. È solo il piano: il codice si scrive dopo il via del maintainer.* Dopo la sessione 7 l'introduzione, il menu e il primo tratto di gioco girano identici al riferimento, con il suono e la tastiera nella finestra del PC. Questa sessione porta quello che serve per giocare davvero sul PC e prepara la prima versione di prova da pubblicare.

Come le sessioni 6 e 7 è divisa in **blocchi brevi**: un obiettivo e un punto di controllo per blocco, poi un resoconto breve e l'attesa del via.

## 1. Cosa manca

Delle istruzioni del riferimento ne mancano 36, nessuna usata finora:

| Gruppo | Codici | Quando servono |
| --- | --- | --- |
| Scrittura dei file | `0x72` `create_empty`, `0x73` `delete_file`, `0x75`, `0x76`, `0x78` (scrittura), modi di apertura `0xe00` | Salvare e caricare una partita (LOAD nel menu) |
| Testo battuto | `0xb0`, `0xb1` | Il nome del salvataggio, forse i codici |
| Telecamera | `0x38` `camera_move`, `0x39` `camera_to` | Probabilmente nei livelli che scorrono |
| Disegno | `0x79` `plot`, `0x7c` `box`, `0x7d`-`0x81`, `0xad` | Da misurare |
| Puntatore e mouse | `0x84`-`0x88` | Da misurare; il gioco si usa da tastiera |
| Driver e valori ignorati | `0xae`, `0xaf`, `0x82`, `0xbb`, `0xc8`, `0xc9`, `0xcd`, `0xce`, `0xd3`-`0xd6`, `0xd9`, `0xda` | Da misurare |

Per sapere quali servono davvero si misura, come nelle sessioni 6 e 7, con partite più lunghe nel riferimento (tasti dati per frame), anche oltre il primo livello. Una partita lunga a mano è difficile; il primo blocco prova anche il menu TRAINING, che forse porta più in fretta ai livelli successivi.

## 2. Blocchi

| Blocco | Obiettivo | Punto di controllo |
| --- | --- | --- |
| 8a | Misura: partite più lunghe nel riferimento (TRAINING, LOAD, più livelli), elenco delle istruzioni che servono | Elenco nel documento, con il primo frame di ognuna |
| 8b | Salvataggio e caricamento: scrittura dei file, modi di apertura, testo battuto (`type_text` di `game.js`); i file salvati nella cartella dei dati dell'utente, mai in quella del gioco | Un salvataggio fatto da noi è identico byte per byte a quello del riferimento e si ricarica |
| 8c | Le istruzioni misurate in 8a (telecamera, disegno, altro) | Le partite lunghe identiche al riferimento sui tre display |
| 8d | La finestra del PC: muto e volume, pausa, scelta del display (EGA, CGA, VGA) nelle impostazioni (`java.util.Properties`) | Prova a mano sul PC del maintainer |
| 8e | Prima versione di prova `0.1.0-test`: zip portabile per Windows con Java incluso (`jpackage`, Temurin 21), note brevi e SHA-256, come per Z-Machine Rebirth | Lo zip parte su un PC senza Java; release su GitHub solo con l'ok scritto del maintainer |

Android (tocco al posto della tastiera, suono con `AudioTrack`) resta per la sessione dopo, come deciso: prima il PC.

## 3. Punti di attenzione

- **Salvataggi**: il gioco scrive nella sua cartella; da noi i file vanno nella cartella dei dati dell'utente, perché la cartella del gioco può essere di sola lettura e i file originali non si toccano mai.
- **Pausa con Esc**: oggi la pausa ferma anche lo schermo e il suono, come sull'originale; va bene, ma la finestra deve restare chiudibile.
- **Registrazioni**: le partite lunghe occupano molto (circa 0,8 MB per frame sui tre display). Si registrano solo gli intervalli che il blocco controlla.

## 4. Scelte del maintainer

Decise l'11 dicembre 2026 (vedi [Decisioni](01-decisioni.md)):

1. La prima versione di prova esce alla fine di questa sessione, prima di Android.
2. Il blocco 8d (muto, volume, pausa, scelta del display) si fa prima dello zip della versione di prova.
