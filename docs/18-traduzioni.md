# Traduzioni

*Scritto l'11 dicembre 2026. È solo l'analisi: il codice si scrive dopo il via del maintainer.* Il maintainer chiede di tradurre le scritte del gioco come per Zork in Z-Machine Rebirth: un pacchetto esterno, l'inglese come lingua predefinita e la traduzione scelta nelle impostazioni, se le stringhe si possono recuperare.

## 1. Lo schema di Z-Machine Rebirth

Da riprendere così com'è (vedi `zmachine-rebirth/docs/30-pacchetti-traduzione.md` e `38-regole-generali-e-traduzioni.md`):

- **Il file del gioco non si tocca.** L'interprete sostituisce il testo mentre lo stampa; quello che manca resta in inglese.
- **Pacchetto zip separato**, per gioco, lingua e versione (`zork1-it-3.zip`), con `pack.json` (gioco, versione, lingua, versione del pacchetto, autori), `strings_<lingua>.json`, `LEGGIMI.txt` e `LICENSE.txt`. È uno zip normale, senza password.
- **Dove sta:** in un repository separato, come asset di una release. Un `index.json` elenca i pacchetti con l'impronta SHA-256, e l'app installa solo se l'impronta coincide. Si può anche importare il pacchetto a mano.
- **Strumenti:** `tools-extractor --strings` estrae i testi dai file dell'utente; `--export-csv` prepara il foglio, con la bozza fatta con Google Fogli; `--import-csv` lo rilegge; `--pack` e `--index` preparano la pubblicazione.
- **Nell'app non c'è mai il testo del gioco**, né inglese né tradotto.

## 2. Dove stanno le scritte di Metal Mutant

Le ho misurate con il motore di riferimento, giocando (START, TRAINING, LOAD) e caricando a una a una tutte le classi.

| Scritta | Com'è fatta | Si traduce? |
| --- | --- | --- |
| Messaggi del pannello in basso ("WELCOME TO KRONOX", schede dei nemici, cataloghi KYO, domande sì/no, esame del PROWLER, banca dati SILMACOM) | **Testo**: stringhe con lo zero finale nella classe `TEXTE.IO`, stampate da `0xb7`/`0xb9` lettera per lettera con le immagini di un carattere del gioco | Sì |
| "POWER", "SCORE:", i numeri | Testo, nella classe `CONSOLE.IO` | Sì (due parole) |
| Pulsanti del menu (START, TRAINING, LOAD, INFO), titolo, schermata dei crediti | **Immagini** | No, senza ridisegnare la grafica, che non si fa (doc 04) |

- **Quante:** circa **260 stringhe** in `TEXTE.IO`, 7000 caratteri in tutto. Le più lunghe hanno 43 caratteri; la maggior parte ne ha tra 20 e 40.
- **Esempi:** `WELCOME TO KRONOX`, `THE TEMPERATURE IS 35 DEGREES`, `NAME:DJABAME   RANK:30`, `DO YOU WISH TO OPEN THIS GATE ?`, `TO SAVE THE GAME  YOU MUST CONNECT`.
- **Il carattere del gioco** ha 48 immagini, dai codici 44 a 91: maiuscole, cifre, `, - . / : ; < = > ? @ [` e lo spazio. Non ci sono minuscole né lettere accentate.
- Alcuni segni hanno un disegno diverso dal codice ASCII:
  - `;` è l'apostrofo (`I;M SCARED`);
  - `=` è il trattino (`ARMOUR=PLATED`, `AK=48`);
  - `@` sembra il punto (`LOADING IN PROGRESS@@@`, `INC@`).

  Va controllato guardando le immagini del carattere.
- **Alcune frasi si compongono a pezzi:** la stringa fissa più un numero o un nome (`NUMBER OF UNITS TO DESTROY : `, `WELCOME TO LEVEL `, `RESULT OF THE TEST : ` … ` OUT OF 6`).
- **C'è una protezione dalla copia:** "TAKE THE BACK OF THE METAL MUTANT BOX", poi la parola di una riga. La traduzione della domanda va bene; la parola da battere resta quella della scatola.

