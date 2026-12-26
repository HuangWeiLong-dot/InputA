import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const state = vi.hoisted(() => ({
  useWords: vi.fn(),
}))

vi.mock('../../app/useWords', () => ({ useWords: state.useWords }))
vi.mock('../../app/PreferencesContext', () => ({
  usePreferences: () => ({ preferences: { dailyGoal: 20 } }),
}))
vi.mock('../../i18n/useI18n', () => ({
  useI18n: () => ({ t: (key: string) => key }),
}))

import { StatsPage } from './StatsPage'

function renderStats() {
  return renderToStaticMarkup(<MemoryRouter><StatsPage /></MemoryRouter>)
}

const base = { words: [], loading: false, error: null, refetch: vi.fn() }

describe('StatsPage states', () => {
  beforeEach(() => {
    state.useWords.mockReset()
  })

  it('renders dashboard-shaped loading placeholders', () => {
    state.useWords.mockReturnValue({ ...base, loading: true })
    const html = renderStats()
    expect(html).toContain('stats-skeleton')
    expect(html).toContain('skeleton-number')
    expect(html).toContain('role="status"')
    expect(html).not.toContain('No progress')
  })

  it('shows the zero-word empty state with an Explore link', () => {
    state.useWords.mockReturnValue({ ...base })
    const html = renderStats()
    expect(html).toContain('statsEmptyTitle')
    expect(html).toContain('href="/explore"')
    expect(html).not.toContain('goal-track')
  })

  it('shows a retryable error state', () => {
    state.useWords.mockReturnValue({ ...base, error: new Error('blocked') })
    const html = renderStats()
    expect(html).toContain('role="alert"')
    expect(html).toContain('statsLoadError')
    expect(html).toContain('retry')
  })
})
