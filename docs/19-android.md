# Versione Android

*Scritto l'11 dicembre 2026. È solo l'analisi: il codice si scrive dopo il via del maintainer.* Il maintainer chiede cosa manca per una versione Android vera, partendo da quello che c'è già e riusando le soluzioni di Z-Machine Rebirth, con le stesse versioni (Kotlin 2.4.21, Compose Multiplatform 1.11.1, AGP 9.2.1, SDK 36, minSdk 23).

## 1. Cosa c'è già

- **Motore, installazione, impostazioni e salvataggi** sono codice comune (`:engine-alis`, `:content-pack`, `:shared-ui`) e girano già su Android: `:app:assembleDebug` passa a ogni build.
- **`:app`** ha solo `MainActivity`, che apre `App` con la cartella dei dati `filesDir`, e il manifest con `configChanges` (ruotando il telefono non si perde la partita) e l'icona.
- **Mancano** la scelta della cartella del gioco (oggi `pickGameFolder = {}`: non si può installare il gioco), il suono (`SoundPlayer.android.kt` non suona) e qualsiasi comando a tocco.

## 2. Voce per voce

| Voce | Stato | Cosa manca | Difficoltà |
| --- | --- | --- | --- |
| **Importazione del gioco** | Il controllo delle impronte SHA-256 dei singoli file e la copia in `filesDir` sono comuni (`GameInstaller`) | La scelta di sistema (Storage Access Framework, senza permessi). Il gioco è una cartella di 38 file, non uno zip come Zork: `OpenDocumentTree`, poi l'elenco dei file con `DocumentsContract` e la lettura con `contentResolver`, senza librerie nuove. In alternativa si sceglie uno zip della cartella, come in Zork | Facile |
| **Schermo** | `GameView` ingrandisce a scala intera senza filtri; la barra in alto c'è | Orientamento orizzontale fisso (`sensorLandscape`), schermo intero senza barre di sistema, rispetto del notch (`WindowInsets.safeDrawing`). Una barra più compatta su un telefono: un solo pulsante che apre suono, volume, pausa e display | Facile |
| **Comandi a tocco** | Nessuno | Una croce a sinistra e dei pulsanti a destra, disegnati sopra il gioco e semitrasparenti, che mandano gli stessi scancode di `PcKeyboard`. Il gioco usa frecce, Invio, spazio, Shift, Ctrl, Alt, `1`-`3` ed Esc: il significato di ognuno (sparo, salto, cambio di forma) si conferma giocando. Più dita insieme (camminare e sparare) con `pointerInput` | Media: è la parte nuova |
| **Tastiera fisica e gamepad** | `onKeyEvent` e `PcKeyboard` sono comuni: una tastiera Bluetooth funziona già | Per il gamepad, i tasti `DPAD_*` e `BUTTON_A`/`B`/`X`/`Y`/`START` nella stessa tabella | Facile |
| **Audio** | `SpeakerSound` dà i campioni identici al riferimento; `SoundPlayer` è un'interfaccia comune | `AudioTrack` in streaming, 16 bit mono, scritto senza bloccare (`WRITE_NON_BLOCKING`, che c'è dalla API 23): come `JavaSoundPlayer`, scarta i campioni se il buffer è pieno. Buffer di circa 100 ms per una latenza bassa | Facile |
| **Ciclo di vita** | Il frame gira già fuori dal thread della finestra; c'è la pausa | Pausa automatica quando l'app va in secondo piano (`ON_PAUSE` del ciclo di vita), suono fermo, ripresa al ritorno. Schermo acceso mentre si gioca (`keepScreenOn`) | Facile |
| **Salvataggi e impostazioni** | `saves/metal-mutant/` e `settings.properties` sono già nella cartella dei dati dell'app | Niente; `allowBackup` già acceso, quindi il salvataggio va anche nel backup di Android | Fatto |
| **Prestazioni su minSdk 23** | Sul PC il motore fa 3000 frame in meno di un secondo (con l'avvio di Java), contro i 50 al secondo che servono | Una prova sul telefono del maintainer. La conversione dell'immagine a ogni frame (64 000 pixel) va bene; se servisse, si riusa la stessa `Bitmap` | Bassa |
| **Pacchetto e release** | `versionName` 0.0.1; nessuna release Android | APK di debug come pre-release su GitHub, come Z-Machine Rebirth, con SHA-256 nelle note. La firma per il Play Store resta per dopo (account da 25 dollari, da decidere). F-Droid è possibile più avanti: le dipendenze dell'app sono tutte open source | Facile |
| **Riuso tra PC e Android** | Tutto tranne il punto di ingresso è comune | I comandi a tocco stanno in `:shared-ui` comune: servono anche a un PC con schermo a tocco. Su Android restano solo la scelta della cartella, `AudioTrack` e le barre di sistema | — |

## 3. Blocchi proposti

| Blocco | Obiettivo | Punto di controllo |
| --- | --- | --- |
| 19a | Scelta della cartella del gioco con lo Storage Access Framework e installazione | Sul telefono del maintainer, installato con adb, il gioco si riconosce e parte l'introduzione |
| 19b | Suono con `AudioTrack`, pausa quando l'app va in secondo piano, schermo acceso | Il suono si sente sul telefono; uscendo dall'app il gioco si ferma e poi riprende |
| 19c | Comandi a tocco (croce e pulsanti, più dita insieme), gamepad | Si gioca il primo livello dal telefono solo con il tocco |
| 19d | Schermo orizzontale intero, notch, barra compatta | Schermate dal telefono, con e senza notch |
| 19e | APK `0.2.0-test` come pre-release (chiave di debug, come Z-Machine Rebirth) | APK installato da zero sul telefono; pubblicazione solo con l'ok scritto del maintainer |

## 4. Scelte del maintainer

Decise l'11 dicembre 2026 (vedi [Decisioni](01-decisioni.md)): tutte e cinque quelle consigliate.

1. **Importazione:** si sceglie la cartella del gioco.
2. **Orientamento:** solo orizzontale.
3. **Comandi a tocco:** croce a sinistra e pulsanti a destra, sopra il gioco.
4. **Release:** APK di debug come pre-release, come Z-Machine Rebirth.
5. **Numero di versione:** `0.2.0-test`.

## Stato del lavoro

| Blocco | Stato |
| --- | --- |
| 19a | Fatto e provato sul razr del maintainer, 11 dicembre 2026 |
| 19b | Fatto e provato sul razr, 11 dicembre 2026 |
| 19c | Fatto in tre giri più le diagonali, provato sul razr, 11 dicembre 2026 |
| 19d | Fatto, 11 dicembre 2026; schermata dal razr |
| 19e | Fatto, 11 dicembre 2026: pre-release `v0.2.0-test` con l'APK |

Al termine della sessione dell'11 dicembre 2026: 19a e 19b sono scritti ma non ancora provati sul telefono (al PC non c'era nessun dispositivo collegato). Il 19c è stato scritto la sera stessa.

