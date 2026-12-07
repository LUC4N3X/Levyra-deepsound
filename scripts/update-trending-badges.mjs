import { readFile, writeFile } from 'node:fs/promises'
import { pathToFileURL } from 'node:url'

const sources = [
  { label: 'TRENDSHIFT · KOTLIN', file: 'docs/assets/levyra-trending-kotlin.svg', url: 'https://trendshift.io/api/badge/trendshift/repositories/204798/daily?language=Kotlin' },
  { label: 'GITHUB TRENDING', file: 'docs/assets/levyra-trending-github.svg', url: 'https://trendshift.io/api/badge/repositories/204798' }
]

export function readRank(svg) {
  const visible = svg.replace(/<!--[^]*?-->/g, ' ').replace(/<[^>]*>/g, ' ').replace(/&#(?:35|x23);/gi, '#').replace(/&nbsp;|&#160;/g, ' ')
  const ranks = new Set([...visible.matchAll(/#\s*([1-9]\d{0,2})\s+Repository\s+Of\s+The\s+Day\b/gi)].map(match => Number(match[1])))
  if (ranks.size !== 1) throw new Error('Unrecognized or ambiguous achievement rank')
  return [...ranks][0]
}

export function renderBadge(label, rank) {
  if (!sources.some(source => source.label === label) || !Number.isInteger(rank) || rank < 1 || rank > 999) throw new Error('Invalid badge data')
  return `<svg xmlns="http://www.w3.org/2000/svg" width="250" height="55" viewBox="0 0 250 55" role="img" aria-labelledby="badge-title">
  <title id="badge-title">${label}: #${rank} Repository Of The Day</title>
  <rect x="0.75" y="0.75" width="248.5" height="53.5" rx="10" fill="#ffffff" stroke="#542f91" stroke-width="1.5"/>
  <circle cx="27" cy="27.5" r="17" fill="#eee7f8" stroke="#542f91" stroke-width="1.2"/>
  <g font-family="Arial, Helvetica, sans-serif" fill="#432477">
    <text x="27" y="32.5" font-size="13.5" font-weight="700" text-anchor="middle">${rank}</text>
    <text x="53" y="19" font-size="9" font-weight="600" letter-spacing=".35">${label}</text>
    <text x="53" y="37" font-size="13" font-weight="700">#${rank} Repository Of The Day</text>
  </g>
</svg>
`
}

async function fetchRank(url) {
  const response = await fetch(url, {
    headers: { Accept: 'image/svg+xml', 'User-Agent': 'Levyra-README-Badge-Updater' },
    redirect: 'error',
    signal: AbortSignal.timeout(15000)
  })
  if (!response.ok || !response.headers.get('content-type')?.toLowerCase().includes('image/svg+xml') || !response.body) {
    throw new Error('Unexpected Trendshift response')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let size = 0
  let svg = ''
  try {
    for (;;) {
      const { done, value } = await reader.read()
      if (done) break
      size += value.byteLength
      if (size > 1024 * 1024) throw new Error('Trendshift response too large')
      svg += decoder.decode(value, { stream: true })
    }
    svg += decoder.decode()
  } finally {
    await reader.cancel()
  }
  return readRank(svg)
}

async function update() {
  for (const { label, file, url } of sources) {
    const previous = await readFile(file, 'utf8')
    try {
      const rank = Math.min(readRank(previous), await fetchRank(url))
      const next = renderBadge(label, rank)
      if (next !== previous) await writeFile(file, next, 'utf8')
    } catch (error) {
      console.warn(`${label}: keeping last verified achievement (${error.message})`)
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) await update()
