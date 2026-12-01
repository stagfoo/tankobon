// Renders Tankobon's critter (stagfoo-design) for the states the app shows, as PNGs in
// res/drawable-nodpi. Kotlin has no port of the critter, so it ships as art.
// The mascot is seed 27007 (the blue box head, picked from the mascot maker's candidates for
// "tankobon"). Pin the same seed in stagfoo-design's tokens.json "mascots" so it matches everywhere.
//   node scripts/critters.mjs ../stagfoo-design
import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";

const design = resolve(process.argv[2] || "../stagfoo-design");
const { critterSVG } = await import(pathToFileURL(join(design, "web/critter.js")).href);
const SEED = 27007;
const out = resolve("app/src/main/res/drawable-nodpi");
mkdirSync(out, { recursive: true });
const tmp = join(tmpdir(), `tankobon-critters-${process.pid}`);
mkdirSync(tmp, { recursive: true });
for (const mood of ["idle", "empty", "offline", "sleepy", "happy"]) {
  const svg = join(tmp, `${mood}.svg`);
  writeFileSync(svg, critterSVG({ seed: SEED, name: "tankobon", mood, size: 240 }));
  execFileSync("inkscape", [svg, "--export-type=png", `--export-filename=${join(out, `critter_${mood}.png`)}`, "--export-width=360"],
    { stdio: "ignore" });
  console.log(`critter_${mood}.png`);
}
rmSync(tmp, { recursive: true, force: true });
