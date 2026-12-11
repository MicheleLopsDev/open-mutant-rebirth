// Salva il suono dello speaker di metal-mutant-web (MIT), audio.js SpeakerSound a 44100 Hz, come campioni float32
// little-endian, per confrontarlo con il nostro (docs/16-sessione-7.md). Display VGA.
// Uso: node dump-sound.mjs <cartella di metal-mutant-web> <file di uscita> <cartella del gioco> <frame> [tasti]
import { readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const [, , webFolder, outputFile, gameFolder, framesArgument, keysArgument] = process.argv;
if (!webFolder || !outputFile || !gameFolder || !framesArgument) {
    console.error('Uso: node dump-sound.mjs <cartella di metal-mutant-web> <file di uscita> <cartella del gioco> <frame> [tasti]');
    process.exit(1);
}
const engine = (name) => import(pathToFileURL(path.resolve(webFolder, 'engine', name)).href);
await engine('index.js');
const files = await engine('files.js');
const game = await engine('game.js');
const audio = await engine('audio.js');

const gameFiles = {};
for (const name of readdirSync(gameFolder)) {
    const file = path.join(gameFolder, name);
    if (statSync(file).isFile()) gameFiles[name] = readFileSync(file);
}
files.mount(new files.Directory(gameFiles));
const run = new game.Game(5);
run.observer = new audio.SpeakerSound(44100);
const keys = game.parse_keys(keysArgument ?? '');
const chunks = [];
for (let frame = 0; frame < Number(framesArgument); frame++) {
    for (const [at, scancode, down] of keys) if (at === frame) run.key(scancode, down);
    run.step();
    chunks.push(run.observer.take());
}
const total = chunks.reduce((sum, chunk) => sum + chunk.length, 0);
const samples = new Float32Array(total);
let at = 0;
for (const chunk of chunks) {
    samples.set(chunk, at);
    at += chunk.length;
}
writeFileSync(outputFile, Buffer.from(samples.buffer));
console.log(`Scritti ${total} campioni (${(total / 44100).toFixed(1)} secondi) in ${outputFile}`);
