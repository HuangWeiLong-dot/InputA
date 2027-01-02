import { offline } from '../../offline'
import { changeLocalLesson } from '../../storage/db'
import { useState } from 'react'
import { ArrowLeft, Bookmark, BookmarkCheck, Clock, Play } from 'lucide-react'
import { Link, Navigate, useParams } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useAuth } from '../../app/AuthContext'
import { useWords } from '../../app/useWords'
import { LessonImage, formatDuration } from '../../components/LessonCard'
import { CountUp } from '../../components/CountUp'
import { EmptyState, ErrorState, LoadingState } from '../../components/Feedback'
import { lessonStats } from '../../domain/words'
import { localLessonToDetail } from '../../domain/localLessons'
import { cacheLesson, deleteBookmark, getCachedLesson, getLocalLesson, getPlaylistItems, listBookmarks, putBookmark, queuePlaylistItem, removePlaylistItem } from '../../storage/db'
import { useI18n } from '../../i18n/useI18n'

export function LessonPage() {
  const { id = '' } = useParams()
  const { t } = useI18n()
  const [message,setMessage]=useState('')
  const { api, language } = useAuth()
  const { wordMap } = useWords()
  const queryClient = useQueryClient()
  const lessonId = Number(id)
  const query = useQuery({
    queryKey: ['lesson', language, lessonId],
    networkMode: lessonId < 0 ? 'always' : 'online',
    queryFn: async () => {
      if (lessonId < 0) {
        const local = await getLocalLesson(language ?? '', lessonId)
        if (!local) throw new Error(t('emptyLesson'))
        return { lesson: localLessonToDetail(local), cached: true, local }
      }
      const cached = await getCachedLesson(language ?? '', lessonId).catch(() => null)
      try {
        const lesson = await api.getLesson(language ?? '', lessonId)
        void cacheLesson(language ?? '', lesson).catch(() => undefined)
        return { lesson, cached: false }
      } catch (error) {
        if (cached) return { lesson: cached, cached: true }
        throw error
      }
    },
    enabled: Boolean(language && Number.isInteger(lessonId)),
  })
  const bookmarks = useQuery({
    queryKey: ['bookmarks', language],
    queryFn: () => listBookmarks(language ?? ''),
    enabled: Boolean(language),
  })
  const playlist = useQuery({
    queryKey: ['playlist', language],
    queryFn: () => getPlaylistItems(language ?? ''),
    enabled: Boolean(language),
  })
  if (query.isLoading) return <LoadingState />
  if (query.isError || !query.data) return <ErrorState message={query.error?.message} onRetry={() => query.refetch()} />
  const { lesson, cached } = query.data
  if (lesson.isCourse) return <Navigate to={`/course/${lesson.libraryId}`} replace state={{ lesson }} />
  const stats = lesson.text ? lessonStats(lesson.text, language ?? 'en', wordMap) : null
  const saved = bookmarks.data?.some((record) => record.lessonId === lesson.id) ?? false
  const playlistKey = `${language ?? ''}:${lesson.id}`
  const inPlaylist = playlist.data?.some((item) => item.key === playlistKey) ?? false
  const duration = formatDuration(lesson.durationSec)

  async function togglePlaylist() {
    if (!language) return
    if (inPlaylist) await removePlaylistItem(language, playlistKey)
    else await queuePlaylistItem(language, lesson)
    await queryClient.invalidateQueries({ queryKey: ['playlist', language] })
  }

  async function toggleBookmark() {
    if (!lesson || !language) return
    if (saved) await deleteBookmark(language, lesson.id)
    else await putBookmark({ language, lessonId: lesson.id, lesson, savedAt: new Date().toISOString() })
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['bookmarks', language] }),
      queryClient.invalidateQueries({ queryKey: ['home-local', language] }),
    ])
  }

  return (
    <div className="page-stack lesson-detail-page">
      <Link className="back-link" to={lesson.id < 0 ? '/lessons' : '/explore'}><ArrowLeft size={16} />{t('back')}</Link>
      {cached && lesson.id > 0 && <p className="offline-banner">{t('serverUnavailable')}</p>}
      <section className="detail-hero">
        <LessonImage src={lesson.imageUrl} />
        <div className="detail-hero-content">
          <div className="detail-labels">
            <span className="pill">{t('lesson')}</span>
            {lesson.level !== null && <span className="pill">{t('level', { level: lesson.level })}</span>}
            {duration && <span className="pill"><Clock size={13} />{duration}</span>}
          </div>
          <h1>{lesson.title}</h1>
          <p>{lesson.description}</p>
          <div className="button-row">
            <Link className="button primary" to={`/reader/${lesson.id}`}><Play size={17} />{t('startReading')}</Link>
            {lesson.id > 0 && <button className={saved ? 'button secondary saved' : 'button secondary'} onClick={toggleBookmark}>
              {saved ? <BookmarkCheck size={17} /> : <Bookmark size={17} />}{saved ? t('saved') : t('save')}
            </button>}
            {lesson.audioUrl && <button className={inPlaylist ? 'button secondary saved' : 'button secondary'} onClick={() => void togglePlaylist()}>
              {inPlaylist ? t('inPlaylist') : t('addToPlaylist')}
            </button>}
          </div>
        </div>
      </section>
      {offline && query.data.local && <section className="offline-files">
        <h2>On this device</h2>
        <label>Attach WAV recording <input type="file" accept=".wav,audio/wav" onChange={async e=>{
          const file=e.target.files?.[0];e.target.value=''
          if(!file)return
          try {
            if(file.size<45||file.size>64*1024*1024||!/^RIFF[\s\S]{4}WAVE/.test(new TextDecoder('latin1').decode(await file.slice(0,12).arrayBuffer())))throw new Error()
            await changeLocalLesson(language!,lessonId,{audio:file})
            await query.refetch()
            setMessage('Recording saved.')
          }catch{setMessage('Choose a valid WAV file up to 64 MiB.')}
        }}/></label>
        {query.data.local.audio && <span>Recording available in the reader</span>}
        <button className="text-button" onClick={async()=>{
          try{await changeLocalLesson(language!,lessonId,{finished:!query.data?.local?.finished});await query.refetch()}catch{setMessage('Unable to change completion.')}
        }}>{query.data.local.finished?'Mark unfinished':'Mark complete'}</button>
        <span role="status">{message}</span>
      </section>}
      <section className="detail-stats">
        <div><strong>{stats ? <CountUp value={stats.total} /> : '—'}</strong><span>{t('totalWords')}</span></div>
        <div><strong>{stats ? <CountUp value={stats.unique} /> : '—'}</strong><span>{t('uniqueWords')}</span></div>
        <div className="accent"><strong>{stats ? <CountUp value={stats.newWords} /> : (lesson.newWordsCount ?? '—')}</strong><span>{t('newWords')}</span></div>
      </section>
      <p className="stat-source">{stats ? t('computedLocally') : t('serverNumbers')}</p>
      {lesson.description && <section><h2>{t('description')}</h2><p className="detail-description">{lesson.description}</p></section>}
      {!lesson.text && <EmptyState title={t('noResults')} />}
    </div>
  )
}
