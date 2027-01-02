import { offlineLanguages } from '../../offline'
import { useEffect, useState, useRef } from 'react'
import { guestDB, studyNote, type LocalLessonRecord } from '../../storage/db'
import { useWords } from '../../app/useWords'
import { useQuery } from '@tanstack/react-query'

export function Note({ language, term, context }: { language: string; term: string; context?: string }) {
  const { setStatus, wordMap } = useWords()
  const key = term.trim().toLowerCase()
  const info = useQuery({
    queryKey: ['note', language, key, context],
    queryFn: () => studyNote(language, key, context),
    staleTime: 0,
  })
  const [status, setMessage] = useState('')
  if (info.isError) return <p>Unable to load your note.</p>
  if (!info.data) return <p>Loading note…</p>
  return (
    <>
      <form
        className="local-note"
        onSubmit={async (e) => {
          e.preventDefault()
          const note = String(new FormData(e.currentTarget).get('note') ?? '').trim()
          try {
            const db = await guestDB()
            const tx = db.transaction('notes', 'readwrite')
            const current = await tx.store.get([language, key])
            await tx.store.put({ note, context: context ?? current?.context ?? '' }, [language, key])
            await tx.done
            if (note && !wordMap.has(key)) await setStatus(key, 1)
            await info.refetch()
            setMessage('Saved on this device.')
          } catch {
            setMessage('Unable to save note.')
          }
        }}
      >
        {!context && info.data.context && <p>{info.data.context}</p>}
        <label className="field">
          Your note
          <textarea
            name="note"
            key={info.data.note}
            defaultValue={info.data.note}
            maxLength={10000}
            placeholder="Add a definition or example"
            onChange={() => setMessage('')}
          />
        </label>
        <button className="button secondary" type="submit">
          Save note
        </button>{' '}
        <span role="status">{status}</span>
      </form>
      <LinkedTerms language={language} term={key} />
    </>
  )
}

export function Narration({ record, language }: { record: LocalLessonRecord; language: string }) {
  const ref = useRef<HTMLAudioElement>(null)
  const [playing, setPlaying] = useState(false)
  const [error, setError] = useState('')
  const run = useRef(0)
  useEffect(() => {
    const player = ref.current
    const url = record.audio ? URL.createObjectURL(record.audio) : null
    if (player && url) player.src = url
    const current = run
    return () => {
      current.current++
      if (url) URL.revokeObjectURL(url)
    }
  }, [record.audio])
  function toggle() {
    const id = ++run.current
    window.speechSynthesis?.cancel()
    if (playing) {
      setPlaying(false)
      return
    }
    const voice = window.speechSynthesis
      ?.getVoices()
      .find((v) => v.localService && v.lang.toLowerCase().split(/[-_]/)[0] === language)
    if (!voice) {
      setError('Install a local voice or attach a WAV in the lesson.')
      return
    }
    setError('')
    setPlaying(true)
    const parts = Array.from(
      new Intl.Segmenter(language, { granularity: 'sentence' }).segment(record.body),
      (s) => s.segment,
    ).flatMap((s) => s.match(/[\s\S]{1,240}/gu) ?? [])
    function speak(i: number) {
      if (run.current !== id || !voice) return
      if (i === parts.length) {
        setPlaying(false)
        return
      }
      const u = new SpeechSynthesisUtterance(parts[i])
      u.voice = voice
      u.lang = voice.lang
      u.onend = () => speak(i + 1)
      u.onerror = () => {
        if (run.current === id) {
          setPlaying(false)
          setError('Local speech stopped.')
        }
      }
      speechSynthesis.speak(u)
    }
    speak(0)
  }
  return record.audio ? (
    <audio controls ref={ref} aria-label="Lesson recording">
      <track kind="captions" />
    </audio>
  ) : (
    <div>
      <button className="text-button" onClick={toggle}>
        {playing ? 'Stop reading' : 'Read aloud'}
      </button>
      {error && <p role="status">{error}</p>}
    </div>
  )
}

function LinkedTerms({ language, term }: { language: string; term: string }) {
  const [message, setMessage] = useState('')
  const same = (w: { language: string; term: string }) =>
    w.language === language && w.term.trim().toLowerCase() === term
  const links = useQuery({
    queryKey: ['links', language, term],
    queryFn: async () => {
      const groups = (await (await guestDB()).get('links', 'all')) ?? []
      return groups.find((g) => g.some(same))?.filter((w) => !same(w)) ?? []
    },
  })
  return (
    <details>
      <summary>Linked words ({links.data?.length ?? 0})</summary>
      {links.data?.map((w) => (
        <p key={w.language + ':' + w.term}>
          {w.language.toUpperCase()} · {w.term}
        </p>
      ))}
      <form
        onSubmit={async (e) => {
          e.preventDefault()
          const form = e.currentTarget
          const data = new FormData(form)
          const other = {
            language: String(data.get('language')),
            term: String(data.get('term')).trim().toLowerCase(),
          }
          if (!other.term || other.language === language) return
          try {
            const tx = (await guestDB()).transaction('links', 'readwrite')
            const groups = (await tx.store.get('all')) ?? []
            const connected = groups.filter((g) =>
              g.some(
                (w) => same(w) || (w.language === other.language && w.term.toLowerCase() === other.term),
              ),
            )
            const combined = [...connected.flat(), { language, term }, other]
            const unique = new Map(combined.map((w) => [w.language + ':' + w.term.trim().toLowerCase(), w]))
            await tx.store.put(
              [...groups.filter((g) => !connected.includes(g)), Array.from(unique.values())],
              'all',
            )
            await tx.done
            await links.refetch()
            form.reset()
            setMessage('Linked in both languages.')
          } catch {
            setMessage('Unable to link these words.')
          }
        }}
      >
        <label className="field">
          Other language
          <select name="language">
            {offlineLanguages
              .filter((l) => l.code !== language)
              .map((l) => (
                <option key={l.code} value={l.code}>
                  {l.name}
                </option>
              ))}
          </select>
        </label>
        <label className="field">
          Related word
          <input required name="term" maxLength={160} />
        </label>
        <button className="button secondary">Link words</button>
        <span role="status">{message}</span>
      </form>
    </details>
  )
}