### Blocco 19a

- `MainActivity` apre il selettore di sistema delle cartelle (`OpenDocumentTree`, nessun permesso). Poi legge i file fuori dal thread dell'interfaccia e li passa ad `App`, che li installa con `GameInstaller` come sul PC: impronta SHA-256 di ogni file, copia nella cartella dei dati dell'app (`filesDir`).
- `GameFolderReader.kt` (`:app`) elenca i file della cartella con `DocumentsContract` e li legge con `contentResolver`, senza librerie nuove; le sottocartelle si saltano, come sul PC.
- **Controllo:** build completa, test e `:app:assembleDebug` passano. Il codice Android non ha test automatici (servirebbe un emulatore): la prova è sul telefono del maintainer. Al momento del blocco non c'era un telefono né un emulatore collegato.
- **Come provarlo:** copiare la cartella del gioco sul telefono, installare `app/build/outputs/apk/debug/app-debug.apk` con `adb install -r`, toccare "Scegli la cartella del gioco" e scegliere la cartella: deve comparire il gioco installato e, toccandolo, l'introduzione.

### Blocco 19b

- **Suono:** `SoundPlayer.android.kt` usa `AudioTrack` in streaming (16 bit mono, `USAGE_GAME`, circa 100 ms di buffer) e scrive con `WRITE_NON_BLOCKING`: quello che non ci sta si scarta, così il gioco non aspetta. I campioni sono quelli di `SpeakerSound`, con volume e muto come sul PC.
- **Stessi campioni del PC:** la conversione a 16 bit è una sola funzione comune, `pcm16`, usata da `JavaSoundPlayer` e da `AudioTrack` (test `Pcm16Test`).
- **Secondo piano:** `MainActivity` segna `inBackground` in `onPause` e lo toglie in `onResume`; `GameScreen` lo tratta come la pausa (il frame non gira, i tasti si scartano) e al ritorno riparte dall'orologio di adesso. La pausa scelta con il pulsante resta com'è.
- **Thread del frame:** era già a posto, il frame gira su `Dispatchers.Default` fuori dal thread dell'interfaccia.
- **Schermo acceso** mentre l'app è aperta (`FLAG_KEEP_SCREEN_ON`).
- **Controllo:** build completa, test e `:app:assembleDebug` passano; manca la prova sul telefono.
- **Da provare sul telefono:** il suono si sente e segue volume e muto; premendo Home il gioco si ferma (e il suono tace), tornando all'app riprende da dove era; lo schermo non si spegne mentre si gioca.

