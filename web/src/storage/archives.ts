import { Unzip, UnzipInflate, zipSync, strToU8 } from 'fflate'
import { z } from 'zod'
import { guestDB, listLocalLessons, listWords, type LocalLessonRecord } from './db'

const MiB = 1024 * 1024
const text = z.string().refine((s) => s.trim().length > 0)
const term = text.refine((s) => s === s.trim().toLowerCase())
const lang = z.string().regex(/^[a-z]{2,3}$/)
const records = z.object({
  version: z.literal(1),
  language: lang,
  levels: z.record(term, z.number().int().min(-1).max(4)),
  notes: z.record(term, text),
  groups: z.array(z.array(z.object({ language: lang, term: text })).min(2)),
})
const lesson = z.object({
  version: z.number(),
  title: text,
  language: lang,
  text,
  words: z.array(z.string()),
  analyses: z.array(
    z.object({
      word: text,
      context: z.string(),
      text,
      outputLanguage: z.string(),
      model: z.string(),
      definitionOnly: z.boolean(),
    }),
  ),
  hasAudio: z.boolean(),
  clips: z.array(z.string().regex(/^[a-f0-9]{64}$/)).default([]),
})
const library = z.object({ version: z.literal(2), lessons: z.array(lesson).min(1).max(1000) })
function check(ok: unknown): asserts ok {
  if (!ok) throw new Error('Invalid or oversized archive')
}
const decode = (bytes: Uint8Array) => JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(bytes))
const key = (w: { language: string; term: string }) => w.language + ':' + w.term.trim().toLowerCase()

// 限制实际解压后的字节数，不使用外部路径或清单中的 ID。
function unpack(bytes: Uint8Array) {
  const files = new Map<string, Blob>()
  let total = 0,
    count = 0
  const reader = new Unzip((entry) => {
    const name = entry.name
    check(++count <= 6001 && !files.has(name))
    const manifest = /^(library|lesson)\.json$/.test(name)
    check(manifest || /^(?:\d+\/)?(?:audio|[a-f0-9]{64})\.wav$/.test(name))
    const chunks: Uint8Array<ArrayBuffer>[] = []
    let size = 0
    entry.ondata = (err, chunk, final) => {
      if (err) throw err
      total += chunk.length
      size += chunk.length
      check(total <= 128 * MiB && size <= (manifest ? 16 : 64) * MiB)
      chunks.push(new Uint8Array(chunk))
      if (final) files.set(name, new Blob(chunks, { type: manifest ? 'application/json' : 'audio/wav' }))
    }
    entry.start()
  })
  reader.register(UnzipInflate)
  for (let i = 0; i < bytes.length; i += 4096)
    reader.push(bytes.subarray(i, i + 4096), i + 4096 >= bytes.length)
  check(count === files.size)
  return files
}

