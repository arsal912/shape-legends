#!/usr/bin/env node
// Builds the launcher icon layers and the 512 px Play icon from the design's ST08-PlayIcon512 board
// (fighter seed 2012, Fire Blitz Epic, victory pose) using headless Chrome.
// Run from the repo root:  node tools/make_icons.mjs
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fighterInner } from './fighter_svg.mjs';

const chrome = process.env.CHROME || 'google-chrome';
const hero = { seed: 2012, pose: 'victory', forceElement: 'Fire', forceClass: 'Blitz', forceRarity: 'Epic' };

const BG = `<defs><radialGradient id="icbg" cx="0.5" cy="0.42" r="0.75"><stop offset="0" stop-color="#8B5CF6"/><stop offset="0.55" stop-color="#4F46E5"/><stop offset="1" stop-color="#1E1A52"/></radialGradient></defs>
<rect width="512" height="512" fill="url(#icbg)"/>
<g fill="#FFFFFF" opacity="0.07"><path d="M256 216 L120 0 L180 0 Z M256 216 L330 0 L392 0 Z M256 216 L512 120 L512 180 Z M256 216 L0 120 L0 180 Z M256 216 L512 400 L512 470 Z M256 216 L0 400 L0 470 Z"/></g>
<path d="M256 96 L390 174 L390 330 L256 408 L122 330 L122 174 Z" fill="none" stroke="#5EEAD4" stroke-opacity="0.35" stroke-width="6"/>
<ellipse cx="256" cy="378" rx="150" ry="24" fill="#0B1020" opacity="0.3"/>`;

// Play icon: the board exactly (fighter 340 px wide at 86,64).
const fg512 = (props, opts) => `<g transform="translate(86 64) scale(1.7)">${fighterInner(props, opts)}</g>`;
const play = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">${BG}${fg512(hero)}</svg>`;

// Adaptive icon: 108 dp canvas, content must sit inside the 66 dp safe circle, so the
// foreground is the board's fighter scaled down around the centre.
const adaptive = (inner) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><g transform="translate(256 256) scale(0.86) translate(-256 -232)">${inner}</g></svg>`;
const background = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">${BG}</svg>`;
const foreground = adaptive(fg512(hero, { showShadow: false, showAura: false }));
const monochrome = adaptive(fg512({ ...hero, silhouette: true }, { showShadow: false, showAura: false })).replace(/#101426/g, '#000000');

const tmp = mkdtempSync(join(tmpdir(), 'icons-'));
function render(svg, size, out) {
  const html = join(tmp, 'i.html');
  writeFileSync(html, `<!doctype html><html><body style="margin:0;background:transparent"><div style="width:${size}px;height:${size}px">${svg.replace('width="512" height="512"', `width="${size}" height="${size}"`)}</div></body></html>`);
  execFileSync(chrome, ['--headless', '--disable-gpu', '--hide-scrollbars', '--default-background-color=00000000',
    `--window-size=${size},${size}`, `--screenshot=${out}`, `file://${html}`], { stdio: 'ignore' });
}
const dens = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
for (const [d, m] of Object.entries(dens)) {
  const dir = `app/src/main/res/mipmap-${d}`;
  mkdirSync(dir, { recursive: true });
  const s = Math.round(108 * m);
  render(background, s, `${dir}/ic_launcher_background.png`);
  render(foreground, s, `${dir}/ic_launcher_foreground.png`);
  render(monochrome, s, `${dir}/ic_launcher_monochrome.png`);
  // No legacy square ic_launcher.png: minSdk 26 always uses the adaptive icon above.
}
mkdirSync('store', { recursive: true });
render(play, 512, 'store/play-icon-512.png');
rmSync(tmp, { recursive: true, force: true });
console.log('icons written');
