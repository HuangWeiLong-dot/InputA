import { openDB, type DBSchema, type IDBPDatabase } from 'idb'
import type { BookmarkRecord, LastLessonRecord, LessonDetail, Meaning, WordRecord, WordStatus } from '../api/types'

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

export interface ImportHistoryRecord {
  id: string
  language: string
  lessonId: number
  title: string
  importedAt: string
}

interface InputADatabase extends DBSchema {
  importHistory: {
    key: string
    value: ImportHistoryRecord
  }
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
      if (oldVersion < 3) database.createObjectStore('importHistory', { keyPath: 'id' })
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