## 3. Come si sostituirebbero

- **Nel motore:** la stampa passa tutta da `ViewStatements.outputString` (`_output_string` del riferimento). Prima di stampare si cerca la stringa del buffer nella traduzione e si stampano le lettere tradotte. Senza traduzione il motore resta identico al riferimento, e i confronti non cambiano.
- **Chiave:** consiglio **il testo inglese**, non l'indirizzo come in Zork. Qui la versione del gioco è una sola, riconosciuta dalle impronte. Il testo è stabile e più facile da leggere nel foglio, e anche le frasi uguali in punti diversi si traducono una volta sola.
  - Per i pezzi composti si traduce il pezzo fisso, che arriva al buffer da solo, se la misura lo conferma.
  - Se non lo conferma, si usa una regola "inizia con".
- **Accenti:** il carattere non li ha. La regola consigliata è scrivere in maiuscolo con l'apostrofo, come sulle vecchie scritte: `E'`, `PIU'`, `CITTA'`. `--import-csv` controlla che ogni lettera esista nel carattere e converte da solo `È → E'`, `à → A'`, apostrofo → `;`, trattino → `=`.
  - L'alternativa è disegnare noi le lettere accentate in stile simile, ma va contro la regola di non imitare la grafica del gioco: la sconsiglio.
- **Lunghezza:** il pannello mostra al massimo una riga di circa 43 caratteri. `--import-csv` segnala ogni traduzione più lunga del massimo; il limite esatto si misura in 18b.
- **Impostazioni:** nella barra della finestra un pulsante **Lingua** (Inglese / Italiano, se il pacchetto c'è). La scelta sta in `settings.properties`; il pacchetto sta nella cartella dei dati, in `translations/metal-mutant/`. Cambiando lingua il gioco non riparte: il testo nuovo compare alla prossima scritta.

## 4. Blocchi proposti

| Blocco | Obiettivo | Punto di controllo |
| --- | --- | --- |
| 18a | `tools-extractor --strings`: estrae le stringhe di `TEXTE.IO` e `CONSOLE.IO` dai file dell'utente, con la classe, la posizione e i vicini come contesto; immagini del carattere per confermare `;`, `=`, `@` | Le stesse 260 stringhe circa trovate con il riferimento |
| 18b | La traduzione nel motore: ricerca nella stampa, conversione dei segni, misura della lunghezza massima del pannello | Senza traduzione i confronti restano identici; con una traduzione di prova la schermata mostra il testo nuovo |
| 18c | Il pacchetto: `pack.json`, `strings_it.json`, lettura e verifica (gioco e versione), **Lingua** nella barra, importazione a mano | Pacchetto di prova installato e scelto nella finestra |
| 18d | Il foglio (`--export-csv`, bozza con Google Fogli del maintainer) e la revisione in italiano con il glossario (KRONOX, KYO, PROWLER restano come sono); `--import-csv` con il controllo di caratteri e lunghezze | Tutte le stringhe tradotte e nei limiti; prova giocando |
| 18e | `--pack`, `--index`, repository delle traduzioni, `LEGGIMI` e `LICENSE` | Il pacchetto si scarica e si installa dall'app; pubblicazione solo con l'ok scritto del maintainer |

## 5. Scelte per il maintainer

1. **Repository dei pacchetti:** un nuovo `open-mutant-rebirth-translations` (consigliato: stesso schema, giochi separati) o quello di Zork.
2. **Chiave:** il testo inglese (consigliato) o l'indirizzo come in Zork.
3. **Accenti:** apostrofo dopo la vocale, `E'` (consigliato), o lettere senza accento.
4. **Scaricamento dall'app** già in 18e, come in Zork (consigliato), o per ora solo l'importazione a mano.
