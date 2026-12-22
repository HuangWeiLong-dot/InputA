import { openDB, type DBSchema, type IDBPDatabase } from 'idb'
import type { BookmarkRecord, LastLessonRecord, LessonDetail, LessonSummary, Meaning, WordRecord, WordStatus } from '../api/types'

interface CachedLesson extends LessonDetail {
  language: string
}

/** 持久化的词典释义。`target` 现在恒为空串，留给 #51 的译文行扩展，届时无需迁移数据。 */
export interface CachedMeanings {
  language: string
  term: string
  target: string
  meanings: Meaning[]
  updatedAt: string
}

/** 本地自定义课程。id 恒为负数，永不与 LingQ 的正整数 lesson id 冲突。 */
export interface LocalLessonRecord {
  id: number
  language: string
  title: string
  body: string
  createdAt: string
  updatedAt: string
}

/** 播放队列里的一项；队列全局共享，语言只用于在打开阅读器时恢复上下文。 */
export interface PlaylistItem {
  key: string
  language: string
  lesson: LessonSummary
  addedAt: string
}

interface PlaylistQueueRecord {
  id: 'queue'
  items: PlaylistItem[]
}

export interface ImportHistoryRecord {
  id: string
  language: string
  lessonId: number
  title: string
  importedAt: string
}

interface InputADatabase extends DBSchema {
  words: {
    key: [string, string]
    value: WordRecord
    indexes: { language: string }
  }
  bookmarks: {
    key: [string, number]
    value: BookmarkRecord
    indexes: { language: string }
  }
  lessons: {
    key: [string, number]
    value: CachedLesson
    indexes: { language: string }
  }
  lastLesson: {
    key: string
    value: LastLessonRecord
  }
  meanings: {
    key: [string, string, string]
    value: CachedMeanings
    indexes: { language: string }
  }
  localLessons: {
    key: number
    value: LocalLessonRecord
    indexes: { language: string }
  }
  playlist: {
    key: string
    value: PlaylistQueueRecord
  }
  importHistory: {
    key: string
    value: ImportHistoryRecord
  }
}

/** 命中缓存后超过这个时长就在后台重新校验（stale-while-revalidate）。 */
export const MEANINGS_TTL_MS = 7 * 24 * 60 * 60 * 1000

/** 每种学习语言保留的释义条数上限，超出时按 updatedAt 从旧到新淘汰。 */
export const MAX_MEANINGS_PER_LANGUAGE = 400

let database: Promise<IDBPDatabase<InputADatabase>> | null = null

function db() {
  database ??= openDB<InputADatabase>('inputa-web', 3, {
    upgrade(database, oldVersion) {
      if (oldVersion < 1) {
        const words = database.createObjectStore('words', { keyPath: ['language', 'term'] })
        words.createIndex('language', 'language')
        const bookmarks = database.createObjectStore('bookmarks', { keyPath: ['language', 'lessonId'] })
        bookmarks.createIndex('language', 'language')
        const lessons = database.createObjectStore('lessons', { keyPath: ['language', 'id'] })
        lessons.createIndex('language', 'language')
        database.createObjectStore('lastLesson', { keyPath: 'language' })
      }
      if (oldVersion < 2) {
        const meanings = database.createObjectStore('meanings', {
          keyPath: ['language', 'term', 'target'],
        })
        meanings.createIndex('language', 'language')
      }
      if (oldVersion < 3) {
        const localLessons = database.createObjectStore('localLessons', { keyPath: 'id' })
        localLessons.createIndex('language', 'language')
        database.createObjectStore('playlist', { keyPath: 'id' })
        database.createObjectStore('importHistory', { keyPath: 'id' })
      }
    },
  })
  return database
}

function isStatus(value: number): value is WordStatus {
  return Number.isInteger(value) && value >= -1 && value <= 4
}

export async function listWords(language: string): Promise<WordRecord[]> {
  const records = await (await db()).getAllFromIndex('words', 'language', language)
  return records.filter((record) => isStatus(record.status))
}

export async function getWord(language: string, term: string): Promise<WordRecord | null> {
  const record = await (await db()).get('words', [language, term]) ?? null
  return record && isStatus(record.status) ? record : null
}

export async function putWord(language: string, term: string, status: WordStatus) {
  const normalized = term.trim().toLowerCase()
  if (!normalized || !isStatus(status)) return
  await (await db()).put('words', {
    language,
    term: normalized,
    status,
    updatedAt: new Date().toISOString(),
  })
}

export async function deleteWord(language: string, term: string) {
  await (await db()).delete('words', [language, term])
}

export async function listBookmarks(language: string): Promise<BookmarkRecord[]> {
  const records = await (await db()).getAllFromIndex('bookmarks', 'language', language)
  return records.sort((a, b) => b.savedAt.localeCompare(a.savedAt))
}

export async function putBookmark(record: BookmarkRecord) {
  await (await db()).put('bookmarks', record)
}

export async function deleteBookmark(language: string, lessonId: number) {
  await (await db()).delete('bookmarks', [language, lessonId])
}

export async function cacheLesson(language: string, lesson: LessonDetail) {
  await (await db()).put('lessons', { ...lesson, language })
}

export async function getCachedLesson(language: string, id: number): Promise<LessonDetail | null> {
  return await (await db()).get('lessons', [language, id]) ?? null
}

export async function getLastLesson(language: string): Promise<LastLessonRecord | null> {
  return await (await db()).get('lastLesson', language) ?? null
}

export async function putLastLesson(language: string, lesson: BookmarkRecord['lesson'], sentenceIndex: number) {
  await (await db()).put('lastLesson', {
    language,
    lesson,
    sentenceIndex,
    updatedAt: new Date().toISOString(),
  })
}

