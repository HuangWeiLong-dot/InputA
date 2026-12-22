import type { LessonDetail, LessonSummary, ReaderSentence } from '../api/types'
import type { LocalLessonRecord } from '../storage/db'

/** 把本地课程记录转成列表/阅读器共用的 LessonSummary 形状。 */
export function localLessonToSummary(record: LocalLessonRecord): LessonSummary {
  return {
    id: record.id,
    libraryId: record.id,
    title: record.title,
    description: null,
    imageUrl: null,
    audioUrl: null,
    durationSec: null,
    level: null,
    newWordsCount: null,
    collectionId: null,
    collectionTitle: null,
    isCourse: false,
    lessonCount: null,
    isCompleted: false,
    isTaken: false,
  }
}

export function localLessonToDetail(record: LocalLessonRecord): LessonDetail {
  return { ...localLessonToSummary(record), text: record.body }
}

/**
 * 纯离线分句：优先用 Intl.Segmenter 的 sentence 粒度，没有时退回到标点切分。
 * 返回的 index 是列表位置（与 LingQ 路径一致）。
 */
export function splitLessonSentences(text: string, language: string): ReaderSentence[] {
  const source = text.replace(/\r\n/g, '\n').trim()
  if (!source) return []
  const pieces: string[] = []
  if (typeof Intl.Segmenter === 'function') {
    const segmenter = new Intl.Segmenter(language || undefined, { granularity: 'sentence' })
    for (const part of segmenter.segment(source)) pieces.push(part.segment)
  } else {
    pieces.push(...source.split(/(?<=[.!?。！？])\s+|\n+/))
  }
  const sentences: ReaderSentence[] = []
  for (const piece of pieces) {
    const value = piece.trim()
    if (!value) continue
    sentences.push({ index: sentences.length, text: value, paragraphStart: sentences.length === 0 })
  }
  return sentences
}
