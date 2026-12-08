import { mkdir, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';

const assetsDir = resolve('docs/assets');
const FONT = "Roboto,system-ui,-apple-system,'Segoe UI',Helvetica,Arial,sans-serif";

const escapeXml = value => String(value)
  .replaceAll('&', '&amp;')
  .replaceAll('<', '&lt;')
  .replaceAll('>', '&gt;')
  .replaceAll('"', '&quot;')
  .replaceAll("'", '&apos;');

function roundedCornersPath(x, y, w, h, [tl, tr, br, bl]) {
  const x1 = x + w;
  const y1 = y + h;
  return [
    `M ${(x + tl).toFixed(2)} ${y.toFixed(2)}`,
    `H ${(x1 - tr).toFixed(2)}`,
    `A ${tr} ${tr} 0 0 1 ${x1.toFixed(2)} ${(y + tr).toFixed(2)}`,
    `V ${(y1 - br).toFixed(2)}`,
    `A ${br} ${br} 0 0 1 ${(x1 - br).toFixed(2)} ${y1.toFixed(2)}`,
    `H ${(x + bl).toFixed(2)}`,
    `A ${bl} ${bl} 0 0 1 ${x.toFixed(2)} ${(y1 - bl).toFixed(2)}`,
    `V ${(y + tl).toFixed(2)}`,
    `A ${tl} ${tl} 0 0 1 ${(x + tl).toFixed(2)} ${y.toFixed(2)} Z`,
  ].join(' ');
}

const palettes = {
  helpWanted: { dark: ['#D2E3FF', '#132C54'], light: ['#E0ECFF', '#132C54'] },
  guide: { dark: ['#E3D6FC', '#311D5A'], light: ['#ECE3FE', '#311D5A'] },
  discussions: { dark: ['#FAE3B4', '#4B3409'], light: ['#FDF0CF', '#4B3409'] },
};

const icons = {
  helpWanted: `
    <g transform="translate(-8.2 -8.2) scale(0.68)">
      <path fill="currentColor" d="M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z"/>
    </g>
  `,
  guide: `
    <g transform="translate(-8.2 -8.2) scale(0.68)">
      <path fill="currentColor" d="M18 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 4h5v8l-2.5-1.5L6 12V4z"/>
    </g>
  `,
  discussions: `
    <g transform="translate(-8.2 -8.2) scale(0.68)">
      <path fill="currentColor" d="M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 10H6v-2h12v2zm0-3H6V7h12v2z"/>
    </g>
  `,
};

function makeCompactChip({ key, title, label, vw, mw, padLeft, padRight, corners, mobile = false, light = false }) {
  const [bg, fg] = palettes[key][light ? 'light' : 'dark'];
  const w = mobile ? mw : vw;
  const h = mobile ? 28 : 36;
  const left = mobile ? 1.5 : padLeft;
  const right = mobile ? 1.5 : padRight;
  const shapeW = vw - left - right;
  const activeCorners = mobile ? [13, 13, 13, 13] : corners;
  const body = roundedCornersPath(left, 0, shapeW, 36, activeCorners);
  const iconCx = left + 21;
  const textX = left + 35;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${vw} 36" role="img" aria-label="${escapeXml(title)}">
  <title>${escapeXml(title)}</title>
  <path d="${body}" fill="${bg}"/>
  <g transform="translate(${iconCx} 18)" style="color:${fg}">
    ${icons[key].trim()}
  </g>
  <text x="${textX}" y="22.4" fill="${fg}" font-family="${FONT}" font-size="13" font-weight="600" letter-spacing="0.04">${escapeXml(label)}</text>
</svg>
`;
}

await mkdir(assetsDir, { recursive: true });

const specs = [
  {
    file: 'levyra-first-steps-help-wanted',
    key: 'helpWanted',
    title: 'Browse open help wanted issues',
    label: 'Help wanted',
    vw: 126,
    mw: 102,
    padLeft: 0,
    padRight: 1.5,
    corners: [18, 7, 7, 18],
  },
  {
    file: 'levyra-first-steps-guide',
    key: 'guide',
    title: 'Read the Levyra First Steps contributing guide',
    label: 'First steps',
    vw: 116,
    mw: 94,
    padLeft: 1.5,
    padRight: 1.5,
    corners: [7, 7, 7, 7],
  },
  {
    file: 'levyra-first-steps-discussions',
    key: 'discussions',
    title: 'Join Levyra GitHub Discussions',
    label: 'Discussions',
    vw: 126,
    mw: 102,
    padLeft: 1.5,
    padRight: 0,
    corners: [7, 18, 18, 7],
  },
];

const writes = [];
for (const light of [false, true]) {
  for (const mobile of [false, true]) {
    const suffix = `${mobile ? '-mobile' : ''}${light ? '-light' : ''}.svg`;
    for (const spec of specs) {
      writes.push(
        writeFile(
          resolve(assetsDir, `${spec.file}${suffix}`),
          makeCompactChip({ ...spec, mobile, light }),
          'utf8',
        ),
      );
    }
  }
}

await Promise.all(writes);
console.log(`Generated ${writes.length} compact Levyra First Steps chips.`);