### Blocco 19c

- **`TouchControls.kt`** (`:shared-ui`, comune): sopra il gioco e semitrasparenti, la croce in basso a sinistra, Spazio, Shift, Ctrl e Alt in basso a destra, `1`, `2`, `3`, Invio ed Esc in alto a destra.
- Mandano gli stessi scancode della tastiera del PC, nello stesso canale dei tasti: il motore non vede differenze.
- Ogni dito si segue da solo (`pointerInput` per ogni pulsante), quindi si cammina e intanto si spara o si salta. La croce segue il dito che scivola e in diagonale preme due frecce; oltre il 35% del raggio dal centro.
- I nomi sono quelli dei tasti, perché il significato di ognuno (sparo, salto, forma) si conferma giocando.
- **Gamepad:** in `PcKeyboard` A = Spazio, B = Shift, X = Ctrl, Y = Alt, Start = Invio, Select = Esc, L1 = `1`, R1 = `2`; la croce del gamepad arriva già come frecce. La tastiera fisica funzionava già.
- Su PC i comandi a tocco non si mostrano (`touchControls` vale solo su Android).
- **Controllo:** build completa, test (`TouchKeysTest`, 4 casi: centro, frecce e diagonali, stessi tasti del PC, gamepad) e `:app:assembleDebug` passano.

### Blocco 19c, secondo giro

Dopo la prova sul telefono il maintainer ha chiesto tasti a schermo facoltativi, più piccoli e spostabili.

- **Facoltativi:** il pulsante "Tasti a schermo: sì/no" nella barra, salvato in `settings.properties` (`touchControls`). Con un gamepad o una tastiera fisica collegati si nascondono da soli. La tastiera si legge dalla configurazione (`Configuration.KEYBOARD_QWERTY`), perché il telefono ha anche una "tastiera" interna (sul razr `uinput-fpc`) che non è vera. Il gamepad si riconosce dai dispositivi esterni con `SOURCE_GAMEPAD` o `SOURCE_JOYSTICK`.
- **Ridotti:** la croce a sinistra, Spazio e Shift a destra, nelle bande nere ai lati del gioco. `1`, `2`, `3`, Invio, Esc, Ctrl e Alt sono nel menu "Tasti".
- **Spostabili:** nel menu, "Sposta" fa trascinare i tasti (bordo giallo), "Blocca" salva le posizioni e "Ripristina" torna a quelle predefinite. Le posizioni sono frazioni della larghezza e dell'altezza (`touch.croce=0.09,0.62`), quindi valgono su ogni schermo.
- **Barra di stato:** il gioco e la barra stanno dentro l'area sicura (`safeDrawingPadding`), così in orizzontale la barra non finisce sotto quella del telefono.
- **"INVALID COMMAND / THIS PROGRAM IS NOT INSTALLED"**, visto nella prova: sono scritte del gioco (in `TEXTE.IO`, vicine a quelle del cambio di forma). Il logcat della prova non ha errori dell'app.
- **Controllo:** build completa, test (`GameSettingsTest` con le posizioni, `TouchKeysTest`) e `:app:assembleDebug` passano. Le schermate della finestra di prova (1100 x 450, come il razr in orizzontale) sono `build/screenshot-sessione-19c-tasti.png` e `-menu.png`. Il telefono era chiuso, quindi da adb non si è potuta fare la schermata.

