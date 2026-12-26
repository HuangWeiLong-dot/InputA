import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertCircle, Pause, Play, Plus, Trash2, X } from 'lucide-react'
import { useAuth } from '../../app/AuthContext'
import { formatTime, useLessonAudio } from '../../app/useLessonAudio'
import { EmptyState, LoadingState } from '../../components/Feedback'
import { useI18n } from '../../i18n/useI18n'
import {
  deleteLocalLesson,
  getPlaylistItems,
  listImportHistory,
  listLocalLessons,
  movePlaylistItem,
  removeImportHistory,
  removePlaylistItem,
  saveLocalLesson,
} from '../../storage/db'
import type { LocalLessonRecord, PlaylistItem } from '../../storage/db'

function trackFor(item: PlaylistItem) {
  return {
    title: item.lesson.title,
    artist: item.lesson.collectionTitle ?? undefined,
    artwork: item.lesson.imageUrl,
  }
}

export function LessonsPage() {
  const { language } = useAuth()
  return language && <LessonLibrary key={language} language={language} />
}

function LessonLibrary({ language }: { language: string }) {
  const { t } = useI18n()
  const { api, token, languages } = useAuth()
  const queryClient = useQueryClient()
  const audio = useLessonAudio(api, language)

  const playlist = useQuery({ networkMode: 'always', queryKey: ['playlist', language], queryFn: () => getPlaylistItems(language) })
  const localLessons = useQuery({
    networkMode: 'always',
    queryKey: ['localLessons', language],
    queryFn: () => listLocalLessons(language ?? ''),
    enabled: Boolean(language && token),
  })
  const history = useQuery({ networkMode: 'always', queryKey: ['importHistory', language], queryFn: () => listImportHistory(language) })

  const [nowPlayingKey, setNowPlayingKey] = useState<string | null>(null)
  const items = playlist.data ?? []
  const nowPlaying = nowPlayingKey ? items.find((item) => item.key === nowPlayingKey) ?? null : null

  const [editingId, setEditingId] = useState<number | null>(null)
  const [editorOpen, setEditorOpen] = useState(false)
  const [lessonTitle, setLessonTitle] = useState('')
  const [lessonBody, setLessonBody] = useState('')

  function playItem(item: PlaylistItem) {
    if (!item.lesson.audioUrl) {
      audio.stop()
      setNowPlayingKey(null)
      audio.toggle(null)
      return
    }
    if (nowPlayingKey === item.key) {
      audio.toggle(item.lesson.audioUrl, trackFor(item))
      return
    }
    audio.stop()
    setNowPlayingKey(item.key)
    audio.toggle(item.lesson.audioUrl, trackFor(item))
  }

  async function refreshPlaylist() {
    await queryClient.invalidateQueries({ queryKey: ['playlist', language] })
  }

  async function moveItem(key: string, offset: -1 | 1) {
    await movePlaylistItem(language, key, offset)
    await refreshPlaylist()
  }

  async function removeItem(item: PlaylistItem) {
    if (nowPlayingKey === item.key) {
      audio.stop()
      setNowPlayingKey(null)
    }
    await removePlaylistItem(language, item.key)
    await refreshPlaylist()
  }

  function startNewLesson() {
    setEditingId(null)
    setLessonTitle('')
    setLessonBody('')
    setEditorOpen(true)
  }

  function startEditLesson(record: LocalLessonRecord) {
    setEditingId(record.id)
    setLessonTitle(record.title)
    setLessonBody(record.body)
    setEditorOpen(true)
  }

  async function submitLesson(event: FormEvent) {
    event.preventDefault()
    if (!language) return
    const record = await saveLocalLesson(language, {
      id: editingId ?? undefined,
      title: lessonTitle,
      body: lessonBody,
    })
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['importHistory', language] }),
      queryClient.invalidateQueries({ queryKey: ['home-local', language] }),
      queryClient.invalidateQueries({ queryKey: ['localLessons', language] }),
      queryClient.invalidateQueries({ queryKey: ['reader', language, record.id] }),
      queryClient.invalidateQueries({ queryKey: ['lesson', language, record.id] }),
    ])
    setEditorOpen(false)
    setEditingId(null)
    setLessonTitle('')
    setLessonBody('')
  }

  async function removeLocalLesson(record: LocalLessonRecord) {
    if (!language) return
    if (!window.confirm(t('confirmDeleteLocalLesson'))) return
    await deleteLocalLesson(language, record.id)
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['importHistory', language] }),
      queryClient.invalidateQueries({ queryKey: ['home-local', language] }),
      queryClient.invalidateQueries({ queryKey: ['localLessons', language] }),
      queryClient.invalidateQueries({ queryKey: ['playlist', language] }),
      queryClient.invalidateQueries({ queryKey: ['reader', language, record.id] }),
      queryClient.invalidateQueries({ queryKey: ['lesson', language, record.id] }),
    ])
    if (editingId === record.id) {
      setEditorOpen(false)
      setEditingId(null)
    }
  }

  async function removeHistory(id: string) {
    await removeImportHistory(id)
    await queryClient.invalidateQueries({ queryKey: ['importHistory', language] })
  }

  const canSave = lessonTitle.trim().length > 0 && lessonBody.trim().length > 0

  function languageLabel(code: string) {
    return languages.find((item) => item.code === code)?.name ?? code
  }

  return (
    <div className="page-stack lessons-page">
      <div className="page-heading">
        <div><span className="eyebrow">InputA</span><h1>{t('lessonsTitle')}</h1></div>
        <Link className="button primary" to="/import">{t('importLesson')}</Link>
      </div>

      <section className="lessons-section">
        <div className="section-heading">
          <div className="lessons-section-title"><h2>{t('playlistTitle')}</h2><span className="lessons-section-count">{items.length}</span></div>
        </div>
        {nowPlaying && (
          <div className="now-playing-card">
            <div className="now-playing-title"><span className="eyebrow">{t('nowPlaying')}</span><strong>{nowPlaying.lesson.title}</strong></div>
            <div className="audio-controls">
              <button className="icon-button" onClick={() => playItem(nowPlaying)} aria-label={audio.playing ? t('pause') : t('play')}>
                {audio.playing ? <Pause size={17} /> : <Play size={17} />}
              </button>
              <span>{formatTime(audio.position)}</span>
              <input
                type="range"
                min="0"
                max="1"
                step="0.01"
                value={audio.duration ? audio.position / audio.duration : 0}
                onChange={(event) => audio.seek(Number(event.target.value))}
                aria-label={t('audio')}
              />
              <span>{formatTime(audio.duration)}</span>
            </div>
          </div>
        )}
        {audio.notice && (
          <div className="lessons-notice" role="status">
            <AlertCircle size={16} aria-hidden="true" />
            <span className="lessons-notice-text">{audio.notice}</span>
            <button className="icon-button" onClick={audio.clearNotice} aria-label={t('dismiss')}><X size={15} /></button>
          </div>
        )}
        {playlist.isLoading ? <LoadingState /> : items.length ? (
          <ul className="word-list lesson-list">
            {items.map((item, index) => (
              <li className="word-row lesson-row" key={item.key}>
                <div className="lesson-row-main">
                  <strong>{item.lesson.title}</strong>
                  {item.lesson.collectionTitle && <span className="muted">{item.lesson.collectionTitle}</span>}
                </div>
                <div className="lesson-row-actions">
                  <button
                    className="icon-button"
                    onClick={() => playItem(item)}
                    aria-label={nowPlayingKey === item.key && audio.playing ? t('pause') : t('play')}
                  >
                    {nowPlayingKey === item.key && audio.playing ? <Pause size={16} /> : <Play size={16} />}
                  </button>
                  <button className="icon-button" onClick={() => void moveItem(item.key, -1)} disabled={index === 0} aria-label={t('moveUp')}>↑</button>
                  <button className="icon-button" onClick={() => void moveItem(item.key, 1)} disabled={index === items.length - 1} aria-label={t('moveDown')}>↓</button>
                  <button className="icon-button" onClick={() => void removeItem(item)} aria-label={t('removeFromPlaylist')}><X size={16} /></button>
                </div>
              </li>
            ))}
          </ul>
        ) : (
          <EmptyState
            title={t('playlistEmpty')}
            action={<Link className="button secondary" to="/explore">{t('lessonsFindAction')}</Link>}
          />
        )}
      </section>

      <section className="lessons-section">
        <div className="section-heading">
          <div className="lessons-section-title"><h2>{t('localLessonsTitle')}</h2><span className="lessons-section-count">{localLessons.data?.length ?? 0}</span></div>
          <button className="button secondary small" onClick={startNewLesson}><Plus size={15} />{t('newLocalLesson')}</button>
        </div>
        <p className="settings-hint">{t('localLessonsHint')}</p>
        {editorOpen && (
          <form className="local-lesson-editor" onSubmit={(event) => void submitLesson(event)}>
            <h3>{editingId === null ? t('newLocalLesson') : t('editLocalLesson')}</h3>
            <label>
              <span>{t('localLessonTitle')}</span>
              <input value={lessonTitle} onChange={(event) => setLessonTitle(event.target.value)} placeholder={t('localLessonTitlePlaceholder')} />
            </label>
            <label>
              <span>{t('localLessonBody')}</span>
              <textarea rows={8} value={lessonBody} onChange={(event) => setLessonBody(event.target.value)} placeholder={t('localLessonBodyPlaceholder')} />
            </label>
            <div className="button-row lesson-editor-actions">
              <button className="button primary" type="submit" disabled={!canSave}>{t('saveLocalLesson')}</button>
              <button className="button secondary" type="button" onClick={() => { setEditorOpen(false); setEditingId(null) }}>{t('cancel')}</button>
            </div>
          </form>
        )}
        {localLessons.isLoading ? <LoadingState /> : localLessons.data?.length ? (
          <ul className="word-list lesson-list">
            {localLessons.data.map((record) => (
              <li className="word-row lesson-row" key={record.id}>
                <div className="lesson-row-main">
                  <Link to={`/lesson/${record.id}`}><strong>{record.title}</strong></Link>
                </div>
                <div className="lesson-row-actions">
                  <button className="text-button" onClick={() => startEditLesson(record)}>{t('edit')}</button>
                  <button className="icon-button" onClick={() => void removeLocalLesson(record)} aria-label={t('delete')}><Trash2 size={16} /></button>
                </div>
              </li>
            ))}
          </ul>
        ) : (
          <EmptyState
            title={t('localLessonsEmpty')}
            action={<button className="button secondary" onClick={startNewLesson}>{t('localLessonsEmptyAction')}</button>}
          />
        )}
      </section>

      <section className="lessons-section">
        <div className="section-heading">
          <div className="lessons-section-title"><h2>{t('importHistoryTitle')}</h2><span className="lessons-section-count">{history.data?.length ?? 0}</span></div>
        </div>
        {history.isLoading ? <LoadingState /> : history.data?.length ? (
          <ul className="word-list lesson-list">
            {history.data.map((record) => (
              <li className="word-row lesson-row" key={record.id}>
                <div className="lesson-row-main">
                  <Link
                    to={`/lesson/${record.lessonId}`}
                  >
                    <strong>{record.title}</strong>
                  </Link>
                </div>
                <div className="lesson-row-actions">
                  <span className="muted">{languageLabel(record.language)}</span>
                  <button className="icon-button" onClick={() => void removeHistory(record.id)} aria-label={t('removeImportRecord')}><X size={16} /></button>
                </div>
              </li>
            ))}
          </ul>
        ) : (
          <EmptyState
            title={t('importHistoryEmpty')}
            action={<Link className="button secondary" to="/import">{t('importHistoryEmptyAction')}</Link>}
          />
        )}
      </section>
    </div>
  )
}
