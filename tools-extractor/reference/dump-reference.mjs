// Salva la memoria del motore di riferimento (metal-mutant-web, MIT) per confrontarla con la nostra.
// - environment-and-tables.bin: dopo ambiente DOS e tabelle (docs/10-sessione-2-memoria.md).
// - boot-<display>.bin e boot-<display>-registers.json: alla prima passata degli script, per i display
//   3 (EGA), 2 (CGA) e 5 (VGA), con i file del gioco (docs/11-sessione-3-avvio.md).
// - pass-<display>-<frame>-before.bin.gz, pass-<display>-<frame>-after.bin.gz e i due JSON dello stato:
//   memoria e registri prima e dopo la passata degli script dei primi <frame> frame (docs/13-sessione-4-interprete.md).
// - end-<display>-<frame>-before.bin.gz, end-<display>-<frame>-after.bin.gz, end-<display>-<frame>.json: memoria
//   prima e dopo la fine del frame, registri e tick del frame; per EGA e VGA anche la memoria video (un indice di
//   colore per pixel) prima e dopo, end-<display>-<frame>-video-before.bin.gz e -video-after.bin.gz; prima del
//   frame 0 la memoria video non c'è ancora (docs/14-sessione-5-fine-del-frame.md).
// - In ogni JSON di dopo la passata e della fine del frame, "sounds": i suoni partiti o fermati, uno per riga di
//   testo (evento, poi i campi come nome=valore; i byte dei campioni in esadecimale). Quelli dopo la passata sono
//   della passata; quelli della fine del frame sono di tutto il frame (docs/16-sessione-7.md).
// Con [primo frame] si registrano solo i frame da quello in poi: gli altri girano senza salvare nulla.
// Con [tasti] ("FRAME:SCANCODE:DURATA,...", come parse_keys) i tasti si premono e si rilasciano prima del frame.
// Uso: node dump-reference.mjs <cartella di metal-mutant-web> <cartella di uscita> [cartella del gioco] [frame] [primo frame] [tasti]
import { mkdirSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const [, , webFolder, outputFolder, gameFolder, framesArgument, firstArgument, keysArgument] = process.argv;
if (!webFolder || !outputFolder) {
    console.error('Uso: node dump-reference.mjs <cartella di metal-mutant-web> <cartella di uscita> [cartella del gioco] [frame]');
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

// Un suono del registro come riga di testo.
function describeSound(record) {
    const parts = [record.event];
    for (const [name, value] of Object.entries(record)) {
        if (name === 'event') continue;
        parts.push(`${name}=${value instanceof Uint8Array ? Buffer.from(value).toString('hex') : value}`);
    }
    return parts.join(' ');
}

// Lo stato della VM che non sta in memoria: registri, contatore del timer, palette inviata, suoni.
function vmState(vm, sounds = []) {
    const state = { es: vm.es, bp: vm.bp, ds: vm.ds, si: vm.si, dx: vm.dx, cx: vm.cx, bx: vm.bx, pit_count: vm.pit_count ?? 0 };
    state.dac = vm.dac ? Array.from(vm.dac) : null;
    state.sounds = sounds.map(describeSound);
    return Buffer.from(JSON.stringify(state) + '\n');
}

const frames = Number(framesArgument ?? 0);
const first = Number(firstArgument ?? 0);
if (gameFolder && frames > 0) {
    await engine('index.js');
    const vmModule = await engine('vm.js');
    const frameEnd = await engine('frame_end.js');
    const game = await engine('game.js');
    const gameFiles = {};
    for (const name of readdirSync(gameFolder)) {
        const file = path.join(gameFolder, name);
        if (statSync(file).isFile()) gameFiles[name] = readFileSync(file);
    }
    for (const display of [3, 2, 5]) {
        files.mount(new files.Directory(gameFiles));
        const run = new game.Game(display);
        const vm = run.vm;
        const keys = game.parse_keys(keysArgument ?? '');
        for (let frame = 0; frame < frames; frame++) {
            for (const [at, scancode, down] of keys) if (at === frame) run.key(scancode, down);
            const saving = frame >= first;
            const name = `pass-${display}-${frame}`;
            if (saving) {
                save(`${name}-before.bin.gz`, gzipSync(vm.mem.m));
                save(`${name}-before.json`, vmState(vm));
            }
            vm.sound_log = [];
            vmModule.script_pass(vm);
            if (saving) {
                save(`${name}-after.bin.gz`, gzipSync(vm.mem.m));
                save(`${name}-after.json`, vmState(vm, vm.sound_log));
            }
            // Il resto di Game.step: l'attesa del frame e la fine del frame.
            let ticks = 0;
            while (ticks === 0 || vm.g8(0x513) < vm.g8(0x512)) {
                run.tick();
                ticks += 1;
            }
            const end = `end-${display}-${frame}`;
            if (saving) {
                save(`${end}-before.bin.gz`, gzipSync(vm.mem.m));
                const state = JSON.parse(vmState(vm, vm.sound_log).toString());
                state.ticks = ticks;
                save(`${end}.json`, Buffer.from(JSON.stringify(state) + '\n'));
                if (vm.video?.pix) save(`${end}-video-before.bin.gz`, gzipSync(vm.video.pix));
            }
            frameEnd.frame_end(vm);
            if (saving) {
                save(`${end}-after.bin.gz`, gzipSync(vm.mem.m));
                if (vm.video?.pix) save(`${end}-video-after.bin.gz`, gzipSync(vm.video.pix));
            }
            run.frame += 1;
        }
    }
}
