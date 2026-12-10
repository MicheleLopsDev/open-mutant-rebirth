# Stile del codice

Il codice di Open Mutant Rebirth deve servire da **esempio per chi inizia a programmare in Kotlin**. Chi lo apre deve riuscire a seguirlo senza conoscere pattern avanzati.

## 1. Principi

- **Leggibile prima che furbo**: una soluzione semplice e un po' più lunga è meglio di una compatta e difficile da capire.
- **Poche astrazioni**: niente interfacce, classi base o livelli intermedi che non servono adesso. Si aggiungono solo quando c'è un secondo caso reale.
- **Prima lo standard, poi un framework collaudato, mai la ruota reinventata**: si usano la libreria standard di Kotlin e i meccanismi standard (per esempio `Properties` per le impostazioni) quando bastano. Se non bastano, si preferisce una libreria consolidata e ben documentata (per esempio kotlinx.serialization per il JSON) al codice scritto a mano. Il codice a mano si sceglie solo se la libreria ha prestazioni pessime.
- **Ultime versioni stabili** di Kotlin, Compose e librerie Jetpack, tutte nel version catalog (`gradle/libs.versions.toml`) con una riga sul perché.
- **Nessuna dependency injection con framework**: gli oggetti si creano e si passano a mano.
- **Funzioni brevi con nomi che dicono cosa fanno**: `readScriptHeader`, `runFrame`, `drawSprite`.
- **Nomi per esteso**: `objectIndex` e non `objIdx`; le abbreviazioni solo se sono quelle del formato originale.
- **Costrutti Kotlin di base**: `data class`, `when`, funzioni di estensione solo se rendono il codice più chiaro. Coroutine e Flow solo dove servono davvero (per esempio nella UI e nel ciclo di gioco).
- **Il motore non conosce la piattaforma**: `:engine-alis` è Kotlin puro, senza Android, senza Compose, senza file system diretto.

## 2. Commenti

**Pochi commenti, solo dove servono davvero.** Il primo strumento per spiegare il codice sono i nomi chiari. Un commento si scrive solo quando:

- spiega un **perché** che il codice da solo non può dire;
- segnala qualcosa che **merita attenzione**: un caso limite, una stranezza del motore originale, un punto in cui è facile sbagliare;
- rimanda alla fonte quando il comportamento non è intuitivo (per esempio la routine corrispondente nel motore di riferimento).

| Da evitare | Da preferire |
| --- | --- |
| Incrementa il puntatore di 2 | Gli operandi di questo opcode sono a 16 bit, quindi saltiamo 2 byte |
| Legge il byte all'indirizzo 0 | Nessun commento: il nome `readOpcode` basta |
| Ciclo sugli oggetti | L'originale aggiorna gli oggetti in ordine inverso: cambiarlo altera le collisioni |

Se una funzione ha bisogno di un commento lungo per essere capita, conviene prima provare a rinominarla o dividerla.

## 3. Test

- I test sono anch'essi un esempio: nomi leggibili che descrivono il comportamento (`la palette VGA iniziale ha 256 colori`).
- Un test verifica un solo comportamento.
- I file del gioco non si mettono tra le risorse di test: i test che li richiedono leggono il percorso da `local.properties` e non fanno nulla se il file manca.

## 4. Revisione

Ogni parte scritta dal maintainer o dall'assistente viene revisionata con queste domande:

1. Un principiante capirebbe cosa fa leggendo nomi e commenti?
2. C'è un'astrazione che si può togliere?
3. I commenti sono pochi, utili e spiegano il perché? Ce n'è qualcuno da togliere?
4. C'è un test per ogni caso limite della traccia?
