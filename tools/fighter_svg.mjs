// Renders a ShapeFighter to a standalone SVG string using the design's own generator code
// (design/canvas/project/ShapeFighter.dc.html). Shared by the icon and store-asset tools.
import { readFileSync } from 'node:fs';

const src = readFileSync(new URL('../design/canvas/project/ShapeFighter.dc.html', import.meta.url), 'utf8');
const script = src.match(/<script type="text\/x-dc" data-dc-script[^>]*>([\s\S]*?)<\/script>/)[1];
export const Component = new Function('DCLogic', script + '\nreturn Component;')(class { constructor(p) { this.props = p; } });

export function fighterSvg(props, { showShadow = true, showAura = true } = {}) {
  const c = new Component(props);
  c.props = props;
  const v = c.renderVals().v;
  const limbs = v.limbs.map(l => `<path d="${l.d}" transform="${l.tf}" fill="${v.limbFill}" fill-rule="evenodd" stroke="${v.ink}" stroke-width="2.5" stroke-linejoin="round"/>`).join('');
  const sparkles = v.sparkles.map(s => `<path d="${s.d}" fill="${s.c}" opacity="0.95"/>`).join('');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 220" width="200" height="220" overflow="visible">
<defs>
<radialGradient id="${v.idAura}" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="${v.glow}" stop-opacity="${v.auraOp}"/><stop offset="1" stop-color="${v.glow}" stop-opacity="0"/></radialGradient>
<linearGradient id="${v.idBody}" x1="0" y1="0" x2="0.35" y2="1"><stop offset="0" stop-color="${v.c1}"/><stop offset="1" stop-color="${v.c2}"/></linearGradient>
<clipPath id="${v.idClip}"><path d="${v.bodyD}"/></clipPath>
</defs>
${showShadow ? `<ellipse cx="100" cy="200" rx="${v.shadowRx}" ry="7" fill="#000000" opacity="0.35"/>` : ''}
${showAura ? `<circle cx="100" cy="108" r="98" fill="${v.auraFill}"/>` : ''}
<g transform="${v.rootTf}">
<path d="${v.backD}" transform="${v.backTf}" fill="${v.backFill}" fill-rule="evenodd" opacity="${v.backOp}" stroke="${v.ink}" stroke-width="2" stroke-linejoin="round"/>
<path d="${v.weaponBackD}" transform="${v.weaponTf}" fill="${v.weaponFill}" fill-rule="evenodd" stroke="${v.ink}" stroke-width="2.5" stroke-linejoin="round"/>
<path d="${v.bodyD}" fill="${v.bodyFill}" stroke="${v.ink}" stroke-width="3.5" stroke-linejoin="round"/>
<g clip-path="${v.clipRef}">
<path d="${v.patternD}" fill="${v.patternFill}" fill-rule="evenodd" opacity="${v.patternOp}"/>
<ellipse cx="-16" cy="-26" rx="26" ry="12" transform="rotate(-24 -16 -26)" fill="#FFFFFF" opacity="${v.shineOp}"/>
<ellipse cx="10" cy="46" rx="56" ry="20" fill="${v.ink}" opacity="${v.shadeOp}"/>
</g>
<g transform="${v.faceTf}">
<path d="${v.eyeB}" fill="${v.eyeBFill}" stroke="${v.eyeBStroke}" stroke-width="1.5"/>
<path d="${v.eyeP}" fill="${v.eyePFill}"/>
<path d="${v.mouthD}" fill="${v.faceInk}"/>
</g>
<path d="${v.headD}" transform="${v.headTf}" fill="${v.headFill}" fill-rule="evenodd" stroke="${v.ink}" stroke-width="2.5" stroke-linejoin="round"/>
${limbs}
<path d="${v.weaponFrontD}" transform="${v.weaponTf}" fill="${v.weaponFill}" fill-rule="evenodd" stroke="${v.ink}" stroke-width="2.5" stroke-linejoin="round"/>
</g>
${sparkles}
</svg>`.replace(/<path d=""[^>]*\/>/g, '');
}

/** The SVG body without the outer <svg> wrapper, for nesting inside other SVGs. */
export function fighterInner(props, opts) {
  return fighterSvg(props, opts).replace(/^<svg[^>]*>/, '').replace(/<\/svg>$/, '');
}