/**
 * 释义缓存：键为 `[language, term, target]`。`target` 现在恒为 `''`，等 #51
 * 加入译文行后填目标语言，键结构不用迁移。
 */
export async function getCachedMeanings(
  language: string,
  term: string,
  target = '',
): Promise<CachedMeanings | null> {
  return await (await db()).get('meanings', [language, term, target]) ?? null
}

export async function putCachedMeanings(
  language: string,
  term: string,
  meanings: Meaning[],
  target = '',
) {
  if (meanings.length === 0) return
  const database = await db()
  await database.put('meanings', {
    language,
    term,
    target,
    meanings,
    updatedAt: new Date().toISOString(),
  })
  await evictMeanings(language)
}

/**
 * 淘汰规则：每种学习语言最多保留 {@link MAX_MEANINGS_PER_LANGUAGE} 条，
 * 超出部分按 `updatedAt` 从旧到新删除。跨语言互不影响。
 */
async function evictMeanings(language: string) {
  const database = await db()
  const count = await database.countFromIndex('meanings', 'language', language)
  if (count <= MAX_MEANINGS_PER_LANGUAGE) return
  const records = await database.getAllFromIndex('meanings', 'language', language)
  const excess = records
    .sort((a, b) => a.updatedAt.localeCompare(b.updatedAt))
    .slice(0, count - MAX_MEANINGS_PER_LANGUAGE)
  const transaction = database.transaction('meanings', 'readwrite')
  await Promise.all(
    excess.map((record) => transaction.store.delete([record.language, record.term, record.target])),
  )
  await transaction.done
}

// ---------------------------------------------------------------------------
// #44: local lessons, global playlist queue and import history
// ---------------------------------------------------------------------------

const PLAYLIST_ID = 'queue'

export async function listLocalLessons(language: string): Promise<LocalLessonRecord[]> {
  const records = await (await db()).getAllFromIndex('localLessons', 'language', language)
  return records.sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
}

/** 只读取属于当前学习语言的本地课程；负 id 之外一律返回 null。 */
export async function getLocalLesson(language: string, id: number): Promise<LocalLessonRecord | null> {
  if (!(id < 0)) return null
  const record = await (await db()).get('localLessons', id) ?? null
  return record && record.language === language ? record : null
}

/** 新建时传入 id 为空，自动取现有最小负 id - 1；不允许正数 id。 */
export async function saveLocalLesson(
  language: string,
  input: { id?: number; title: string; body: string },
): Promise<LocalLessonRecord> {
  const title = input.title.trim()
  const body = input.body.trim()
  if (!title || !body) throw new Error('Local lesson title and body are required')
  const database = await db()
  const now = new Date().toISOString()
  let id = input.id
  if (id === undefined) {
    const keys = (await database.getAllKeys('localLessons')) as number[]
    const min = keys.length > 0 ? Math.min(...keys) : 0
    id = min - 1
  } else if (!(id < 0)) {
    throw new Error('Local lesson ids must be negative')
  }
  const existing = input.id !== undefined ? await database.get('localLessons', id) : undefined
  const record: LocalLessonRecord = {
    id,
    language,
    title,
    body,
    createdAt: existing?.createdAt ?? now,
    updatedAt: now,
  }
  await database.put('localLessons', record)
  return record
}

export async function deleteLocalLesson(language: string, id: number) {
  if (!(id < 0)) return
  const record = await getLocalLesson(language, id)
  if (record) await (await db()).delete('localLessons', id)
}

/** 全局播放队列（与 Android 的 PlaylistStore 一样不分学习语言）。 */
export async function getPlaylistItems(): Promise<PlaylistItem[]> {
  const record = await (await db()).get('playlist', PLAYLIST_ID)
  return record?.items ?? []
}

export async function savePlaylistItems(items: PlaylistItem[]) {
  await (await db()).put('playlist', { id: 'queue', items })
}

/** 已在队列中的同一语言、同一课程不会重复加入。 */
export async function queuePlaylistItem(language: string, lesson: LessonSummary): Promise<PlaylistItem[]> {
  const items = await getPlaylistItems()
  const key = `${language}:${lesson.id}`
  if (items.some((item) => item.key === key)) return items
  const next = [...items, { key, language, lesson, addedAt: new Date().toISOString() }]
  await savePlaylistItems(next)
  return next
}

export async function removePlaylistItem(key: string): Promise<PlaylistItem[]> {
  const items = await getPlaylistItems()
  const next = items.filter((item) => item.key !== key)
  await savePlaylistItems(next)
  return next
}

/** 在队列里上移/下移一项；越界时原样返回。 */
export async function movePlaylistItem(key: string, offset: -1 | 1): Promise<PlaylistItem[]> {
  const items = await getPlaylistItems()
  const index = items.findIndex((item) => item.key === key)
  const target = index + offset
  if (index < 0 || target < 0 || target >= items.length) return items
  const next = [...items]
  ;[next[index], next[target]] = [next[target], next[index]]
  await savePlaylistItems(next)
  return next
}

export async function listImportHistory(): Promise<ImportHistoryRecord[]> {
  const records = await (await db()).getAll('importHistory')
  return records.sort((a, b) => b.importedAt.localeCompare(a.importedAt))
}

/** 供 #43 的导入成功后调用；同一课程再次导入会覆盖原来的本地记录。 */
export async function recordImportHistory(
  language: string,
  lesson: { id: number; title: string },
): Promise<ImportHistoryRecord> {
  const record: ImportHistoryRecord = {
    id: `${language}:${lesson.id}`,
    language,
    lessonId: lesson.id,
    title: lesson.title,
    importedAt: new Date().toISOString(),
  }
  await (await db()).put('importHistory', record)
  return record
}

export async function removeImportHistory(id: string) {
  await (await db()).delete('importHistory', id)
}
