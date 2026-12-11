# Licenze e marchi

*Aggiornato al 10 dicembre 2026. Questo documento non è una consulenza legale.*

> Il progetto non distribuisce file di gioco e non si assume alcuna responsabilità sui file che gli utenti si procurano.

## 1. Il progetto

Open Mutant Rebirth è distribuito sotto **GPLv3**, come ScummVM. Chi modifica e ridistribuisce il progetto deve rilasciare anche il proprio codice sotto la stessa licenza. Ogni versione pubblicata ha il suo tag su GitHub con il sorgente corrispondente.

## 2. Cosa NON è libero

- I **file del gioco** (`.IO`, `.FIC`, `METAL.EXE`): script, grafica, suoni e testi restano dei rispettivi proprietari.
- I **marchi** "Metal Mutant" e "Silmarils".

## 3. Codice di terze parti

| Progetto | Licenza | Uso possibile |
| --- | --- | --- |
| `kznsq/metal-mutant-web` | MIT | Riferimento e, se si sceglie il porting guidato, fonte del codice tradotto in Kotlin |
| `maestun/alis` | MIT | Riferimento per la VM ALIS e per i test |
| `maestun/silm-depack`, `skruug/silm-extract` | MIT | Riferimento per i formati dei file |

Il codice MIT si può includere o tradurre in un progetto GPLv3 a una condizione: **conservare la nota di copyright e il testo della licenza MIT**. Se si porta codice, la licenza originale va in `licenses/` e ogni file portato cita la fonte in una riga in cima.

## 4. Conseguenze per il progetto

| Regola | Perché |
| --- | --- |
| Nessun file del gioco nel repository, nei test, nelle release | Il gioco non è libero |
| I test che usano i file originali leggono il percorso da `local.properties` e, se manca, non fanno nulla | I file restano sul PC di chi sviluppa |
| Le tabelle di `METAL.EXE` si ricostruiscono con formule o si scrivono come dati minimi necessari al funzionamento | Non si copia l'eseguibile |
| Nessun download automatico né link diretto a copie del gioco | La responsabilità del file resta a chi lo procura |
| Il nome completo "Metal Mutant" non è nel nome né nel logo del progetto | È un marchio |
| Si può scrivere "compatibile con Metal Mutant (Silmarils, 1991)" in modo descrittivo | Uso nominativo, senza suggerire affiliazione |
| Le traduzioni dei messaggi sono file separati, senza il testo originale inglese o francese | Il testo del gioco non è libero |
| Asset propri (icona, pulsanti del pad) da archivi open source (CC0, CC BY, OFL) o fatti dal progetto; IA solo se non si trova nulla, e lo si dichiara | Budget zero e licenze chiare |
| Non si creano immagini che imitano grafica, personaggi o copertina del gioco | Sono del proprietario |

## 5. Icona

L'icona dell'app (`desktop/icons/app-icon.png`, da cui vengono `icon.ico`, `desktop/src/main/resources/icon.png` e le icone di Android) l'ha fornita il maintainer l'11 dicembre 2026. Il disegno è inventato (una casa al neon con tre stelle di cristallo e un ingranaggio) e non riprende grafica né loghi del gioco o di Silmarils. Contiene il logo di Kotlin per dire in che linguaggio è fatto il porting: è una scelta del maintainer.

## Fonti

- [metal-mutant-web](https://github.com/kznsq/metal-mutant-web)
- [ALIS](https://github.com/maestun/alis)
- [Metal Mutant su Wikipedia](https://en.wikipedia.org/wiki/Metal_Mutant)
