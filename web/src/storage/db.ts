import { offline } from '../offline'
import { openDB, type DBSchema, type IDBPDatabase } from 'idb'
import type { BookmarkRecord, LastLessonRecord, LessonDetail, LessonSummary, Meaning, WordRecord, WordStatus } from '../api/types'

interface CachedLesson extends LessonDetail {
  language: string
}

/** 持久化的词典释义。`target` 为空串时存词典；非空时按该目标语言存译文行。 */
export interface CachedMeanings {
  language: string
  term: string
  target: string
  meanings: Meaning[]
  /** 仅译文条目使用（target 非空时）；词典条目没有此字段。 */
  translation?: string | null
  updatedAt: string
}

/** 本地自定义课程。id 恒为负数，永不与 LingQ 的正整数 lesson id 冲突。 */
export interface StudyNote { note: string; context: string }
export interface LinkedWord { language:string; term:string }
export interface LocalLessonRecord {
  finished?:boolean
  audio?:Blob
  analyses?:Array<{word:string;context:string;definitionOnly:boolean;outputLanguage:string;text:string;model:string}>
  clips?:Record<string,Blob>
  words?:string[]
  id: number
  language: string
  title: string
  body: string
  createdAt: string
  updatedAt: string
}

/** 播放队列按学习语言隔离。 */
export interface PlaylistItem {
  key: string
  language: string
  lesson: LessonSummary
  addedAt: string
}

