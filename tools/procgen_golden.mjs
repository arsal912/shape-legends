#!/usr/bin/env node
// Writes game/src/test/resources/golden/genome_v1.json from the design's JS reference generator
// (design/canvas/project/ShapeFighter.dc.html). GenomeParityTest checks the Kotlin port against it.
// Run from the repo root:  node tools/procgen_golden.mjs
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';

const src = readFileSync('design/canvas/project/ShapeFighter.dc.html', 'utf8');
const script = src.match(/<script type="text\/x-dc" data-dc-script[^>]*>([\s\S]*?)<\/script>/)[1];
const Component = new Function('DCLogic', script + '\nreturn Component;')(class {});
const D = Component.D;

const cases = [];
const add = (seed, fe = '', fc = '', fr = '') => {
  const g = Component.genome(seed, fe, fc, fr);
  cases.push({ seed, fe, fc, fr, g: {
    element: g.element, class: g.class, rarity: g.rarity, body: g.body, pattern: g._i.pattern, eyes: g._i.eyes,
    mouth: g._i.mouth, limb: g._i.limb, head: g._i.head, back: g._i.back, weapon: g.weapon, palette: g.palette,
    size: g.size, name: g.name, epithet: g.epithet } });
};
for (let s = 0; s < 2000; s++) add(s);
for (const s of [1207, 2012, 4242, 65535, 2147483647, 2147483648, 4294967295, 3000000000]) add(s);
const E = ['', ...D.ELEMENTS], C = ['', ...D.CLASSES], R = ['', ...D.RARITIES];
let k = 0;
for (let s = 10000; s < 10300; s++, k++) add(s, E[k % 7], C[(k >> 1) % 5], R[(k >> 2) % 6]);

const paths = {
  body: Object.fromEntries(Object.entries(D.BODY).map(([k, v]) => [k, v.d])),
  patterns: D.PATTERN_D,
  eyes: D.EYES.map(e => [e.b, e.p]),
  mouths: D.MOUTHS,
  limbs: D.LIMB_D,
  heads: D.HEAD_D,
  backs: D.BACK.map(b => b.d),
  weapons: Object.fromEntries(Object.entries(D.WEAPONS).map(([k, v]) => [k, v.d])),
  expr: { hurt: D.EXPR.hurt.p, ko: D.EXPR.ko.p },
};
const rng = Component.rng(123456789);
const stream = Array.from({ length: 64 }, () => rng());

mkdirSync('game/src/test/resources/golden', { recursive: true });
writeFileSync('game/src/test/resources/golden/genome_v1.json', JSON.stringify({ stream, cases, paths }));
console.log(`wrote ${cases.length} genome cases, ${stream.length} PRNG values`);