### Blocco 19c, terzo giro

Dopo la seconda prova il maintainer ha chiesto una croce vera, la trasparenza regolabile, la barra centrata che si nasconde, e anche i tasti del menu spostabili.

- **Croce:** quattro frecce grandi disposte a croce, su e giù sull'asse verticale, sinistra e destra su quello orizzontale, senza riquadro pieno. Si tocca tutto il quadrato, così il dito che scivola passa da una freccia all'altra e in diagonale ne preme due.
- **Trasparenza:** "Tasti − N% +" nella barra, da 20 a 100 a passi di 10, salvata (`touchOpacity`, predefinita 60). Vale per tutti i tasti a schermo.
- **Barra in alto:** centrata. Su Android sta sopra il gioco e si nasconde dopo 4 secondi senza tocchi; toccando la striscia in alto, dove resta un piccolo `▾`, ricompare. Sul PC resta fissa sopra il gioco come prima.
- **Menu "Tasti":** `1`, `2`, `3`, Invio, Esc, Ctrl e Alt compaiono in fila al centro in alto e si spostano uno per uno con "Sposta", come gli altri tasti. "Ripristina" li rimette tutti a posto. Il menu si chiude da solo dopo 6 secondi senza tocchi.
- **Controllo:** build completa, test e `:app:assembleDebug` passano. Le schermate della finestra di prova sono `build/screenshot-sessione-19c-tasti.png`, `-menu.png` e `-barra.png`.

### Diagonali e cambio di forma

- **Il gioco ha un tasto a sé per ogni diagonale:** Home, PgSu, Fine e PgGiù (7, 9, 1, 3 del tastierino), come dice il README del motore di riferimento. Prova sul PC: su + destra insieme fanno la stessa mossa di destra, PgSu un'altra. Shift è sparo e uso, Shift + Fine salva sotto un modulo di sopravvivenza, F1-F3 cambiano forma.
- **Croce a schermo:** in diagonale manda il tasto della diagonale (`TouchKeys.direction`), non più due frecce.
- **Gamepad su Android:** `ArrowCombiner` trasforma due frecce tenute insieme nella diagonale, e torna alla freccia sola quando se ne lascia una (`combineArrows`, solo su Android: sul PC le diagonali sono già sulla tastiera).
- **Tastiera del PC:** Home, PgSu, Fine, PgGiù e F1-F3 c'erano già; ora vale anche il tastierino numerico (7, 8, 9, 4, 6, 1, 2, 3), come nel riferimento.
- **Menu "Tasti":** F1, F2 e F3 in testa alla fila, spostabili come gli altri.
- **Controllo:** `TouchKeysTest` (6 casi, con le diagonali della croce, del gamepad e del tastierino), build completa e `:app:assembleDebug` passano.

### Blocco 19d

- **Solo orizzontale:** `android:screenOrientation="sensorLandscape"`, in un verso o nell'altro.
- **Schermo intero:** le barre di sistema si nascondono (`WindowInsetsControllerCompat`, già incluso con `activity-compose`) e tornano per un momento con uno swipe dal bordo; tornando all'app si nascondono di nuovo (`onWindowFocusChanged`).
- **Notch:** `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` dalla API 28, mentre la barra, i tasti e il gioco restano nella zona sicura (`safeDrawingPadding`).
- **Immagine:** era già a scala intera, centrata e senza filtro (`PixelPerfect`). Sul razr (2992 x 1224) la scala è 6, cioè 1920 x 1200.
- **Controllo:** build completa, test e `:app:assembleDebug` passano. Schermata dal razr: schermo intero senza barre, croce e tasti nelle bande ai lati.

