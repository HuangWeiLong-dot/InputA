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
  const segmenter = typeof Intl.Segmenter === 'function'
    ? new Intl.Segmenter(language || undefined, { granularity: 'sentence' })
    : null
  const sentences: ReaderSentence[] = []
  for (const paragraph of source.split(/\n\s*\n/)) {
    const pieces = segmenter
      ? Array.from(segmenter.segment(paragraph), part => part.segment)
      : paragraph.split(/(?<=[.!?。！？…])\s*|\n+/)
    let paragraphStart = true
    for (const piece of pieces) {
      const value = piece.trim()
      if (!value) continue
      sentences.push({ index: sentences.length, text: value, paragraphStart })
      paragraphStart = false
    }
  }
  return sentences
}
