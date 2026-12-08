import { readFile, writeFile } from 'node:fs/promises';
import { pathToFileURL } from 'node:url';

export const START_MARKER = '<!-- LEVYRA-CONTRIBUTORS:START -->';
export const END_MARKER = '<!-- LEVYRA-CONTRIBUTORS:END -->';

const GITHUB_LOGIN_RE = /^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$/;

const escapeHtml = value => String(value)
  .replaceAll('&', '&amp;')
  .replaceAll('<', '&lt;')
  .replaceAll('>', '&gt;')
  .replaceAll('"', '&quot;')
  .replaceAll("'", '&#39;');

export function filterHumanContributors(entries) {
  if (!Array.isArray(entries)) {
    throw new Error('Contributors payload must be an array');
  }

  const byLogin = new Map();
  for (const entry of entries) {
    if (!entry || entry.type !== 'User') continue;
    const login = String(entry.login ?? '').trim();
    const id = Number(entry.id);
    const contributions = Number(entry.contributions ?? 0);
    if (!login || login.toLowerCase().endsWith('[bot]')) continue;
    if (!GITHUB_LOGIN_RE.test(login)) continue;
    if (!Number.isInteger(id) || id <= 0) continue;
    if (!Number.isFinite(contributions) || contributions <= 0) continue;

    const key = login.toLowerCase();
    const existing = byLogin.get(key);
    if (!existing || contributions > existing.contributions) {
      byLogin.set(key, { login, id, contributions });
    }
  }

  return [...byLogin.values()].sort((a, b) => {
    if (b.contributions !== a.contributions) return b.contributions - a.contributions;
    return a.login.toLowerCase().localeCompare(b.login.toLowerCase());
  });
}

export function renderContributorWall(contributors) {
  if (contributors.length === 0) {
    throw new Error('Refusing to write an empty contributor wall');
  }

  const items = contributors.map(({ login, id }) => {
    const safeLogin = escapeHtml(login);
    const profileUrl = `https://github.com/${encodeURIComponent(login)}`;
    const avatarUrl = `https://avatars.githubusercontent.com/u/${id}?v=4&amp;s=112`;
    return `  <a href="${profileUrl}" title="${safeLogin}"><img src="${avatarUrl}" width="56" height="56" alt="${safeLogin}"></a>`;
  });

  return [
    '<p align="center">',
    ...items,
    '</p>',
  ].join('\n');
}

export function replaceContributorSection(markdown, wallHtml) {
  const startIndex = markdown.indexOf(START_MARKER);
  const endIndex = markdown.indexOf(END_MARKER);
  if (startIndex < 0 || endIndex < 0 || endIndex <= startIndex) {
    throw new Error(`Missing or invalid contributor markers (${START_MARKER} ... ${END_MARKER})`);
  }

  const eol = markdown.includes('\r\n') ? '\r\n' : '\n';
  const normalizedWall = wallHtml.replaceAll('\r\n', '\n').replaceAll('\n', eol);
  const before = markdown.slice(0, startIndex + START_MARKER.length);
  const after = markdown.slice(endIndex);
  return `${before}${eol}${normalizedWall}${eol}${after}`;
}

async function fetchContributors(repository, bearer) {
  const headers = {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'Levyra-Contributor-Wall-Updater',
    'X-GitHub-Api-Version': '2022-11-28',
  };
  if (bearer) headers.Authorization = `Bearer ${bearer}`;

  const all = [];
  for (let page = 1; page <= 100; page += 1) {
    const url = `https://api.github.com/repos/${repository}/contributors?per_page=100&page=${page}`;
    const response = await fetch(url, { headers, signal: AbortSignal.timeout(15000) });
    if (!response.ok) {
      throw new Error(`GitHub API request failed with ${response.status}: ${await response.text()}`);
    }
    const batch = await response.json();
    if (!Array.isArray(batch)) {
      throw new Error('GitHub contributors endpoint returned a non-array response');
    }
    all.push(...batch);
    if (batch.length < 100) return all;
  }
  throw new Error('Contributor pagination exceeded 100 pages');
}

function parseArgs(argv) {
  const options = {
    readmePath: 'README.md',
    fixturePath: null,
    checkOnly: false,
  };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--readme' && argv[i + 1]) {
      options.readmePath = argv[++i];
    } else if (arg === '--fixture' && argv[i + 1]) {
      options.fixturePath = argv[++i];
    } else if (arg === '--check') {
      options.checkOnly = true;
    } else {
      throw new Error(`Unknown argument: ${arg}`);
    }
  }
  return options;
}

async function main() {
  const options = parseArgs(process.argv.slice(2));
  const repository = process.env.GITHUB_REPOSITORY || 'LUC4N3X/Levyra-deepsound';
  const bearer = process.env.GITHUB_TOKEN || '';

  const rawContributors = options.fixturePath
    ? JSON.parse(await readFile(options.fixturePath, 'utf8'))
    : await fetchContributors(repository, bearer);

  const contributors = filterHumanContributors(rawContributors);
  const wallHtml = renderContributorWall(contributors);
  const current = await readFile(options.readmePath, 'utf8');
  const updated = replaceContributorSection(current, wallHtml);

  if (options.checkOnly) {
    if (updated !== current) {
      console.error('Contributor wall in README is out of date.');
      process.exitCode = 1;
    }
    return;
  }

  if (updated !== current) {
    await writeFile(options.readmePath, updated, 'utf8');
    console.log(`Updated contributor wall with ${contributors.length} contributors.`);
  } else {
    console.log(`Contributor wall is already up to date (${contributors.length} contributors).`);
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  await main();
}
