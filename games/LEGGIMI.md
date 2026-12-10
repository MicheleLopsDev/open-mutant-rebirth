# Cartella dei giochi

Qui vanno i file di Metal Mutant che ti procuri (vedi "Dove trovare il gioco originale" nel README).
Tutto il contenuto di questa cartella, tranne questo file, è escluso da git: i file del gioco non vanno mai nel repository.

| Cartella | Cosa metterci |
| --- | --- |
| `metal-mutant/originale/` | Quello che hai per Metal Mutant, così com'è (per esempio `Metal-Mutant_DOS_EN.zip` o le immagini dei floppy) |
| `metal-mutant/gioco/` | Il contenuto della cartella `METALMUT` estratta: i file `.IO`, `CAC40.FIC`, `SOS.FIC`, `METAL.EXE` |
| `metal-mutant/catalog/` | I file di lavoro delle traduzioni: testi estratti, fogli di traduzione, bozze e revisioni |

La cartella in `gioco/` è quella da passare agli strumenti e da indicare all'app. `METAL.EXE` non serve e non viene mai eseguito.
