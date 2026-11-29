/* =========================================================================
   Export the game's content to JSON so the Java port uses exactly the same
   story, maps, tapes, achievements and translations as the web build.

   Run from the repo root:   "$FREEBUFF_BUN" tools/export_java_data.js
   Writes java/data/*.json (regenerate whenever js/surf content changes).
   ========================================================================= */
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const out = join(root, 'java', 'data');
mkdirSync(out, { recursive: true });

const S = await import(join(root, 'js/surf/story.js'));
const M = await import(join(root, 'js/surf/maps.js'));
const D = await import(join(root, 'js/surf/dialogues.js'));
const T = await import(join(root, 'js/surf/locale_text.js'));
const I = await import(join(root, 'js/engine/i18n.js'));
const MG = await import(join(root, 'js/surf/minigames.js'));
const MODS = await import(join(root, 'js/surf/mods.js'));

const clean = (v) => JSON.parse(JSON.stringify(v, (k, val) => (typeof val === 'function' ? undefined : val)));

/* ---------------------------------------------------------------- story */
const story = {};
for (const [k, v] of Object.entries(S)) {
  story[k] = clean(v);
}
writeFileSync(join(out, 'story.json'), JSON.stringify(story));

/* ----------------------------------------------------------------- maps */
const ids = [...M.MAP_ORDER, 'vila2000'];
const maps = { order: M.MAP_ORDER, meta: clean(M.MAP_META), themes: clean(M.THEMES), maps: {} };
for (const id of ids) {
  const m = M.getMap(id);
  maps.maps[id] = clean({
    id, name: m.name, theme: m.theme, w: m.w, h: m.h, rows: m.rows,
    props: m.props, gates: m.gates, relics: m.relics, spawn: m.spawn,
    dock: m.dock, pois: m.pois, labels: m.labels, beacon: m.beacon,
    noExpand: m.noExpand, baseSize: m.baseSize,
  });
}
writeFileSync(join(out, 'maps.json'), JSON.stringify(maps));

/* ------------------------------------------------------------- translate */
writeFileSync(join(out, 'dialogues.json'), JSON.stringify(clean(D.DIALOGUE)));
writeFileSync(join(out, 'locale_text.json'), JSON.stringify(clean(T.TEXT)));

/* The engine lexicon is a private const inside i18n.js. Pull the object
   literal out at build time so the Java port translates the same labels. */
const i18nSrc = await Bun.file(join(root, 'js/engine/i18n.js')).text();
const lexStart = i18nSrc.indexOf('const LEX = {');
const lexEnd = i18nSrc.indexOf('\n};', lexStart);
const lexLiteral = i18nSrc.slice(lexStart + 'const LEX = '.length, lexEnd + 2);
const LEX = new Function('return ' + lexLiteral)();
writeFileSync(join(out, 'lexicon.json'), JSON.stringify(LEX));
console.log('lexicon entries:', Object.keys(LEX).length);
I.setLocale('pt');

/* ---------------------------------------------------------------- arcade */
writeFileSync(join(out, 'minigames.json'), JSON.stringify(clean(MG.MINIGAMES)));
writeFileSync(join(out, 'mods.json'), JSON.stringify(clean(MODS.BUILTIN_MODS)));

/* -------------------------------------------------------- audio manifest */
const audio = JSON.parse(await Bun.file(join(root, 'audio/manifest.json')).text());
writeFileSync(join(out, 'audio.json'), JSON.stringify(audio));

console.log('story keys:', Object.keys(story).length);
console.log('maps:', Object.keys(maps.maps).join(', '));
console.log('THEMES sample:', JSON.stringify(maps.themes.pool).slice(0, 300));
const mm = maps.maps.fy_pool_day;
console.log('map keys:', Object.keys(mm).join(','));
console.log('map dims:', mm.w, mm.h, 'rows:', mm.rows.length, 'props:', mm.props.length,
  'gates:', mm.gates.length, 'relics:', mm.relics.length, 'spawn:', JSON.stringify(mm.spawn));
console.log('chapter[0]:', JSON.stringify(story.CHAPTERS[0]).slice(0, 900));
console.log('cast[naldo]:', JSON.stringify(story.CAST.naldo));
console.log('tape[0]:', JSON.stringify(story.TAPES[0]));
console.log('achv[0]:', JSON.stringify(story.ACHIEVEMENTS[0]));
console.log('relic:', JSON.stringify(story.RELICS.cd));
console.log('trick:', JSON.stringify(story.TRICKS));
console.log('dialogue entries:', Object.keys(D.DIALOGUE).length, 'text entries:', Object.keys(T.TEXT).length);
console.log('codes:', JSON.stringify(story.SECRET_CODES));
console.log('ranks:', JSON.stringify(story.RANKS));
console.log('wrote', out);
