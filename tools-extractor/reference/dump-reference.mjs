// Salva la memoria del motore di riferimento (metal-mutant-web, MIT) dopo ambiente DOS e tabelle,
// per confrontarla con la nostra (docs/10-sessione-2-memoria.md).
// Uso: node dump-reference.mjs <cartella di metal-mutant-web> <file di uscita>
import { mkdirSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const [, , webFolder, output] = process.argv;
if (!webFolder || !output) {
    console.error('Uso: node dump-reference.mjs <cartella di metal-mutant-web> <file di uscita>');
    process.exit(1);
}

const engine = (name) => import(pathToFileURL(path.resolve(webFolder, 'engine', name)).href);
const boot = await engine('boot.js');
const programData = await engine('program_data.js');

const image = new boot.Image();
boot.load_environment(image, boot.machine_for(3));
programData.install(image.m);

mkdirSync(path.dirname(path.resolve(output)), { recursive: true });
writeFileSync(output, image.m);
console.log(`Scritti ${image.m.length} byte in ${output}`);
