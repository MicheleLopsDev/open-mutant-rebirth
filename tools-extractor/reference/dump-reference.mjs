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
// Uso: node dump-reference.mjs <cartella di metal-mutant-web> <cartella di uscita> [cartella del gioco] [frame]
import { mkdirSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const [, , webFolder, outputFolder, gameFolder, framesArgument] = process.argv;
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

// Lo stato della VM che non sta in memoria: registri, contatore del timer, palette inviata.
function vmState(vm) {
    const state = { es: vm.es, bp: vm.bp, ds: vm.ds, si: vm.si, dx: vm.dx, cx: vm.cx, bx: vm.bx, pit_count: vm.pit_count ?? 0 };
    state.dac = vm.dac ? Array.from(vm.dac) : null;
    return Buffer.from(JSON.stringify(state) + '\n');
}

const frames = Number(framesArgument ?? 0);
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
        for (let frame = 0; frame < frames; frame++) {
            const name = `pass-${display}-${frame}`;
            save(`${name}-before.bin.gz`, gzipSync(vm.mem.m));
            save(`${name}-before.json`, vmState(vm));
            vmModule.script_pass(vm);
            save(`${name}-after.bin.gz`, gzipSync(vm.mem.m));
            save(`${name}-after.json`, vmState(vm));
            // Il resto di Game.step: l'attesa del frame e la fine del frame.
            let ticks = 0;
            while (ticks === 0 || vm.g8(0x513) < vm.g8(0x512)) {
                run.tick();
                ticks += 1;
            }
            const end = `end-${display}-${frame}`;
            save(`${end}-before.bin.gz`, gzipSync(vm.mem.m));
            const state = JSON.parse(vmState(vm).toString());
            state.ticks = ticks;
            save(`${end}.json`, Buffer.from(JSON.stringify(state) + '\n'));
            if (vm.video?.pix) save(`${end}-video-before.bin.gz`, gzipSync(vm.video.pix));
            frameEnd.frame_end(vm);
            save(`${end}-after.bin.gz`, gzipSync(vm.mem.m));
            if (vm.video?.pix) save(`${end}-video-after.bin.gz`, gzipSync(vm.video.pix));
            run.frame += 1;
        }
    }
}