interface PlaylistQueueRecord {
  id: string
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
  notes: { key: [string,string]; value: StudyNote }
  links: { key: string; value: LinkedWord[][] }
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

const databaseName = offline ? 'inputa-guest' : 'inputa-web'

function db() {
  database ??= openDB<InputADatabase>(databaseName, 3, {
    upgrade(database, oldVersion) {
      if (oldVersion < 1) {
        if (offline) { database.createObjectStore('notes'); database.createObjectStore('links') }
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
        database.createObjectStore('importHistory', { keyPath: 'id' })
        const localLessons = database.createObjectStore('localLessons', { keyPath: 'id' })
        localLessons.createIndex('language', 'language')
        database.createObjectStore('playlist', { keyPath: 'id' })
      }
    },
  }).catch((error: unknown) => {
    // A newer schema (for example the #44 branch during local testing) already exists.
    // Open that database as-is instead of failing every read/write with VersionError.
    const name = error && typeof error === 'object' && 'name' in error
      ? (error as { name?: string }).name
      : undefined
    if (name === 'VersionError') return openDB<InputADatabase>(databaseName)
    throw error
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
 * 释义缓存：键为 `[language, term, target]`。`target == ''` 是词典释义（#50）；
 * `target` 非空时是同一条 store 里的译文条目（#51）。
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

export interface CachedTranslation {
  translation: string
  updatedAt: string
}

/** 读取某个目标语言的译文缓存；没有缓存或 target 为空时返回 null。 */
export async function getCachedTranslation(
  language: string,
  term: string,
  target: string,
): Promise<CachedTranslation | null> {
  if (!target) return null
  const record = await (await db()).get('meanings', [language, term, target])
  if (!record) return null
  const translation = record.translation
  if (typeof translation !== 'string' || !translation.trim()) return null
  return { translation, updatedAt: record.updatedAt }
}

export async function putCachedTranslation(
  language: string,
  term: string,
  target: string,
  translation: string,
) {
  if (!target || !translation.trim()) return
  const database = await db()
  await database.put('meanings', {
    language,
    term,
    target,
    meanings: [],
    translation,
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
  input: { id?: number; title: string; body: string; imported?: boolean },
): Promise<LocalLessonRecord> {
  const title = input.title.trim()
  const body = input.body.trim()
  if (!title || !body) throw new Error('Local lesson title and body are required')
  const database = await db()
  const now = new Date().toISOString()
  const tx = database.transaction(['localLessons', 'lastLesson', 'importHistory'], 'readwrite')
  const store = tx.objectStore('localLessons')
  const existing = input.id === undefined ? undefined : await store.get(input.id)
  if (input.id !== undefined && (!(input.id < 0) || existing?.language !== language)) {
    throw new Error('Invalid local lesson')
  }
  const id = input.id ?? ((await store.openKeyCursor())?.key ?? 0) - 1
  const record: LocalLessonRecord = {
    ...(existing?.body === body ? existing : {}),
    id,
    language,
    title,
    body,
    createdAt: existing?.createdAt ?? now,
    updatedAt: now,
  }
  await store.put(record)
  const history = tx.objectStore('importHistory')
  const previous = await history.get(language + ':' + id)
  if (input.imported) {
    await history.put({ id: language + ':' + id, language, lessonId: id, title, importedAt: now })
  } else if (previous) {
    await history.put({ ...previous, title })
  }
  const last = await tx.objectStore('lastLesson').get(language)
  if (last?.lesson.id === id) {
    await tx.objectStore('lastLesson').put({ ...last, lesson: { ...last.lesson, title }, sentenceIndex: 0 })
  }
  await tx.done
  return record
}

export async function deleteLocalLesson(language: string, id: number) {
  if (!(id < 0)) return
  const record = await getLocalLesson(language, id)
  if (!record) return
  const tx = (await db()).transaction(['localLessons', 'lastLesson', 'importHistory'], 'readwrite')
  await tx.objectStore('importHistory').delete(language + ':' + id)
  await tx.objectStore('localLessons').delete(id)
  const last = await tx.objectStore('lastLesson').get(language)
  if (last?.lesson.id === id) await tx.objectStore('lastLesson').delete(language)
  await tx.done
}

export async function getPlaylistItems(language: string): Promise<PlaylistItem[]> {
  return (await (await db()).get('playlist', language))?.items ?? []
}

async function editPlaylist(language: string, update: (items: PlaylistItem[]) => PlaylistItem[]) {
  const tx = (await db()).transaction('playlist', 'readwrite')
  const items = update((await tx.store.get(language))?.items ?? [])
  await tx.store.put({ id: language, items })
  await tx.done
}

export function queuePlaylistItem(language: string, lesson: LessonSummary) {
  const key = language + ':' + lesson.id
  return editPlaylist(language, items => items.some(item => item.key === key)
    ? items
    : [...items, { key, language, lesson, addedAt: new Date().toISOString() }])
}

export function removePlaylistItem(language: string, key: string) {
  return editPlaylist(language, items => items.filter(item => item.key !== key))
}

export function movePlaylistItem(language: string, key: string, offset: -1 | 1) {
  return editPlaylist(language, items => {
    const index = items.findIndex(item => item.key === key)
    const target = index + offset
    if (index >= 0 && target >= 0 && target < items.length) {
      const [item] = items.splice(index, 1)
      items.splice(target, 0, item)
    }
    return items
  })
}

export async function listImportHistory(language: string): Promise<ImportHistoryRecord[]> {
  const records = await (await db()).getAll('importHistory')
  return records.filter(record => record.language === language).sort((a, b) => b.importedAt.localeCompare(a.importedAt))
}

export async function removeImportHistory(id: string) {
  await (await db()).delete('importHistory', id)
}

export async function guestDB(){
  if(!offline)throw new Error('Open the offline library first.')
  return db()
}

export async function studyNote(language:string,term:string,context?:string) {
  const tx=(await guestDB()).transaction('notes','readwrite')
  const key:[string,string]=[language,term.trim().toLowerCase()]
  const entry=await tx.store.get(key)??{note:'',context:''}
  if(context && context!==entry.context){
    entry.context=context
    await tx.store.put(entry,key)
  }
  await tx.done
  return entry
}

export async function localMeanings(language:string,term:string) {
  const {note,context}=await studyNote(language,term)
  return [note,context].filter(Boolean).map(text=>({text,locale:null}))
}

export async function changeLocalLesson(language:string,id:number,change:Partial<Pick<LocalLessonRecord,'audio'|'finished'>>) {
 const tx=(await guestDB()).transaction('localLessons','readwrite')
 const lesson=await tx.store.get(id)
 if(!lesson||lesson.language!==language)throw new Error('Lesson not found.')
 await tx.store.put({...lesson,...change})
 await tx.done
}
