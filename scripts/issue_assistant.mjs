import { readFile } from 'node:fs/promises';
import { pathToFileURL } from 'node:url';

export const MARKER = '<!-- levyra-issue-assistant -->';
export const LEGACY_WELCOME_MARKER = '<!-- levyra-first-issue-welcome -->';
export const FOOTER = 'Automatic reply. The maintainer will follow up.';

const GITHUB_API_HOST = 'api.github.com';
const EXCLUDED_ASSOCIATIONS = new Set(['OWNER', 'MEMBER', 'COLLABORATOR', 'MANNEQUIN']);
const TRUSTED_BOT_LOGINS = new Set(['github-actions[bot]']);
const LOGIN_PATTERN = /^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$/;

function assertAllowedUrl(rawUrl, expectedHost) {
  const parsed = new URL(rawUrl);
  if (parsed.protocol !== 'https:' || parsed.hostname !== expectedHost) {
    throw new Error(`Disallowed request URL: ${parsed.origin}`);
  }
  return parsed.toString();
}

export function shouldSkipIssue(issue, ownerLogin) {
  if (!issue || !issue.user) return 'missing issue payload';
  if (issue.pull_request) return 'item is a pull request';
  if (issue.state && issue.state !== 'open') return 'issue is not open';

  const login = String(issue.user.login ?? '').trim();
  const userType = String(issue.user.type ?? '');
  const association = String(issue.author_association ?? '');

  if (userType !== 'User' || !LOGIN_PATTERN.test(login) || login.toLowerCase().endsWith('[bot]')) {
    return 'author is a bot or invalid user';
  }
  if (login.toLowerCase() === String(ownerLogin ?? '').toLowerCase()) {
    return 'author is repository owner';
  }
  if (EXCLUDED_ASSOCIATIONS.has(association)) {
    return `author association ${association} is excluded`;
  }
  return null;
}

function isTrustedAssistantAuthor(comment) {
  const login = String(comment?.user?.login ?? '').trim().toLowerCase();
  const userType = String(comment?.user?.type ?? '');
  return userType === 'Bot' && TRUSTED_BOT_LOGINS.has(login);
}

export function hasExistingAssistantComment(comments) {
  if (!Array.isArray(comments)) return false;
  return comments.some(comment => {
    if (!isTrustedAssistantAuthor(comment)) return false;
    const body = typeof comment?.body === 'string' ? comment.body : '';
    return body.includes(MARKER) || body.includes(LEGACY_WELCOME_MARKER);
  });
}

export function buildReply() {
  return 'Thanks for taking the time to open an issue and for supporting Levyra!';
}

export function formatComment(replyText) {
  return `${MARKER}\n${replyText.trim()}\n\n${FOOTER}`;
}

async function githubRequest(path, { method = 'GET', bearer, body } = {}) {
  const url = assertAllowedUrl(`https://${GITHUB_API_HOST}${path}`, GITHUB_API_HOST);
  const headers = {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'Levyra-Issue-Assistant',
    'X-GitHub-Api-Version': '2022-11-28',
  };
  if (bearer) headers.Authorization = `Bearer ${bearer}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const response = await fetch(url, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
    signal: AbortSignal.timeout(15000),
  });
  if (!response.ok) {
    throw new Error(`GitHub API ${method} ${path} failed with ${response.status}: ${await response.text()}`);
  }
  return response.json();
}

async function listAllIssueComments(repository, issueNumber, bearer) {
  const comments = [];
  for (let page = 1; page <= 10; page += 1) {
    const batch = await githubRequest(
      `/repos/${repository}/issues/${issueNumber}/comments?per_page=100&page=${page}`,
      { bearer },
    );
    comments.push(...batch);
    if (batch.length < 100) break;
  }
  return comments;
}

async function loadTargetIssue(repository, bearer) {
  const eventName = process.env.GITHUB_EVENT_NAME || '';
  if (eventName === 'workflow_dispatch') {
    const rawNumber = String(process.env.INPUT_ISSUE_NUMBER ?? '').trim();
    if (!/^\d+$/.test(rawNumber)) {
      throw new Error('INPUT_ISSUE_NUMBER must be a positive integer for workflow_dispatch');
    }
    return githubRequest(`/repos/${repository}/issues/${rawNumber}`, { bearer });
  }

  const eventPath = process.env.GITHUB_EVENT_PATH || '';
  if (!eventPath) throw new Error('GITHUB_EVENT_PATH is required');
  const payload = JSON.parse(await readFile(eventPath, 'utf8'));
  return payload.issue;
}

export async function main() {
  const repository = process.env.GITHUB_REPOSITORY || '';
  const bearer = process.env.GITHUB_TOKEN || '';
  const dryRun = String(process.env.INPUT_DRY_RUN ?? 'false').toLowerCase() === 'true';

  if (!/^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/.test(repository)) {
    throw new Error('Invalid or missing GITHUB_REPOSITORY');
  }

  const owner = repository.split('/')[0];
  const issue = await loadTargetIssue(repository, bearer);
  const skipReason = shouldSkipIssue(issue, owner);
  if (skipReason && !dryRun) {
    console.log(`Skipping issue #${issue?.number ?? 'unknown'}: ${skipReason}.`);
    return;
  }

  const comments = await listAllIssueComments(repository, issue.number, bearer);
  if (hasExistingAssistantComment(comments) && !dryRun) {
    console.log(`Assistant comment already exists on issue #${issue.number}; skipping.`);
    return;
  }

  const commentBody = formatComment(buildReply());

  if (dryRun) {
    console.log(`Dry-run reply for issue #${issue.number}:\n${commentBody}`);
    return;
  }

  await githubRequest(`/repos/${repository}/issues/${issue.number}/comments`, {
    method: 'POST',
    bearer,
    body: { body: commentBody },
  });
  console.log(`Posted issue assistant reply on #${issue.number}.`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  await main();
}
