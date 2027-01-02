import { offline } from '../../offline'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { useAuth } from '../../app/AuthContext'
import { useI18n } from '../../i18n/useI18n'
import { ImportError, maxCharacters, readSource } from '../../domain/importText'
import { saveLocalLesson } from '../../storage/db'

export function ImportPage() {
  const { language } = useAuth()
  return language && <ImportForm key={language} language={language} />
}

function ImportForm({ language }: { language: string }) {
  const { t } = useI18n()
  const client = useQueryClient()
  const navigate = useNavigate()
  const [url, setUrl] = useState('')
  const [title, setTitle] = useState('')
  const [body, setBody] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const active = useRef<AbortController | null>(null)
  useEffect(() => () => active.current?.abort(), [])

  async function load(source: File | string) {
    const controller = new AbortController()
    active.current = controller
    setBusy(true)
    setError('')
    try {
      const article = await readSource(source, controller.signal)
      if (controller.signal.aborted) return
      setTitle(title.trim() || article.title)
      setBody(article.body)
    } catch (err) {
      setError(t(err instanceof ImportError ? err.key : 'importBlocked'))
    } finally {
      setBusy(false)
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (busy || !title.trim() || !body.trim()) return
    if (body.length > maxCharacters) return setError(t('importLarge'))
    const controller = new AbortController()
    active.current = controller
    setBusy(true)
    try {
      const record = await saveLocalLesson(language, { title, body, imported: true })
      for (const key of ['importHistory', 'localLessons', 'lesson', 'reader']) {
        void client.invalidateQueries({ queryKey: [key, language] })
      }
      if (!controller.signal.aborted) void navigate('/reader/' + record.id, { replace: true })
    } catch {
      setError(t('importStorage'))
      setBusy(false)
    }
  }

  return (
    <section className="import-page page-stack">
      <div className="page-heading"><div><h1>{t('importLesson')}</h1><p>{offline ? 'Text and files stay in your offline library on this device.' : t('importPrivacy')}</p></div></div>
      <fieldset disabled={busy || Boolean(body.trim())}>
        <legend>{t('importHint')}</legend>
        {!offline && <div className="button-row">
          <label className="field">{t('importUrl')}<input value={url} onChange={e => setUrl(e.target.value)} type="url" placeholder="https://" /></label>
          <button className="button secondary" disabled={!url.trim()} onClick={() => void load(url)}>{t('importFetch')}</button>
        </div>}
        <label className="field">{t('importFile')}
          <input type="file" accept=".txt,.md,.markdown,.html,.htm" onChange={e => {
            const file = e.target.files?.[0]
            e.target.value = ''
            if (file) void load(file)
          }} />
        </label>
      </fieldset>
      <form onSubmit={submit}>
        <fieldset disabled={busy}>
          <label className="field">{t('localLessonTitle')}<input required value={title} onChange={e => setTitle(e.target.value)} /></label>
          <label className="field">{t('localLessonBody')}<textarea rows={9} required value={body} onChange={e => { setBody(e.target.value); setError('') }} /></label>
          {error && <p className="form-error" role="alert">{error}</p>}
          <div className="button-row">
            <button className="button primary" disabled={!title.trim() || !body.trim()}>{t(busy ? 'importBusy' : 'importRead')}</button>
            <button type="button" className="text-button" onClick={() => { setTitle(''); setBody(''); setError('') }}>{t('importClear')}</button>
          </div>
        </fieldset>
      </form>
    </section>
  )
}
