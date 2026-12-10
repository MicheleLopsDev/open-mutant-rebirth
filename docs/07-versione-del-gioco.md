# Versione del gioco supportata

*Scritto il 10 dicembre 2026.* Analisi della copia del maintainer, ricavata dai suoi floppy originali. I file restano solo sul suo PC: qui ci sono nomi, dimensioni e impronte SHA-256, nessun contenuto.

## 1. L'archivio

| Campo | Valore |
| --- | --- |
| File | `Metal-Mutant_DOS_EN.zip` |
| Dimensione | 419.702 byte |
| SHA-256 | `8b890f063a5259f1ee02719b6a98f9dd625edc4febd100210345de9abb352032` (solo informativa: il gioco si riconosce dai singoli file, vedi punto 3) |
| Piattaforma | MS-DOS |
| Lingua | Inglese (dal nome dell'archivio; da confermare guardando il gioco) |
| Contenuto | Cartella `metal-mutant/METALMUT/` con 42 file |
| `METAL.EXE` | 31.703 byte, data 19 settembre 1991 |

Le date dei file `.IO` (24 aprile 1986) non sono attendibili: probabilmente l'orologio del PC su cui furono copiati era sbagliato.

## 2. Cosa contiene e cosa serve

| File | Quanti | Serve al motore? | Note |
| --- | --- | --- | --- |
| `*.IO` | 33 | Sì | Script, grafica e suoni del gioco. `MAIN.IO` è il punto di partenza |
| `CAC40.FIC` | 1 | Sì | 1.207 byte. Piccolo file di dati e stato iniziale |
| `SOS.FIC` | 1 | Sì | 161 byte, data 1996. Dalla struttura sembra lo stato salvato ai moduli di sopravvivenza: può cambiare a ogni salvataggio |
| `METAL.EXE` | 1 | No | Il motore originale: non si usa e non si esegue mai |
| `HIGH` | 1 | No | 120 byte, data 1991. Tabella di dati del gioco o dei punteggi, da capire |
| `G.BAT`, `DP30.COM` | 2 | No | Avvio dai floppy (`path a:\;b:\` poi `dp30`): non fanno parte del gioco da reimplementare |
| `DISK2` | 1 | No | Etichetta del secondo dischetto |
| `CHKLIST.MS`, `VS.VSN` | 2 | No | File lasciati da antivirus per DOS degli anni '90, non del gioco |

## 3. Impronte dei file del gioco

Il motore riconoscerà la versione **solo** dalle impronte dei singoli file `.IO` e di `CAC40.FIC`, mai dall'archivio che li contiene: le copie del gioco circolano in archivi diversi. `SOS.FIC` e `HIGH` sono esclusi dal controllo perché possono cambiare giocando.

| File | Byte | SHA-256 |
| --- | --- | --- |
| `APOLO.IO` | 32758 | `960ae229666681e52b6c1ff34d041c76317d15ad05b431d473c235f4a809f6fb` |
| `AROD7.IO` | 15736 | `5c81e8d869ce7990daf03742b763ea7276a46e071f77eaeb52044cce2ae747f1` |
| `BIOT.IO` | 3582 | `718487b59a1359ebff5947cd677a711e577704de081911628a0a6860fcdf5553` |
| `BLANCPC.IO` | 2100 | `fa35da163339385cc8fb95b5469bc5fb52e8d31a803f84854da5c89d7196c229` |
| `BORGULA.IO` | 690 | `6e95b2b0b52fb63d4240849440bc42d89163f189baa28654e658efe9a7133e77` |
| `CITY.IO` | 42170 | `c72263549cbe8e6027dbe96cbb79c4ab85c8e0f6e78261c6f61bf970f1038a97` |
| `CONSOLE.IO` | 1380 | `23afd7c954258dae757fee508e81042c78f6a6e3b75b3e0ed50781904f9b9d35` |
| `DROOPY.IO` | 4770 | `ad5ed9eb595e293298291bac5538eac8383a6c6a090c53d7579f41278d4fb6b2` |
| `ENFER.IO` | 36412 | `71ecdf8707ffdae1882bea19938fac55663f098eecefe7ad401c92b65f88e8ad` |
| `FRETIN.IO` | 9522 | `f5e81e4f044ae743993e41280b4bb9228e953e91931758fb818de96c1bd268f8` |
| `FRETIN2.IO` | 1444 | `f8f41ed41308ddca5e4b6924db99e10ad21dcbab9e546727194f6200a52fa8a1` |
| `GHOST.IO` | 2064 | `8b3980ed52e9d34bc3a59cd22f8dcf0bf04df9727938b94d9de5c11918fea1fa` |
| `GREMLIN.IO` | 7040 | `ed2ebf394be1698e0a326f2939c1bb3a74c93db27727ede43069b74f7aa48eed` |
| `HAMLET.IO` | 32200 | `ab723c798d6ee7d18e5373ac6ff6b7129c863ef06d84a98156144a3c611d1ac4` |
| `INSECTE.IO` | 11010 | `51b3d71ee8046268623f025315b75140ef550867ac6292c46391043cd6f7e68f` |
| `KENOBI.IO` | 6346 | `bfee980ed30acd1a65aee2fdd08a86b826a3114746e0d4cad7c0f449f6b976bf` |
| `KEOPS.IO` | 80196 | `382e1baf22ee6696e7392b4253d697e03c5df04865d7498aed99444d55d87ee0` |
| `LECHOIX.IO` | 11332 | `c344a43677db983433c559e7f7ec8dda601a5de42c8f4860f60a8a673dbd9155` |
| `LOGO.IO` | 8042 | `62194784c322ccfe55100d901acaf33105c630c006c5bab1bf661595034c1821` |
| `MAIN.IO` | 3494 | `fa9d9584a703d426118101dab14f9164d6855686d6dcf75ff015abed57e5adbd` |
| `MARAIS.IO` | 42448 | `dcc97c7307fd431dc81b24b0fc129ac272aff788f3526c29a8e2b3dd5ee0bb77` |
| `MAYA.IO` | 830 | `79fbb346fc47c1eea19a67823893c603b7039f9c900f942fa79e143a4ed174ff` |
| `MONSTROS.IO` | 8250 | `5427db72acbc70a0f610f66a601e8c21535d1cf36cd8286e0cc39324fbb907a2` |
| `MOULINEX.IO` | 5222 | `63f9a1e89654d9a24ee56e13a99e9bc6a1f7087fbc6724cad0ae892aa47cde1b` |
| `MUTANT.IO` | 6520 | `02a08f35e6bec52600788d29a6f23075d0bf6c28bbb1b4a7a1767687af9fb7f0` |
| `POL4.IO` | 5764 | `ddf44f5f88b69568473a3ac92154429f15ad9d2e1adef1fddc6f4bd738093c2f` |
| `PRES.IO` | 21620 | `5b772c24b867c6f44ce20047ca3f17146f1fdd23293b9328366eeca5b33573d5` |
| `ROBY.IO` | 3286 | `f2c1939542b10e79ec2e22385126064321c14fcdb2dd45ceab7ee398bd76b8f0` |
| `SONO.IO` | 23410 | `a9ba9c35aad310365ba4bbe86d05ab1553e51b3c50a4ce1157d7f6b63bdae001` |
| `TEXTE.IO` | 7798 | `4dd1135c21b9c568c8b57392d2cc9d3a1e2aa83f80c0bcfa6eb026720339650a` |
| `TRIO.IO` | 27462 | `9a2c51185643d5165f7373e7656620761dcf99564a43340bdb85d0992a204297` |
| `TRUC.IO` | 16376 | `0ae68d4a4725416c6db2d379e427f3dbcfd9cb49a9c4d641ae9adf40ef04eca3` |
| `ZEPPO.IO` | 5932 | `b9965ce8ee0c3512806dcfe7495805a5b96e2d9673e174751b60132679511d9a` |
| `CAC40.FIC` | 1207 | `56a4093ef26cf667996b2e4975092b5eae6589139d6656ce98edfd4bc8016c86` |
| `SOS.FIC` | 161 | `c278c598934d48e3e3b2f9bafa5d358ceec4e514e6aa9c006a711c7931327230` |
| `METAL.EXE` | 31703 | `359b46456b49fc0e731d05d9d5a0133acd1d7c18f737fcc982c64b9fe7b3c246` |

## 4. Da verificare

1. **Compatibilità con `metal-mutant-web`**: verificata il 10 dicembre 2026. Il maintainer ha aperto la cartella `METALMUT` estratta dallo zip nella [versione online](https://kznsq.github.io/metal-mutant-web/) e il gioco parte. Questa copia è quindi la stessa che il motore di riferimento sa eseguire, e sarà il banco di prova del porting.
2. **`SOS.FIC`**: capire se è davvero un salvataggio e se una copia "pulita" serve per iniziare una partita nuova.
3. **`HIGH`**: capire a cosa serve.
4. **Altre versioni** (francese, tedesca, altre edizioni): si aggiungono solo quando qualcuno le fornisce, con le loro impronte.

## 5. Conseguenze

- Lo zip e la cartella estratta restano fuori dal repository: `.gitignore` esclude già `.IO`, `.FIC` e `.EXE`, e per le prove si copiano in `games/`.
- I test che usano i file leggono il percorso da `local.properties` e, se manca, non fanno nulla.
- Nel README si scrive quale versione è supportata, senza link a copie del gioco.
