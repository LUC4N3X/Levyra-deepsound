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

function scallopPath(cx, cy, rValley, rPeak, lobes = 10) {
  const step = (2 * Math.PI) / lobes;
  const halfStep = step / 2;
  const dMid = rValley * Math.cos(halfStep);
  const chord = 2 * rValley * Math.sin(halfStep);
  const sagitta = rPeak - dMid;
  const radius = sagitta / 2 + (chord ** 2) / (8 * sagitta);
  const x0 = cx + rValley * Math.sin(-halfStep);
  const y0 = cy - rValley * Math.cos(-halfStep);
  const parts = [`M ${x0.toFixed(2)} ${y0.toFixed(2)}`];
  for (let i = 0; i < lobes; i += 1) {
    const aEnd = (i + 0.5) * step;
    const xEnd = cx + rValley * Math.sin(aEnd);
    const yEnd = cy - rValley * Math.cos(aEnd);
    parts.push(`A ${radius.toFixed(2)} ${radius.toFixed(2)} 0 0 1 ${xEnd.toFixed(2)} ${yEnd.toFixed(2)}`);
  }
  parts.push('Z');
  return parts.join(' ');
}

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
  contribute: { dark: ['#CBEFE0', '#144230'], light: ['#DCF6EB', '#144230'] },
  helpWanted: { dark: ['#D2E3FF', '#132C54'], light: ['#E0ECFF', '#132C54'] },
  guide: { dark: ['#E3D6FC', '#311D5A'], light: ['#ECE3FE', '#311D5A'] },
  discussions: { dark: ['#FAE3B4', '#4B3409'], light: ['#FDF0CF', '#4B3409'] },
};

const icons = {
  contribute: `
    <g transform="translate(-11 -11) scale(0.9167)">
      <path fill="currentColor" d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-1 14.5v-3.5H7.5v-2H11V7.5h2V11h3.5v2H13v3.5h-2z"/>
    </g>
  `,
  helpWanted: `
    <g transform="translate(-11 -11) scale(0.9167)">
      <path fill="currentColor" d="M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z"/>
    </g>
  `,
  guide: `
    <g transform="translate(-11 -11) scale(0.9167)">
      <path fill="currentColor" d="M18 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 4h5v8l-2.5-1.5L6 12V4z"/>
    </g>
  `,
  discussions: `
    <g transform="translate(-11 -11) scale(0.9167)">
      <path fill="currentColor" d="M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 10H6v-2h12v2zm0-3H6V7h12v2z"/>
    </g>
  `,
  stepFlag: `
    <g transform="translate(-9 -9) scale(0.75)">
      <path fill="currentColor" d="M14.4 6L14 4H5v17h2v-7h5.6l.4 2h7V6h-5.6z"/>
    </g>
  `,
};

