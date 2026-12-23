import { useState, type FormEvent } from 'react'
import { Search, X } from 'lucide-react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useAuth } from '../../app/AuthContext'
import { LessonCard } from '../../components/LessonCard'
import { EmptyState, ErrorState, LoadingState } from '../../components/Feedback'
import { useI18n } from '../../i18n/useI18n'

export function ExplorePage() {
  const { language } = useAuth()
  return <ExplorePageContent key={language ?? 'none'} />
}

function ExplorePageContent() {
  const { t } = useI18n()
  const { api, language, token } = useAuth()
  const [input, setInput] = useState('')
  const [query, setQuery] = useState('')
  const [provider, setProvider] = useState<string | null>(null)
  const browsing = !query && provider === null
  const providers = useQuery({
    queryKey: ['providers', language],
    queryFn: ({ signal }) => api.getProviders(language ?? '', signal),
    enabled: Boolean(language && token),
    staleTime: 5 * 60_000,
  })
  const shelves = useQuery({
    queryKey: ['shelf', language],
    queryFn: ({ signal }) => api.getShelf(language ?? '', signal),
    enabled: Boolean(language && token && browsing),
    staleTime: 60_000,
  })
  // 书架对部分账号/语言是空的，但搜索接口仍有内容：和 Android 一样用搜索兜底。
  const fallback = useQuery({
    queryKey: ['shelf-fallback', language],
    queryFn: ({ signal }) => api.search(language ?? '', null, null, signal),
    enabled: Boolean(language && token && browsing && shelves.isSuccess && (shelves.data?.length ?? 0) === 0),
    staleTime: 60_000,
  })
  const results = useQuery({
    queryKey: ['search', language, query, provider],
    queryFn: ({ signal }) => api.search(language ?? '', query || null, provider, signal),
    enabled: Boolean(language && token && !browsing),
    placeholderData: keepPreviousData,
    staleTime: 30_000,
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    setQuery(input.trim())
  }
  function clearSearch() {
    setInput('')
    setQuery('')
  }

  return (
    <div className="page-stack explore-page">
      <div className="page-heading"><div><span className="eyebrow">LingQ</span><h1>{t('navExplore')}</h1></div></div>
      <form className="search-form" onSubmit={submit} role="search">
        <Search size={20} />
        <input type="search" value={input} onChange={(event) => setInput(event.target.value)} placeholder={t('searchLessons')} aria-label={t('search')} />
        {(input || query) && <button type="button" className="icon-button" onClick={clearSearch} aria-label={t('dismiss')}><X size={18} /></button>}
        <button className="button primary" type="submit">{t('search')}</button>
      </form>
      <p className="muted">{t('searchHint')}</p>
      {providers.isError && <ErrorState onRetry={() => providers.refetch()} />}
      <div className="filter-chips" aria-label={t('providers')}>
        <button className={provider === null ? 'chip active' : 'chip'} aria-pressed={provider === null} onClick={() => setProvider(null)}>{t('allProviders')}</button>
        {(providers.data ?? []).map((item) => (
          <button key={item.id} className={provider === item.id ? 'chip active' : 'chip'} aria-pressed={provider === item.id} onClick={() => setProvider(item.id)}>{item.title}</button>
        ))}
      </div>
      <div className="section-heading"><h2>{browsing ? t('browseLessons') : t('results')}</h2></div>
      {browsing ? (
        shelves.isLoading ? <LoadingState /> : shelves.isError ? (
          <ErrorState message={shelves.error.message} onRetry={() => shelves.refetch()} />
        ) : shelves.data?.length ? (
          shelves.data.map((section) => (
            <section className="explore-shelf" key={section.title}>
              <div className="section-heading"><h2>{section.title}</h2><span className="muted">{section.lessons.length} {t('lessons')}</span></div>
              <div className="lesson-grid">{section.lessons.map((lesson) => <LessonCard key={lesson.id} lesson={lesson} />)}</div>
            </section>
          ))
        ) : fallback.isLoading ? (
          <LoadingState />
        ) : fallback.isError ? (
          <ErrorState onRetry={() => fallback.refetch()} />
        ) : fallback.data?.length ? (
          <section className="explore-shelf">
            <div className="section-heading"><h2>{t('allResources')}</h2><span className="muted">{fallback.data.length} {t('lessons')}</span></div>
            <div className="lesson-grid">{fallback.data.map((lesson) => <LessonCard key={lesson.id} lesson={lesson} />)}</div>
          </section>
        ) : <EmptyState title={t('noResults')} body={t('emptyLibrary')} />
      ) : (
        <div aria-busy={results.isFetching}>
          {results.isFetching && results.data && <p className="muted results-status" role="status">{t('updatingResults')}</p>}
          {results.isLoading ? <LoadingState /> : results.isError ? (
            <ErrorState message={results.error.message} onRetry={() => results.refetch()} />
          ) : results.data?.length ? (
            <div className="lesson-grid">{results.data.map((lesson) => <LessonCard key={lesson.id} lesson={lesson} />)}</div>
          ) : (
            <EmptyState
              title={t('noResults')}
              body={provider ? t('noProviderResults') : t('noSearchResults')}
              action={provider ? <button className="button secondary" onClick={() => setProvider(null)}>{t('allProviders')}</button> : undefined}
            />
          )}
        </div>
      )}
    </div>
  )
}
