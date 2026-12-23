import { describe, expect, it } from 'vitest'
import { localLessonToSummary, splitLessonSentences } from './localLessons'
import type { LocalLessonRecord } from '../storage/db'

const record: LocalLessonRecord = {
  id: -1,
  language: 'en',
  title: 'My lesson',
  body: 'Hello world. This is a test! 你好。再见。',
  createdAt: '2026-12-23T00:00:00.000Z',
  updatedAt: '2026-12-23T00:00:00.000Z',
}

describe('local lessons', () => {
  it('maps a local record to a non-course summary with its negative id', () => {
    const summary = localLessonToSummary(record)
    expect(summary.id).toBe(-1)
    expect(summary.title).toBe('My lesson')
    expect(summary.isCourse).toBe(false)
    expect(summary.audioUrl).toBeNull()
  })

  it('splits sentences offline and numbers them from zero', () => {
    const sentences = splitLessonSentences(record.body, 'en')
    expect(sentences.length).toBeGreaterThanOrEqual(4)
    expect(sentences[0].index).toBe(0)
    expect(sentences[0].text).toBe('Hello world.')
    expect(sentences[sentences.length - 1].text).toBe('再见。')
  })

  it('preserves paragraph boundaries when splitting offline', () => {
    expect(splitLessonSentences('Hello. Goodbye!\n\nNext.', 'en').map(s => s.paragraphStart))
      .toEqual([true, false, true])
  })

  it('returns nothing for blank text', () => {
    expect(splitLessonSentences('   ', 'en')).toEqual([])
  })
})