function makeActionButton({ key, title, label, vw, mw, padLeft, padRight, corners, mobile = false, light = false }) {
  const [bg, fg] = palettes[key][light ? 'light' : 'dark'];
  const viewWidth = vw;
  const w = mobile ? mw : vw;
  const h = mobile ? 41 : 48;
  const left = mobile ? 2 : padLeft;
  const right = mobile ? 2 : padRight;
  const shapeW = viewWidth - left - right;
  const activeCorners = mobile ? [16, 16, 16, 16] : corners;
  const body = roundedCornersPath(left, 0, shapeW, 48, activeCorners);
  const iconCx = left + 26;
  const textX = left + 45;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${viewWidth} 48" role="img" aria-label="${escapeXml(title)}">
  <title>${escapeXml(title)}</title>
  <path d="${body}" fill="${bg}"/>
  <g transform="translate(${iconCx} 24)" style="color:${fg}">
    ${icons[key].trim()}
  </g>
  <text x="${textX}" y="29.3" fill="${fg}" font-family="${FONT}" font-size="14.5" font-weight="600" letter-spacing="0.05">${escapeXml(label)}</text>
</svg>
`;
}

const STEPS = [
  {
    number: '1',
    title: 'Pick a starter task',
    line1: 'Find a good first issue,',
    line2: 'help wanted, or Weblate task.',
    palette: palettes.contribute,
  },
  {
    number: '2',
    title: 'Build and test',
    line1: 'Branch from main, run gradlew,',
    line2: 'and run the fast quality gate.',
    palette: palettes.helpWanted,
  },
  {
    number: '3',
    title: 'Open your PR',
    line1: 'Focus on one problem and',
    line2: 'complete the PR template.',
    palette: palettes.guide,
  },
];

function makeFirstStepsCard({ mobile = false, light = false }) {
  const theme = light
    ? {
        title: '#161F33',
        sub: '#546584',
        cardBg: '#F4F7FE',
        cardStroke: '#D8E3F6',
        cardTitle: '#161F33',
        cardText: '#495B7A',
        pillBg: '#DCF6EB',
        pillFg: '#144230',
        connector: '#C2D3EE',
      }
    : {
        title: '#EEF3FC',
        sub: '#96A7C4',
        cardBg: '#141B2B',
        cardStroke: '#25324B',
        cardTitle: '#EEF3FC',
        cardText: '#9EB0CE',
        pillBg: '#CBEFE0',
        pillFg: '#144230',
        connector: '#2E3F5E',
      };

  const overlinePath = roundedCornersPath(20, 12, 198, 32, [16, 7, 16, 7]);
  const overlineRosette = scallopPath(38, 28, 8.2, 10.2, 10);

  if (mobile) {
    const width = 420;
    const height = 434;
    const cards = STEPS.map((step, index) => {
      const y = 118 + index * 102;
      const [badgeBg, badgeFg] = step.palette[light ? 'light' : 'dark'];
      const cardPath = roundedCornersPath(20, y, 380, 90, [20, 10, 20, 10]);
      const rosette = scallopPath(52, y + 45, 16.5, 20.2, 10);
      return `  <path d="${cardPath}" fill="${theme.cardBg}" stroke="${theme.cardStroke}" stroke-width="1.2"/>
  <path d="${rosette}" fill="${badgeBg}"/>
  <text x="52" y="${y + 51}" text-anchor="middle" fill="${badgeFg}" font-size="16" font-weight="750">${step.number}</text>
  <text x="88" y="${y + 33}" fill="${theme.cardTitle}" font-size="15.5" font-weight="700">${escapeXml(step.title)}</text>
  <text x="88" y="${y + 54}" fill="${theme.cardText}" font-size="13" font-weight="500">${escapeXml(step.line1)}</text>
  <text x="88" y="${y + 73}" fill="${theme.cardText}" font-size="13" font-weight="500">${escapeXml(step.line2)}</text>`;
    }).join('\n');

    return `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" role="img" aria-label="Levyra First Steps: three steps from picking a task to opening your first pull request">
  <title>Levyra First Steps: three steps from picking a task to opening your first pull request</title>
  <style>
    text { font-family: ${FONT}; }
  </style>
  <path d="${overlinePath}" fill="${theme.pillBg}"/>
  <path d="${overlineRosette}" fill="${theme.pillFg}" fill-opacity="0.12"/>
  <g transform="translate(38 28)" style="color:${theme.pillFg}">
    ${icons.stepFlag.trim()}
  </g>
  <text x="55" y="32" fill="${theme.pillFg}" font-size="10.5" font-weight="700" letter-spacing="0.8">LEVYRA FIRST STEPS</text>
  <text x="20" y="75" fill="${theme.title}" font-size="22" font-weight="700" letter-spacing="-0.3">Your path to a first PR</text>
  <text x="20" y="98" fill="${theme.sub}" font-size="13" font-weight="500">Android, Windows, Linux, docs, and translations.</text>
${cards}
</svg>
`;
  }

  const width = 900;
  const height = 266;
  const cardWidth = 272;
  const cardGap = 22;
  const startX = 20;
  const cardY = 122;
  const cardH = 128;

  const connectors = [0, 1].map(index => {
    const x1 = startX + (index + 1) * cardWidth + index * cardGap + 3;
    const x2 = x1 + cardGap - 6;
    const cy = cardY + cardH / 2;
    return `  <line x1="${x1}" y1="${cy}" x2="${x2}" y2="${cy}" stroke="${theme.connector}" stroke-width="2" stroke-linecap="round"/>`;
  }).join('\n');

  const cards = STEPS.map((step, index) => {
    const x = startX + index * (cardWidth + cardGap);
    const [badgeBg, badgeFg] = step.palette[light ? 'light' : 'dark'];
    const cardPath = roundedCornersPath(x, cardY, cardWidth, cardH, [22, 10, 22, 10]);
    const rosette = scallopPath(x + 34, cardY + 34, 15.5, 19.0, 10);
    return `  <path d="${cardPath}" fill="${theme.cardBg}" stroke="${theme.cardStroke}" stroke-width="1.2"/>
  <path d="${rosette}" fill="${badgeBg}"/>
  <text x="${x + 34}" y="${cardY + 39.5}" text-anchor="middle" fill="${badgeFg}" font-size="15.5" font-weight="750">${step.number}</text>
  <text x="${x + 64}" y="${cardY + 39}" fill="${theme.cardTitle}" font-size="16" font-weight="700">${escapeXml(step.title)}</text>
  <text x="${x + 20}" y="${cardY + 80}" fill="${theme.cardText}" font-size="13.2" font-weight="500">${escapeXml(step.line1)}</text>
  <text x="${x + 20}" y="${cardY + 101}" fill="${theme.cardText}" font-size="13.2" font-weight="500">${escapeXml(step.line2)}</text>`;
  }).join('\n');

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" role="img" aria-label="Levyra First Steps: three steps from picking a task to opening your first pull request">
  <title>Levyra First Steps: three steps from picking a task to opening your first pull request</title>
  <style>
    text { font-family: ${FONT}; }
  </style>
  <path d="${overlinePath}" fill="${theme.pillBg}"/>
  <path d="${overlineRosette}" fill="${theme.pillFg}" fill-opacity="0.12"/>
  <g transform="translate(38 28)" style="color:${theme.pillFg}">
    ${icons.stepFlag.trim()}
  </g>
  <text x="55" y="32" fill="${theme.pillFg}" font-size="10.5" font-weight="700" letter-spacing="0.8">LEVYRA FIRST STEPS</text>
  <text x="20" y="76" fill="${theme.title}" font-size="25" font-weight="700" letter-spacing="-0.4">Your path to a first pull request</text>
  <text x="20" y="100" fill="${theme.sub}" font-size="13.5" font-weight="500">Pick a task across Android, Windows, Linux, documentation, or translations.</text>
${connectors}
${cards}
</svg>
`;
}

