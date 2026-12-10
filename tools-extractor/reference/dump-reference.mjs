// Salva la memoria del motore di riferimento (metal-mutant-web, MIT) per confrontarla con la nostra.
// - environment-and-tables.bin: dopo ambiente DOS e tabelle (docs/10-sessione-2-memoria.md).
// - boot-<display>.bin e boot-<display>-registers.json: alla prima passata degli script, per i display
//   3 (EGA), 2 (CGA) e 5 (VGA), con i file del gioco (docs/11-sessione-3-avvio.md).
// Uso: node dump-reference.mjs <cartella di metal-mutant-web> <cartella di uscita> [cartella del gioco]
import { mkdirSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const [, , webFolder, outputFolder, gameFolder] = process.argv;
if (!webFolder || !outputFolder) {
    console.error('Uso: node dump-reference.mjs <cartella di metal-mutant-web> <cartella di uscita> [cartella del gioco]');
    process.exit(1);
}

const engine = (name) => import(pathToFileURL(path.resolve(webFolder, 'engine', name)).href);
const boot = await engine('boot.js');
const programData = await engine('program_data.js');
const files = await engine('files.js');

mkdirSync(outputFolder, { recursive: true });

function save(name, bytes) {
    const file = path.join(outputFolder, name);
    writeFileSync(file, bytes);
    console.log(`Scritti ${bytes.length} byte in ${file}`);
}

const image = new boot.Image();
boot.load_environment(image, boot.machine_for(3));
programData.install(image.m);
save('environment-and-tables.bin', image.m);

if (gameFolder) {
    const gameFiles = {};
    for (const name of readdirSync(gameFolder)) {
        const file = path.join(gameFolder, name);
        if (statSync(file).isFile()) gameFiles[name] = readFileSync(file);
    }
    for (const display of [3, 2, 5]) {
        // Ogni avvio parte da una cartella appena montata, come la nostra VM che riceve i suoi file.
        files.mount(new files.Directory(gameFiles));
        const vm = boot.boot_vm(display);
        save(`boot-${display}.bin`, vm.mem.m);
        const registers = { es: vm.es, ds: vm.ds, si: vm.si, bx: vm.bx, bp: vm.bp };
        save(`boot-${display}-registers.json`, Buffer.from(JSON.stringify(registers) + '\n'));
    }
}
