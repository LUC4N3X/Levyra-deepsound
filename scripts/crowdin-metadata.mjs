import { readFile } from 'node:fs/promises'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const DATA = join(dirname(fileURLToPath(import.meta.url)), 'crowdin')
const API = 'https://api.crowdin.com/api/v2'
const CONTEXT_BLOCK = /^([\s\S]*?)\n\n✨ AI Context\n([\s\S]*)\n✨ 🔚\s*$/
const COMMANDS = ['report', 'limits', 'context', 'glossary', 'sync']

const [command = 'report', ...flags] = process.argv.slice(2)
const apply = flags.includes('--apply')
const check = flags.includes('--check')
const projectId = process.env.CROWDIN_PROJECT_ID
const bearer = process.env.CROWDIN_PERSONAL_TOKEN

if (!COMMANDS.includes(command)) {
  console.error(`Usage: node scripts/crowdin-metadata.mjs <${COMMANDS.join('|')}> [--apply] [--check]`)
  process.exit(2)
}
if (!projectId || !bearer) {
  console.error('BLOCKED: set CROWDIN_PROJECT_ID and CROWDIN_PERSONAL_TOKEN in the environment.')
  process.exit(2)
}

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

const api = async (method, path, body) => {
  for (let attempt = 0; attempt < 6; attempt++) {
    const response = await fetch(`${API}${path}`, {
      method,
      headers: { Authorization: `Bearer ${bearer}`, 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
    if (response.status === 429 || response.status >= 500) {
      await sleep(1500 * (attempt + 1))
      continue
    }
    if (!response.ok) throw new Error(`${method} ${path} -> HTTP ${response.status}`)
    const text = await response.text()
    return text ? JSON.parse(text) : {}
  }
  throw new Error(`${method} ${path} -> retries exhausted`)
}

const listAll = async path => {
  const items = []
  for (let offset = 0; ; offset += 500) {
    const separator = path.includes('?') ? '&' : '?'
    const page = (await api('GET', `${path}${separator}limit=500&offset=${offset}`)).data ?? []
    items.push(...page.map(entry => entry.data))
    if (page.length < 500) return items
  }
}

const readJson = async name => JSON.parse(await readFile(join(DATA, name), 'utf8'))

const parseCsv = text => {
  const rows = []
  let row = []
  let cell = ''
  let quoted = false
  for (let i = 0; i < text.length; i++) {
    const char = text[i]
    if (quoted) {
      if (char === '"' && text[i + 1] === '"') {
        cell += '"'
        i++
      } else if (char === '"') quoted = false
      else cell += char
    } else if (char === '"') quoted = true
    else if (char === ',') {
      row.push(cell)
      cell = ''
    } else if (char === '\n' || char === '\r') {
      if (char === '\r' && text[i + 1] === '\n') i++
      row.push(cell)
      rows.push(row)
      row = []
      cell = ''
    } else cell += char
  }
  if (cell || row.length) {
    row.push(cell)
    rows.push(row)
  }
  return rows.filter(entry => entry.some(value => value !== ''))
}

const loadStrings = () => listAll(`/projects/${projectId}/strings`)

const patchString = (id, path, value) =>
  api('PATCH', `/projects/${projectId}/strings/${id}`, [{ op: 'replace', path, value }])

const finish = (label, planned, done) => {
  console.log(`${label}: ${planned} change(s) ${apply ? `applied (${done})` : 'planned'}`)
}

const syncLimits = async strings => {
  const { rules } = await readJson('limits.json')
  const byKey = new Map(strings.map(entry => [entry.identifier, entry]))
  const managed = new Set()
  const plan = []
  for (const rule of rules) {
    for (const key of rule.keys) {
      managed.add(key)
      const entry = byKey.get(key)
      if (!entry) {
        console.log(`MISSING limit target ${key}`)
        continue
      }
      if (entry.maxLength !== rule.maxLength) plan.push({ entry, maxLength: rule.maxLength, rule: rule.id })
    }
  }
  for (const entry of strings) {
    if (entry.maxLength > 0 && !managed.has(entry.identifier)) {
      console.log(`UNMANAGED limit ${entry.identifier}=${entry.maxLength}`)
    }
  }
  let done = 0
  for (const item of plan) {
    console.log(`  ${item.entry.identifier}: ${item.entry.maxLength} -> ${item.maxLength} (${item.rule})`)
    if (apply) {
      await patchString(item.entry.id, '/maxLength', item.maxLength)
      done++
    }
  }
  finish('limits', plan.length, done)
  return plan.length
}

const hintsFor = (entry, hints) => {
  const found = []
  for (const group of hints.keys) if (group.keys.includes(entry.identifier)) found.push(group.text)
  for (const group of hints.prefixes) if (entry.identifier.startsWith(group.prefix)) found.push(group.text)
  if (typeof entry.text === 'string' && hints.exactText[entry.text]) found.push(hints.exactText[entry.text])
  return found
}

const syncContext = async strings => {
  const hints = await readJson('context-hints.json')
  const plan = []
  let withoutBlock = 0
  const retired = hints.retired ?? []
  for (const entry of strings) {
    const wanted = hintsFor(entry, hints)
    const parsed = CONTEXT_BLOCK.exec(entry.context ?? '')
    if (!parsed) {
      if (wanted.length) withoutBlock++
      continue
    }
    let body = parsed[2]
    const stale = retired.filter(text => body.includes(text) && !wanted.includes(text))
    for (const text of stale) body = body.replace(text, '')
    if (stale.length) body = body.replace(/ {2,}/g, ' ').trim()
    const missing = wanted.filter(text => !body.includes(text))
    if (missing.length || stale.length) {
      plan.push({
        entry,
        context: `${parsed[1]}\n\n✨ AI Context\n${[body, ...missing].filter(Boolean).join(' ')}\n✨ 🔚`,
      })
    }
  }
  if (withoutBlock) console.log(`NOTE ${withoutBlock} hinted string(s) have no AI context block yet`)
  let done = 0
  for (const item of plan) {
    console.log(`  ${item.entry.identifier}`)
    if (apply) {
      await patchString(item.entry.id, '/context', item.context)
      done++
    }
  }
  finish('context', plan.length, done)
  return plan.length
}

const findGlossary = async () => {
  const glossaries = await listAll('/glossaries')
  const assigned = glossaries.filter(entry => (entry.projectIds ?? []).includes(Number(projectId)))
  return assigned.find(entry => entry.languageId === 'en') ?? assigned[0]
}

const syncGlossary = async () => {
  const glossary = await findGlossary()
  if (!glossary) throw new Error('No glossary is assigned to the project')
  const [header, ...rows] = parseCsv(await readFile(join(DATA, 'glossary.csv'), 'utf8'))
  const column = name => header.indexOf(name)
  const existing = new Map(
    (await listAll(`/glossaries/${glossary.id}/terms?languageId=en`)).map(term => [term.text.toLowerCase(), term]),
  )
  const plan = []
  const updates = []
  for (const row of rows) {
    const text = row[column('term')]
    const term = existing.get(text.toLowerCase())
    const description = row[column('description')]
    if (!term) plan.push({ text, description, partOfSpeech: row[column('part_of_speech')] })
    else if ((term.description ?? '') !== description) updates.push({ term, text, description })
  }
  const known = new Set(rows.map(row => row[column('term')].toLowerCase()))
  for (const text of existing.keys()) if (!known.has(text)) console.log(`UNTRACKED glossary term ${text}`)
  let done = 0
  for (const item of plan) {
    console.log(`  ${item.text}`)
    if (apply) {
      const body = { languageId: 'en', text: item.text, description: item.description, status: 'preferred' }
      if (item.partOfSpeech) body.partOfSpeech = item.partOfSpeech
      await api('POST', `/glossaries/${glossary.id}/terms`, body)
      done++
    }
  }
  for (const item of updates) {
    console.log(`  ${item.text}: description differs from glossary.csv`)
    if (apply) {
      await api('PATCH', `/glossaries/${glossary.id}/terms/${item.term.id}`, [
        { op: 'replace', path: '/description', value: item.description },
      ])
      done++
    }
  }
  finish('glossary', plan.length + updates.length, done)
  return plan.length + updates.length
}

const report = async strings => {
  const plain = strings.filter(entry => typeof entry.text === 'string')
  const withContext = strings.filter(entry => CONTEXT_BLOCK.test(entry.context ?? '')).length
  const limited = strings.filter(entry => entry.maxLength > 0).length
  const glossary = await findGlossary()
  const screenshots = await listAll(`/projects/${projectId}/screenshots`)
  const tagged = new Set()
  for (const shot of screenshots) {
    for (const tag of await listAll(`/projects/${projectId}/screenshots/${shot.id}/tags`)) tagged.add(tag.stringId)
  }
  const percent = (part, whole) => `${((100 * part) / whole).toFixed(1)}%`
  console.log(`strings: ${strings.length} (${plain.length} plain)`)
  console.log(`AI context: ${withContext}/${strings.length} (${percent(withContext, strings.length)})`)
  console.log(`character limits: ${limited}`)
  console.log(`glossary terms: ${glossary ? glossary.terms : 0}`)
  console.log(`screenshots: ${screenshots.length}, strings tagged: ${tagged.size} (${percent(tagged.size, strings.length)})`)
}

const main = async () => {
  if (command === 'glossary') return syncGlossary()
  const strings = await loadStrings()
  if (command === 'report') return report(strings)
  let planned = 0
  if (command === 'limits' || command === 'sync') planned += await syncLimits(strings)
  if (command === 'context' || command === 'sync') planned += await syncContext(strings)
  if (command === 'sync') planned += await syncGlossary()
  return planned
}

main()
  .then(planned => {
    if (check && !apply && planned) {
      console.error('FAIL: Crowdin metadata differs from scripts/crowdin. Run with --apply.')
      process.exit(1)
    }
  })
  .catch(error => {
    console.error(`FAIL: ${error.message}`)
    process.exit(1)
  })
