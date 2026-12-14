import { describe, expect, it } from 'vitest'
import { goalProgress, wordActivity } from './stats'
import type { WordRecord } from '../api/types'

function word(term: string, updatedAt: string): WordRecord {
  return { language: 'en', term, status: 1, updatedAt }
}

const NOW = new Date('2026-12-13T12:00:00')

describe('wordActivity', () => {
  it('counts today and consecutive days ending today', () => {
    const activity = wordActivity([
      word('a', new Date('2026-12-13T09:00:00').toISOString()),
      word('b', new Date('2026-12-12T09:00:00').toISOString()),
      word('c', new Date('2026-12-11T09:00:00').toISOString()),
      word('d', new Date('2026-12-09T09:00:00').toISOString()),
    ], NOW)
    expect(activity.today).toBe(1)
    expect(activity.streak).toBe(3)
    expect(activity.lastActive).toBe('2026-12-13')
  })

  it('keeps the streak alive when today has no activity yet', () => {
    const activity = wordActivity([
      word('a', new Date('2026-12-12T09:00:00').toISOString()),
      word('b', new Date('2026-12-11T09:00:00').toISOString()),
    ], NOW)
    expect(activity.today).toBe(0)
    expect(activity.streak).toBe(2)
  })

  it('ignores invalid timestamps and empty lists', () => {
    const activity = wordActivity([word('a', 'not-a-date')], NOW)
    expect(activity).toEqual({ today: 0, streak: 0, lastActive: null })
  })
})

describe('goalProgress', () => {
  it('clamps to 0..1 and tolerates a zero goal', () => {
    expect(goalProgress(10, 20)).toBe(0.5)
    expect(goalProgress(30, 20)).toBe(1)
    expect(goalProgress(5, 0)).toBe(0)
  })
})