### Croce a 8 direzioni

- La croce è una griglia 3 x 3 con il centro vuoto: le quattro frecce e, negli angoli, le quattro diagonali (Home, PgSu, Fine, PgGiù). Le frecce sono triangoli disegnati (`Canvas`), perché i caratteri delle frecce sul telefono erano piccoli.
- **Dentro la banda nera:** `ScreenLayout` calcola la scala del gioco lasciando ai lati almeno 160 dp (una croce di tre tasti da 48 dp e un margine); se non ci stanno, il gioco scende di un passo. La croce prende il 92% della banda, tra 144 e 180 dp, e sta al centro della banda sinistra; Spazio, Shift e "Tasti" al centro di quella destra. Sul razr (524 pixel per 160 dp) il gioco resta a scala 6 e la banda è di 536 pixel.
- "Ripristina" torna a queste posizioni calcolate. Test: `GameSettingsTest` (scala e banda del razr, scala che scende).

### Blocco 19e

- `versionName` `0.2.0-test`, `versionCode` 2. L'APK è quello di debug (firmato con la chiave di debug), come per Z-Machine Rebirth, rinominato `open-mutant-rebirth-0.2.0-test.apk`.
- Pubblicazione con l'ok scritto del maintainer ("fai tutte le publicazioni"): push di `main`, tag annotato `v0.2.0-test`, pre-release su GitHub (non "latest") con l'APK.
- Poi, su richiesta del maintainer, anche la versione per PC è passata a `0.2.0-test`, in un commit dopo il tag in cui cambia solo il numero; lo zip per Windows è allegato alla stessa pre-release.

Note della release:

> Prima versione di prova per **Android**. È un APK firmato con la chiave di debug, non adatto al Play Store, come le versioni di prova di Z-Machine Rebirth. Può contenere errori.
>
> **I file del gioco non sono inclusi.** Serve la propria copia di Metal Mutant per MS-DOS (la cartella `METALMUT` con i file `.IO`).
>
> ## Installazione
>
> 1. Copiare la cartella `METALMUT` del gioco sul telefono, per esempio in `Download/METALMUT`.
> 2. Installare `open-mutant-rebirth-0.2.0-test.apk`; Android chiede di permettere le app da origini sconosciute.
> 3. Aprire l'app, toccare **Scegli la cartella del gioco**, aprire `Download`, poi `METALMUT`, e toccare **Usa questa cartella** e **Consenti**. L'app controlla l'impronta SHA-256 di ogni file e copia il gioco nella sua cartella privata.
>
> ## Novità
>
> - Il gioco su Android, solo in orizzontale e a schermo intero; le barre di sistema tornano con uno swipe dal bordo.
> - Il suono dello speaker, con volume e muto; il gioco si ferma quando l'app va in secondo piano.
> - I tasti a schermo, facoltativi:
>   - una croce a 8 direzioni, con le diagonali del gioco (Home, PgSu, Fine, PgGiù);
>   - Spazio e Shift;
>   - il menu **Tasti**, con F1-F3 per cambiare forma, 1-3, Invio, Esc, Ctrl e Alt.
> - Si possono spostare (**Sposta**, **Blocca**, **Ripristina**) e se ne sceglie la trasparenza.
> - Gamepad e tastiera: quando sono collegati, i tasti a schermo si nascondono da soli. Sul gamepad A è Spazio, B Shift, Start Invio, Select Esc, e due frecce insieme danno la diagonale.
> - La barra in alto si nasconde dopo 4 secondi; per farla tornare si tocca il `▾`.
> - I salvataggi e le impostazioni restano nella cartella dell'app.
>
> Provata su un motorola razr 60 ultra (Android 16). Dalla API 23 (Android 6) in su.
>
> ## Impronta
>
> `open-mutant-rebirth-0.2.0-test.apk`
> SHA-256: `756f09d8a7e4b9da167863ef69b053177f604c644307e8e24a7a82aee5f7ceca`
>
> Sorgente: tag `v0.2.0-test`. Licenza GPLv3.