export async function preview(file: File, language: string) {
  check(file.size <= 128 * MiB)
  const bytes = new Uint8Array(await file.arrayBuffer())
  if (bytes[0] !== 80) {
    check(bytes.length <= 16 * MiB)
    const data = records.parse(decode(bytes))
    check(data.language === language)
    const seen = new Set<string>()
    for (const group of data.groups) {
      check(group.some((w) => w.language === language) && group.some((w) => w.language !== language))
      for (const w of group) {
        check(!seen.has(key(w)))
        seen.add(key(w))
      }
    }
    return {
      summary:
        Object.keys(data.levels).length +
        ' word levels, ' +
        Object.keys(data.notes).length +
        ' notes and ' +
        data.groups.length +
        ' linked groups',
      apply: async () => {
        const tx = (await guestDB()).transaction(['words', 'notes', 'links'], 'readwrite')
        const words = tx.objectStore('words'),
          notes = tx.objectStore('notes'),
          links = tx.objectStore('links')
        for (const [word, status] of Object.entries(data.levels)) {
          if (!(await words.get([language, word])))
            await words.add({
              language,
              term: word,
              status: status as -1 | 0 | 1 | 2 | 3 | 4,
              updatedAt: new Date().toISOString(),
            })
        }
        for (const [word, note] of Object.entries(data.notes)) {
          const old = await notes.get([language, word])
          if (!old?.note) await notes.put({ note, context: old?.context ?? '' }, [language, word])
        }
        const groups = (await links.get('all')) ?? []
        const used = new Set(groups.flat().map(key))
        await links.put(
          [...groups, ...data.groups.filter((group) => group.every((w) => !used.has(key(w))))],
          'all',
        )
        await tx.done
      },
    }
  }
  const files = unpack(bytes)
  const legacy = files.has('lesson.json')
  const name = legacy ? 'lesson.json' : 'library.json'
  const json = files.get(name)
  check(json)
  files.delete(name)
  const value = decode(new Uint8Array(await json.arrayBuffer()))
  const lessons = legacy ? [lesson.parse(value)] : library.parse(value).lessons
  const wave = async (name: string) => {
    const blob = files.get(name)
    check(blob && blob.size > 44)
    const header = await blob.slice(0, 12).arrayBuffer()
    const ascii = new TextDecoder('latin1').decode(header)
    check(ascii.startsWith('RIFF') && ascii.endsWith('WAVE'))
    files.delete(name)
    return blob
  }
  const pending: Omit<LocalLessonRecord, 'id'>[] = []
  for (const [i, item] of lessons.entries()) {
    check(
      item.version === (legacy ? 1 : 2) && item.language === language && (!legacy || !item.clips.length),
    )
    const clips: Record<string, Blob> = {}
    for (const clip of item.clips) clips[clip] = await wave(i + '/' + clip + '.wav')
    const now = new Date().toISOString()
    pending.push({
      language,
      title: item.title,
      body: item.text,
      analyses: item.analyses,
      words: item.words,
      clips,
      createdAt: now,
      updatedAt: now,
      audio: item.hasAudio ? await wave(legacy ? 'audio.wav' : i + '/audio.wav') : undefined,
    })
  }
  check(!files.size)
  return {
    summary:
      pending.length +
      ' lessons · ' +
      pending
        .slice(0, 3)
        .map((r) => r.title.slice(0, 60))
        .join(', '),
    apply: async () => {
      const tx = (await guestDB()).transaction('localLessons', 'readwrite')
      const existing = await tx.store.index('language').getAll(language)
      const identity = (item: { title: string; body: string }) => JSON.stringify([item.title, item.body])
      const seen = new Set(existing.map(identity))
      let id = (await tx.store.openKeyCursor())?.key ?? 0
      for (const item of pending) {
        if (seen.has(identity(item))) continue
        seen.add(identity(item))
        await tx.store.add({ ...item, id: --id })
      }
      await tx.done
    },
  }
}

export async function exportRecords(language: string) {
  const words = await listWords(language)
  const tx = (await guestDB()).transaction(['notes', 'links'])
  const notes = tx.objectStore('notes')
  const range = IDBKeyRange.bound([language], [language, []])
  const [keys, entries, groups] = await Promise.all([
    notes.getAllKeys(range),
    notes.getAll(range),
    tx.objectStore('links').get('all'),
  ])
  const data = {
    version: 1,
    language,
    levels: Object.fromEntries(words.map((w) => [w.term, w.status])),
    notes: Object.fromEntries(keys.map((k, i) => [k[1], entries[i].note]).filter((row) => row[1])),
    groups: groups?.filter((g) => g.some((w) => w.language === language)) ?? [],
  }
  const blob = new Blob([JSON.stringify(records.parse(data))], { type: 'application/json' })
  check(blob.size <= 16 * MiB)
  return blob
}

export async function exportLibrary(language: string) {
  const all = await listLocalLessons(language)
  const lessons = all.map((r) => ({
    version: 2,
    title: r.title,
    text: r.body,
    language,
    words: r.words ?? [],
    analyses: r.analyses ?? [],
    hasAudio: !!r.audio,
    clips: Object.keys(r.clips ?? {}),
  }))
  const json = strToU8(JSON.stringify(library.parse({ version: 2, lessons })))
  check(json.length <= 16 * MiB)
  const files: Record<string, Uint8Array> = { 'library.json': json }
  let size = json.length
  for (const [i, item] of all.entries()) {
    const assets = { ...item.clips, ...(item.audio ? { audio: item.audio } : {}) }
    for (const [key, wav] of Object.entries(assets)) {
      size += wav.size
      check(size < 127 * MiB)
      files[i + '/' + key + '.wav'] = new Uint8Array(await wav.arrayBuffer())
    }
  }
  return new Blob([new Uint8Array(zipSync(files, { level: 0 }))], { type: 'application/zip' })
}
