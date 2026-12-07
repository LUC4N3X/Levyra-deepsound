import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { readRank, renderBadge } from './update-trending-badges.mjs'

test('reads an explicit rank from SVG text', () => {
  assert.equal(readRank('<svg><text>#6 Repository Of The Day</text></svg>'), 6)
  assert.equal(readRank('<svg><text>#2</text><text>Repository Of The Day</text></svg>'), 2)
  assert.throws(() => readRank('<svg><path d="M 2 6"/></svg>'))
  assert.throws(() => readRank('<svg><text>#2 Repository Of The Day</text><text>#6 Repository Of The Day</text></svg>'))
})

test('both committed badges use exactly the same geometry and typography', async () => {
  const kotlin = await readFile('docs/assets/levyra-trending-kotlin.svg', 'utf8')
  const github = await readFile('docs/assets/levyra-trending-github.svg', 'utf8')
  const a = readRank(kotlin)
  const b = readRank(github)
  assert.equal(kotlin, renderBadge('TRENDSHIFT · KOTLIN', a))
  assert.equal(github, renderBadge('GITHUB TRENDING', b))
  const normalize = (svg, label, rank) => svg.replaceAll(label, 'LABEL').replaceAll('#' + rank + ' Repository', '#RANK Repository').replace('>' + rank + '</text>', '>RANK</text>')
  assert.equal(normalize(kotlin, 'TRENDSHIFT · KOTLIN', a), normalize(github, 'GITHUB TRENDING', b))
  assert.throws(() => renderBadge('GITHUB TRENDING', 0))
})
