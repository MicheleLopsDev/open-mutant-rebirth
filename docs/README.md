# Documentazione di Open Mutant Rebirth

Per sapere a che punto siamo: **[Stato del progetto](00-stato.md)**.

Ogni aspetto del progetto ha il suo documento. Leggere nell'ordine:

1. [Decisioni](01-decisioni.md): scelte prese e scelte aperte.
2. [Analisi tecnica](02-analisi-tecnica.md): il documento di partenza (gioco originale, architettura KMP, migliorie, rischi, roadmap).
3. [Revisione dell'analisi](03-revisione-analisi.md): verifiche, correzioni, progetti esistenti da usare come riferimento, decisioni da prendere.
4. [Licenze e marchi](04-licenze-e-marchi.md): cosa è libero, cosa no, e le regole che ne derivano.
5. [Stile del codice](05-stile-del-codice.md): codice da esempio per chi inizia con Kotlin, pochi commenti, solo dove servono.
6. [Valutazione di Ultima VIII](06-valutazione-ultima8.md): quanto sarebbe difficile aggiungere Ultima VIII: Pagan, confronto con Metal Mutant.
7. [Versione del gioco](07-versione-del-gioco.md): la copia supportata, i file necessari e le impronte SHA-256.
8. [Architettura](08-architettura.md): moduli, versioni, come si porta il motore di riferimento, come si verifica, piano a fasi.
9. [Sessione 1: importazione del gioco](09-sessione-1-importazione.md): lista di classi, risorse e test della prima sessione di sviluppo.
10. [Sessione 2: memoria, tabelle e ambiente DOS](10-sessione-2-memoria.md): lista di classi, risorse e test della prima parte della fase 1.
11. [Sessione 3: avvio completo](11-sessione-3-avvio.md): lista di classi, risorse e test della seconda parte della fase 1, fino alla prima passata degli script.
12. [Fase 2: interprete e istruzioni](12-fase-2-interprete.md): come gira il gioco nel riferimento, divisione della fase 2 in sessioni, metodo di verifica passata per passata.
13. [Sessione 4: interprete, flusso ed espressioni](13-sessione-4-interprete.md): lista di classi, risorse e test della prima sessione della fase 2.
14. [Sessione 5: fine del frame, disegno e ciclo del gioco](14-sessione-5-fine-del-frame.md): lista di classi, risorse e test della seconda sessione della fase 2.
15. [Sessione 6: le istruzioni dell'introduzione](15-sessione-6.md): lista di classi della terza sessione della fase 2, divisa in blocchi brevi.
16. [Sessione 7: suono, file e tastiera](16-sessione-7.md): quarta sessione della fase 2, in blocchi brevi; il gioco gira con suono e tastiera, identico al riferimento.
17. [Sessione 8: salvataggio, partita completa e prima versione di prova](17-sessione-8.md): fatta; prima pre-release `0.1.0-test` per Windows.
18. [Traduzioni](18-traduzioni.md): sospeso dopo l'estrazione delle 262 scritte; l'estrattore resta come strumento.
19. [Versione Android](19-android.md): cosa manca per la versione Android, in blocchi brevi.

## Flusso di lavoro

- Prima i documenti di analisi, poi il codice.
- Un documento separato per ogni aspetto del progetto, numerato (`NN-nome.md`).
- [Stato del progetto](00-stato.md) aggiornato a ogni passo: fatto, in corso, prossimi passi, decisioni aperte.
- [Decisioni](01-decisioni.md): ogni scelta con data e motivo, le più recenti in cima. Una scelta superata resta, segnata come superata.
- Quando ci sono più modi di fare una cosa importante, l'assistente propone poche opzioni con quella consigliata; la scelta la fa il maintainer.
- Prima di ogni sessione di sviluppo l'assistente presenta la lista di classi e risorse da implementare. Il maintainer sceglie quelle che vuole scrivere: per quelle riceve una traccia (cosa fa, ingressi e uscite, casi limite, casi di test) e poi una revisione. Il resto lo implementa l'assistente.
- I commit vengono preparati dall'assistente; push, release e pubblicazioni solo con l'ok scritto del maintainer.
- Prima di iniziare una traduzione si valuta quanto testo c'è e se ne vale la pena; si traduce solo dopo la valutazione e l'ok del maintainer.
- Un passo è "fatto" solo dopo la prova sul dispositivo vero (telefono o PC del maintainer).
