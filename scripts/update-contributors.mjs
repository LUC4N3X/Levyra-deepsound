import { execFile } from 'node:child_process';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { promisify } from 'node:util';

const execFileAsync = promisify(execFile);

export const START_MARKER = '<!-- LEVYRA-CONTRIBUTORS:START -->';
export const END_MARKER = '<!-- LEVYRA-CONTRIBUTORS:END -->';
export const AVATARS_DIR = 'docs/assets/contributors';

const GITHUB_LOGIN_RE = /^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?(?:\[bot\])?$/;
const GITHUB_AVATAR_URL_RE = /^https:\/\/avatars\.githubusercontent\.com\/(?:u|in)\/\d+(?:\?[^#]*)?$/;
const ALLOWED_AVATAR_MIME = new Set(['image/png', 'image/jpeg', 'image/webp', 'image/gif']);

const escapeHtml = value => String(value)
  .replaceAll('&', '&amp;')
  .replaceAll('<', '&lt;')
  .replaceAll('>', '&gt;')
  .replaceAll('"', '&quot;')
  .replaceAll("'", '&#39;');

export function slugForLogin(login) {
  return String(login)
    .toLowerCase()
    .replaceAll('[bot]', '-bot')
    .replace(/[^a-z0-9-]+/g, '-')
    .replace(/^-+|-+$/g, '');
}

export function profileUrlForEntry(entry) {
  const login = String(entry.login ?? '').trim();
  if (login.toLowerCase() === 'weblate') {
    return 'https://hosted.weblate.org/projects/levyra/android/';
  }
  if (entry.html_url && /^https:\/\/github\.com\/(?:apps\/)?[A-Za-z0-9-]+$/.test(entry.html_url)) {
    return entry.html_url;
  }
  if (login.toLowerCase().endsWith('[bot]')) {
    return `https://github.com/apps/${encodeURIComponent(login.slice(0, -5))}`;
  }
  return `https://github.com/${encodeURIComponent(login)}`;
}

export function avatarUrlForEntry(entry) {
  const rawAvatar = String(entry.avatar_url ?? '').trim();
  if (GITHUB_AVATAR_URL_RE.test(rawAvatar)) {
    const parsed = new URL(rawAvatar);
    parsed.searchParams.set('s', '100');
    return parsed.toString();
  }
  const id = Number(entry.id);
  return `https://avatars.githubusercontent.com/u/${id}?v=4&s=100`;
}

function isBotAccount(login, type) {
  const lower = login.toLowerCase();
  return type === 'Bot' || lower.endsWith('[bot]') || lower === 'weblate';
}

function normalizeContributor(entry) {
  if (!entry) return null;
  const type = String(entry.type ?? '');
  if (type !== 'User' && type !== 'Bot') return null;

  const login = String(entry.login ?? '').trim();
  const id = Number(entry.id);
  const contributions = Number(entry.contributions ?? 1);
  if (!GITHUB_LOGIN_RE.test(login) || !Number.isInteger(id) || id <= 0) return null;
  if (!Number.isFinite(contributions) || contributions <= 0) return null;

  return {
    login,
    slug: slugForLogin(login),
    id,
    type,
    isBot: isBotAccount(login, type),
    contributions,
    displayName: String(entry.displayName ?? login).trim() || login,
    profileUrl: profileUrlForEntry(entry),
    avatarUrl: avatarUrlForEntry(entry),
    avatarDataUri: typeof entry.avatarDataUri === 'string' ? entry.avatarDataUri : null,
  };
}

export function collectContributors(entries) {
  if (!Array.isArray(entries)) {
    throw new Error('Contributors payload must be an array');
  }

  const byLogin = new Map();
  for (const entry of entries) {
    const normalized = normalizeContributor(entry);
    if (!normalized) continue;
    const key = normalized.login.toLowerCase();
    const existing = byLogin.get(key);
    if (!existing || normalized.contributions > existing.contributions) {
      byLogin.set(key, normalized);
    }
  }

  return [...byLogin.values()].sort((a, b) => {
    if (a.isBot !== b.isBot) return a.isBot ? 1 : -1;
    if (b.contributions !== a.contributions) return b.contributions - a.contributions;
    return a.login.toLowerCase().localeCompare(b.login.toLowerCase());
  });
}

export function makeCircularAvatarSvg({ displayName, avatarDataUri }) {
  const label = escapeHtml(displayName);
  const imageNode = avatarDataUri
    ? `<image x="0" y="0" width="48" height="48" preserveAspectRatio="xMidYMid slice" clip-path="url(#avatar-clip)" href="${escapeHtml(avatarDataUri)}"/>`
    : `<circle cx="24" cy="24" r="23.5" fill="#1E293B"/>`;

  return `<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48" role="img" aria-label="${label}">
  <title>${label}</title>
  <defs>
    <clipPath id="avatar-clip">
      <circle cx="24" cy="24" r="23.5"/>
    </clipPath>
  </defs>
  ${imageNode}
  <circle cx="24" cy="24" r="23.5" fill="none" stroke="#8B949E" stroke-opacity="0.35" stroke-width="1"/>
</svg>
`;
}

export function renderContributorWall(contributors, avatarsDir = AVATARS_DIR) {
  if (contributors.length === 0) {
    throw new Error('Refusing to write an empty contributor wall');
  }

  const items = contributors.map(contributor => {
    const safeName = escapeHtml(contributor.displayName);
    const safeUrl = escapeHtml(contributor.profileUrl);
    const svgPath = `${avatarsDir}/${contributor.slug}.svg?v=2`;
    return `  <a href="${safeUrl}" title="${safeName}"><img src="${svgPath}" width="48" height="48" alt="${safeName}"></a>`;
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

async function githubRequestJson(url, bearer) {
  const parsed = new URL(url);
  if (parsed.protocol !== 'https:' || parsed.hostname !== 'api.github.com') {
    throw new Error(`Disallowed GitHub API host: ${parsed.hostname}`);
  }
  const headers = {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'Levyra-Contributor-Wall-Updater',
    'X-GitHub-Api-Version': '2022-11-28',
  };
  if (bearer) headers.Authorization = `Bearer ${bearer}`;

  const response = await fetch(parsed, { headers, signal: AbortSignal.timeout(15000) });
  if (!response.ok) {
    throw new Error(`GitHub API request failed with ${response.status}: ${await response.text()}`);
  }
  return response.json();
}

async function fetchUserDetails(login, bearer) {
  try {
    return await githubRequestJson(`https://api.github.com/users/${encodeURIComponent(login)}`, bearer);
  } catch {
    return null;
  }
}

async function fetchAvatarDataUri(avatarUrl) {
  const parsed = new URL(avatarUrl);
  if (parsed.protocol !== 'https:' || parsed.hostname !== 'avatars.githubusercontent.com') {
    throw new Error(`Disallowed avatar host: ${parsed.hostname}`);
  }
  const response = await fetch(parsed, {
    headers: { 'User-Agent': 'Levyra-Contributor-Wall-Updater' },
    signal: AbortSignal.timeout(15000),
  });
  if (!response.ok) {
    throw new Error(`Avatar fetch failed (${response.status}) for ${avatarUrl}`);
  }
  const contentType = String(response.headers.get('content-type') || 'image/png').split(';')[0].trim().toLowerCase();
  const mime = ALLOWED_AVATAR_MIME.has(contentType) ? contentType : 'image/png';
  const buffer = Buffer.from(await response.arrayBuffer());
  return `data:${mime};base64,${buffer.toString('base64')}`;
}

function recordExtraLogin(discovered, login, displayName, score) {
  const cleanLogin = String(login ?? '').trim();
  if (!cleanLogin || !GITHUB_LOGIN_RE.test(cleanLogin)) return;
  const key = cleanLogin.toLowerCase();
  if (!discovered.has(key)) {
    discovered.set(key, { login: cleanLogin, displayName, score });
  }
}

async function discoverLoginsFromGitLog(discovered) {
  try {
    const { stdout } = await execFileAsync('git', ['log', '--format=%ae%n%b'], { maxBuffer: 16 * 1024 * 1024 });
    if (/weblate\.org/i.test(stdout)) {
      recordExtraLogin(discovered, 'weblate', 'Weblate', 25);
    }
    if (/coderabbit/i.test(stdout)) {
      recordExtraLogin(discovered, 'coderabbitai[bot]', 'CodeRabbit', 20);
    }
    for (const match of stdout.matchAll(/Co-authored-by:\s*[^<\n]+<(?:\d+\+)?([A-Za-z0-9-]+(?:\[bot\])?)@users\.noreply\.github\.com>/gi)) {
      recordExtraLogin(discovered, match[1], match[1].trim(), 5);
    }
  } catch {
    // Shallow checkouts may omit git log history; continue with API data.
  }
}

const KNOWN_REVIEW_BOTS = new Map([
  ['coderabbitai[bot]', { displayName: 'CodeRabbit', score: 20 }],
  ['greptile-apps[bot]', { displayName: 'Greptile', score: 15 }],
]);

async function discoverLoginsFromApi(discovered, repository, bearer) {
  try {
    const recentPrs = await githubRequestJson(`https://api.github.com/repos/${repository}/pulls?state=all&per_page=20`, bearer);
    for (const pr of recentPrs) {
      if (pr?.merged_at && pr?.user?.login) {
        recordExtraLogin(discovered, pr.user.login, pr.user.login, 5);
      }
    }
    const recentComments = await githubRequestJson(
      `https://api.github.com/repos/${repository}/issues/comments?per_page=50&sort=updated&direction=desc`,
      bearer,
    );
    for (const comment of recentComments) {
      const login = String(comment?.user?.login ?? '').trim();
      const botMeta = comment?.user?.type === 'Bot' ? KNOWN_REVIEW_BOTS.get(login.toLowerCase()) : null;
      if (botMeta) {
        recordExtraLogin(discovered, login, botMeta.displayName, botMeta.score);
      }
    }
  } catch {
    // Optional enrichment only.
  }
}

async function discoverExtraLoginsFromGitAndReviews(repository, bearer) {
  const discovered = new Map();
  await discoverLoginsFromGitLog(discovered);
  await discoverLoginsFromApi(discovered, repository, bearer);
  return discovered;
}

async function fetchRepositoryContributors(repository, bearer) {
  const all = [];
  for (let page = 1; page <= 100; page += 1) {
    const batch = await githubRequestJson(
      `https://api.github.com/repos/${repository}/contributors?per_page=100&page=${page}`,
      bearer,
    );
    if (!Array.isArray(batch)) {
      throw new Error('GitHub contributors endpoint returned a non-array response');
    }
    all.push(...batch);
    if (batch.length < 100) break;
  }

  const known = new Set(all.map(item => String(item?.login ?? '').toLowerCase()).filter(Boolean));
  const extras = await discoverExtraLoginsFromGitAndReviews(repository, bearer);

  for (const [key, meta] of extras.entries()) {
    if (known.has(key)) continue;
    const profile = await fetchUserDetails(meta.login, bearer);
    if (!profile || !profile.id) continue;
    all.push({
      login: profile.login,
      id: profile.id,
      type: profile.type,
      html_url: profile.html_url,
      avatar_url: profile.avatar_url,
      contributions: meta.score,
      displayName: meta.displayName,
    });
    known.add(profile.login.toLowerCase());
  }

  return all;
}

function parseArgs(argv) {
  const options = {
    readmePath: 'README.md',
    avatarsDir: AVATARS_DIR,
    fixturePath: null,
    checkOnly: false,
  };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--readme' && argv[i + 1]) {
      options.readmePath = argv[++i];
    } else if (arg === '--avatars-dir' && argv[i + 1]) {
      options.avatarsDir = argv[++i];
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

async function readExistingText(path) {
  try {
    return await readFile(path, 'utf8');
  } catch {
    return null;
  }
}

async function main() {
  const options = parseArgs(process.argv.slice(2));
  const repository = process.env.GITHUB_REPOSITORY || 'LUC4N3X/Levyra-deepsound';
  const bearer = process.env.GITHUB_TOKEN || '';

  const rawContributors = options.fixturePath
    ? JSON.parse(await readFile(options.fixturePath, 'utf8'))
    : await fetchRepositoryContributors(repository, bearer);

  const contributors = collectContributors(rawContributors);
  const avatarUpdates = [];

  if (!options.fixturePath) {
    await Promise.all(
      contributors.map(async contributor => {
        contributor.avatarDataUri = await fetchAvatarDataUri(contributor.avatarUrl);
      }),
    );
  }

  if (!options.checkOnly) {
    await mkdir(options.avatarsDir, { recursive: true });
  }

  for (const contributor of contributors) {
    const targetPath = join(options.avatarsDir, `${contributor.slug}.svg`);
    const nextSvg = makeCircularAvatarSvg(contributor);
    const prevSvg = await readExistingText(targetPath);
    if (prevSvg !== nextSvg) {
      avatarUpdates.push({ targetPath, nextSvg });
    }
  }

  const wallHtml = renderContributorWall(contributors, options.avatarsDir.replaceAll('\\', '/'));
  const currentReadme = await readFile(options.readmePath, 'utf8');
  const updatedReadme = replaceContributorSection(currentReadme, wallHtml);

  if (options.checkOnly) {
    if (updatedReadme !== currentReadme || avatarUpdates.length > 0) {
      console.error('Contributor wall or avatar SVGs are out of date.');
      process.exitCode = 1;
    }
    return;
  }

  await Promise.all(avatarUpdates.map(({ targetPath, nextSvg }) => writeFile(targetPath, nextSvg, 'utf8')));
  if (updatedReadme !== currentReadme) {
    await writeFile(options.readmePath, updatedReadme, 'utf8');
  }
  console.log(`Synced contributor wall (${contributors.length} contributors, ${avatarUpdates.length} avatar SVG updates).`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  await main();
}
