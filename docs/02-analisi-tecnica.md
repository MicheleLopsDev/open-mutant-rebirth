# Analisi tecnica e architetturale: porting open source di Metal Mutant (Silmarils, 1991)

> Documento di partenza fornito dal maintainer il 10 dicembre 2026, riportato senza modifiche al contenuto. Le osservazioni, le verifiche e le correzioni sono in [Revisione dell'analisi](03-revisione-analisi.md).

# **1. Obiettivo e Filosofia del Progetto**

L'obiettivo è realizzare un interprete moderno, libero e open source (sotto licenza permissiva come MIT o GPL) scritto in **Kotlin** per eseguire **Metal Mutant** (Silmarils, 1991) su Android e PC (Windows/Linux/macOS), seguendo rigorosamente l'approccio **ScummVM**:

* **Zero asset inclusi:** Il repository contiene esclusivamente codice originale riscritto da zero. L'utente fornisce legalmente i propri file originali della versione MS-DOS.  
* **Niente emulazione x86/DOS:** Non viene emulata la CPU 8086/486 né l'hardware MS-DOS, ma viene reimplementata la macchina virtuale interna del gioco routine per routine.  
* **Modernizzazione mirata:** Nessun rifacimento grafico o musicale da zero; si mantengono gli asset originali arricchendo l'esperienza con salvataggi rapidi (autosave), scalatura pixel-perfect, mappatura comandi moderna (tastiera/gamepad su PC, HUD touch ergonomico su Android) ed eventuale supporto per traduzioni testuali esterne.

# **2. Anatomia Tecnica del Gioco Originale (MS-DOS)**

A differenza di molti titoli action MS-DOS dei primi anni '90 scritti interamente in Assembly cablato nell'eseguibile, Silmarils progettò Metal Mutant attorno a una **macchina virtuale proprietaria a bytecode**.

## **2.1 File Dati vs Eseguibile**

* **METAL.EXE:** Contiene l'avvio, gli handler degli interrupt hardware (timer PIT 8253 e tastiera IRQ1), il driver video (VGA/EGA/CGA), il driver audio PC Speaker e l'interprete del bytecode. Non è necessario eseguirlo né distribuirlo; le poche tabelle statiche contenute al suo interno (tabelle di traduzione tasti, maschere pixel, pattern audio, palette iniziale) sono ricostruibili algoritmicamente nel nuovo motore.  
* **MAIN.IO e file \*.IO:** Contengono il bytecode degli script di gioco, la logica degli stati delle stanze (circa 130 schermate sul pianeta Kronox), le tabelle degli oggetti, le animazioni e i dialoghi/messaggi.  
* **CAC40.FIC e SOS.FIC:** Archivi dati ausiliari contenenti risorse grafiche, font, schermate e strutture di supporto caricati dinamicamente in memoria.

## **2.2 Sottosistemi della Virtual Machine Silmarils**

* **Memoria Virtuale Dedicata:** Il motore originale gestisce uno spazio di indirizzamento lineare interno dove vengono caricati gli script `.IO` e le variabili globali/locali di stato (energia, forma attiva: Cyborg, Dino o Tank, potenziamenti raccolti, flag delle stanze).  
* **Script Interpreter & Object Scheduler:** Ad ogni tick del timer di sistema, lo scheduler itera sugli oggetti attivi nella scena corrente ed esegue le istruzioni bytecode (espressioni logiche/aritmetiche, salti condizionati, spawn di nemici, controllo collisioni, cambio stanza).  
* **Display List & Renderer (320x200):** Il motore non ridisegna sempre l'intero schermo in modo brute-force, ma costruisce una display list di sprite e sfondi con maschere di trasparenza (pixel masks), supportando nativamente tre modalità video: **VGA** (palette personalizzate a 256 colori, modalità consigliata di default), **EGA** (16 colori) e **CGA** (4 colori).  
* **Audio PC Speaker:** Effetti sonori generati modulando la frequenza del timer dell'altoparlante interno tramite tabelle di rate pattern.  
* **Sistema di Salvataggio:** Nel gioco originale il salvataggio avviene presso i moduli di sopravvivenza (Survival Modules) tramite una specifica sequenza di tasti, serializzando lo stato della memoria della VM.

# **3. Architettura Proposta in Kotlin (Kotlin Multiplatform)**

Per evitare di dover scrivere due volte il motore (come accaduto in precedenza separando Android e PC), la scelta architetturale più pulita e manutenibile è **Kotlin Multiplatform (KMP)** con **Compose Multiplatform** per il layer di presentazione.

## **3.1 Suddivisione in Moduli**

### **Modulo `:core-vm` (100% Kotlin puro, zero dipendenze di piattaforma)**

* **VirtualFileSystem:** Carica in memoria `MAIN.IO`, gli altri `.IO`, `CAC40.FIC` e `SOS.FIC` da una directory scelta dall'utente.  
* **SilmarilsMemory:** Array di byte che replica la mappa di memoria della VM originale, inclusa la serializzazione/deserializzazione per i salvataggi e gli autosave ad ogni cambio schermata.  
* **BytecodeInterpreter & Scheduler:** Decodifica ed esegue gli opcode degli script Silmarils in modo deterministico, frame per frame.  
* **VideoFramebuffer:** Buffer virtuale `320x200` ARGB in memoria. Il renderer della VM disegna su questo array applicando la palette VGA/EGA/CGA attiva, completamente isolato dalla UI.  
* **AudioSynthesizer:** Generatore PCM puro (16-bit mono, 44.1 kHz) che traduce le variazioni di frequenza del PC Speaker originale in campioni audio standard.  
* **InputState:** Stato astratto dei comandi (direzioni a 8 vie, azione/fuoco, pausa, cambio forma rapido, salvataggio/caricamento) disaccoppiato dai tasti fisici MS-DOS.

### **Modulo `:app-android` (Jetpack Compose + Android APIs)**

* **Storage Access Framework (SAF):** Selettore cartella per permettere all'utente di indicare dove ha copiato i file originali di Metal Mutant sullo smartphone.  
* **Canvas Rendering:** Visualizzazione del `VideoFramebuffer` (`320x200`) scalato con filtro *Nearest-Neighbor* (`FilterQuality.None`) per mantenere i pixel nitidi.  
* **AudioTrack / Oboe:** Riproduzione in streaming a bassa latenza del buffer PCM generato dal `:core-vm`.  
* **HUD Touch Moderno:** D-pad virtuale a 8 direzioni (fondamentale perché Metal Mutant usa molto le diagonali per saltare e mirare), pulsante Fuoco/Azione e tre pulsanti dedicati per la trasformazione istantanea (**Cyborg**, **Dino**, **Tank**), più tasto rapido per il salvataggio presso i moduli.

### **Modulo `:app-desktop` (Compose for Desktop / JVM)**

* **File Chooser nativo** per selezionare la cartella del gioco su PC.  
* **Rendering su Compose Canvas** in finestra ridimensionabile o fullscreen con aspect ratio 4:3 corretto (320x200 con pixel aspect ratio 1:1.2 oppure integer scaling).  
* **javax.sound.sampled.SourceDataLine** per l'output audio PCM.  
* **Input Tastiera & Gamepad:** Mappatura completa sia sui tasti classici (tastierino numerico/frecce + Shift/Invio) sia su controller Xbox/moderni.

# **4. Miglioramenti Funzionali ("Quality of Life") Senza Alterare il Gioco**

* **Autosave intelligente:** Oltre al salvataggio manuale ai moduli di sopravvivenza, il motore può salvare automaticamente uno snapshot della memoria VM all'ingresso di ogni nuova scena, riducendo la frustrazione tipica dei platform anni '90.  
* **Selettore modalità video a caldo:** Possibilità di commutare istantaneamente tra VGA, EGA e CGA dal menu di pausa, applicando le rispettive tabelle palette al framebuffer.  
* **Supporto Traduzioni Esterne (I18n):** Estrazione delle stringhe di testo dagli script `.IO` tramite chiavi/offset e caricamento di un file JSON esterno (es. `strings_it.json`) per mostrare i messaggi in italiano senza modificare i file binari originali.  
* **Debugging / Inspector (opzionale per la community):** Un pannello opzionale su PC che mostra in tempo reale la stanza corrente, l'energia e lo stato della VM, utilissimo a fini didattici per il gruppo Open Games Rebirth.

# **5. Analisi dei Rischi e Punti di Attenzione**

* **Tempistiche del Game Loop (Timing & Interrupts):** Su un PC 486 originale il gioco si sincronizzava sugli interrupt del timer hardware. Nel porting in Kotlin occorre disaccoppiare il tick logico della VM (es. 20-30 Hz o frame-step deterministico) dal refresh rate dello schermo moderno (60/120 Hz), assicurandosi che i cicli di attesa dell'input (es. pausa o menu) non blocchino il thread UI.  
* **Comandi Diagonali su Touch:** Il gameplay originale fa largo uso delle diagonali (Home, PgUp, End, PgDn sul tastierino numerico) per movimenti combinati e attivazione dei terminali/moduli. Su Android il pad virtuale deve riconoscere con precisione le 8 direzioni ed evidenziare visivamente quando si è sopra un terminale interattivo.  
* **Riferimenti Tecnici di Reverse Engineering:** Le specifiche delle routine di Metal Mutant sono state recentemente documentate dalla community open source (progetto *metal-mutant-web* su GitHub, licenza MIT), che costituisce un riferimento prezioso per verificare la correttezza dei singoli opcode della VM Silmarils senza partire al buio dal disassemblato x86.

# **6. Roadmap di Sviluppo Consigliata**

| Fase | Denominazione | Obiettivi Chiave | Deliverable |
| :---- | :---- | :---- | :---- |
| **Fase 1** | Parser Risorse & Framebuffer Statico | Lettura `.IO` e `.FIC`, decodifica palette VGA/EGA/CGA | Schermata iniziale/titolo renderizzata su Desktop |
| **Fase 2** | Core VM & Ciclo di Esecuzione | Memoria virtuale, scheduler, interpretazione set base opcode | Introduzione e prima stanza interattiva |
| **Fase 3** | Input, Collisioni & Audio | Opcode completi, forme Cyborg/Dino/Tank, synth PCM | Gameplay completo e sonoro funzionante |
| **Fase 4** | Salvataggi, HUD Android & Polish | Save/load, autosave, HUD touch, testing 130 stanze | Build finale multipiattaforma e boss finale AROD 7 |