await mkdir(assetsDir, { recursive: true });

const writes = [];
for (const light of [false, true]) {
  for (const mobile of [false, true]) {
    const suffix = `${mobile ? '-mobile' : ''}${light ? '-light' : ''}.svg`;

    writes.push(
      writeFile(
        resolve(assetsDir, `levyra-first-steps-card${suffix}`),
        makeFirstStepsCard({ mobile, light }),
        'utf8',
      ),
      writeFile(
        resolve(assetsDir, `levyra-first-steps-contribute${suffix}`),
        makeActionButton({
          key: 'contribute',
          title: 'Browse good first issues on GitHub Contribute',
          label: 'Good first issues',
          vw: 204,
          mw: 172,
          padLeft: 0,
          padRight: 1.5,
          corners: [24, 9, 9, 24],
          mobile,
          light,
        }),
        'utf8',
      ),
      writeFile(
        resolve(assetsDir, `levyra-first-steps-help-wanted${suffix}`),
        makeActionButton({
          key: 'helpWanted',
          title: 'Browse open help wanted issues',
          label: 'Help wanted',
          vw: 158,
          mw: 138,
          padLeft: 1.5,
          padRight: 1.5,
          corners: [9, 9, 9, 9],
          mobile,
          light,
        }),
        'utf8',
      ),
      writeFile(
        resolve(assetsDir, `levyra-first-steps-guide${suffix}`),
        makeActionButton({
          key: 'guide',
          title: 'Read the Levyra First Steps contributing guide',
          label: 'First steps guide',
          vw: 204,
          mw: 172,
          padLeft: 1.5,
          padRight: 1.5,
          corners: [9, 9, 9, 9],
          mobile,
          light,
        }),
        'utf8',
      ),
      writeFile(
        resolve(assetsDir, `levyra-first-steps-discussions${suffix}`),
        makeActionButton({
          key: 'discussions',
          title: 'Join Levyra GitHub Discussions',
          label: 'Discussions',
          vw: 158,
          mw: 138,
          padLeft: 1.5,
          padRight: 0,
          corners: [9, 24, 24, 9],
          mobile,
          light,
        }),
        'utf8',
      ),
    );
  }
}

await Promise.all(writes);
console.log(`Generated ${writes.length} Levyra First Steps SVG assets.`);
