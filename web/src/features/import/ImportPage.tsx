import { useState, type FormEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { ApiError } from '../../api/client'
import { useAuth } from '../../app/AuthContext'
import { useI18n } from '../../i18n/useI18n'
import { recordImportHistory } from '../../storage/db'

export function ImportPage() {
  const { language } = useAuth()
  return language && <ImportForm key={language} language={language} />
}

function ImportForm({ language }: { language: string }) {
  const { api } = useAuth()
  const { t } = useI18n()
  const client = useQueryClient()
  const [validation, setValidation] = useState('')
  const mutation = useMutation({
    mutationFn: async (input: Parameters<typeof api.importLesson>[1]) => {
      const id = await api.importLesson(language, input)
      void client.invalidateQueries({ queryKey: ['shelf', language] })
      if (!id) return null
      const saved = await recordImportHistory(language, { id, title: input.title }).catch(() => null)
      void client.invalidateQueries({ queryKey: ['importHistory', language] })
      return { id, saved }
    },
  })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending) return
    const data = new FormData(event.currentTarget)
    const field = (name: string) => String(data.get(name) ?? '').trim()
    const title = field('title')
    const text = field('text') || undefined
    const url = field('url') || undefined
    if (!title || !(text || url)) return setValidation(t('importRequired'))
    if (url) {
      const source = URL.canParse(url) && new URL(url)
      if (!source || !['https:', 'http:'].includes(source.protocol) || source.username || source.password) {
        return setValidation(t('importBadUrl'))
      }
    }
    setValidation('')
    mutation.mutate({ title, text, url, level: Number(field('level')), collection_title: field('collection') || undefined })
  }

  const error = mutation.error
  const message = error instanceof ApiError && error.status === 413 ? t('importLarge')
    : error instanceof ApiError && [400, 422].includes(error.status) ? error.message
    : error ? t('importFailed') : ''
  const result = mutation.data

  return (
    <section className="import-page page-stack">
      <div className="page-heading"><div><h1>{t('importLesson')}</h1><p>{t('importHelp')}</p></div></div>
      {mutation.isSuccess ? (
        <div role="status">
          {result ? <>
            {!result.saved && <p>{t('importNoHistory')}</p>}
            <Link className="button primary" to={'/reader/' + result.id}>{t('startReading')}</Link>
          </> : <p>{t('importWaiting')}</p>}
          <button className="button secondary" onClick={() => mutation.reset()}>{t('importLesson')}</button>
        </div>
      ) : (
        <form onSubmit={submit}>
          <fieldset disabled={mutation.isPending}>
            <label className="field">{t('importTitle')}<input name="title" required /></label>
            <label className="field">{t('importUrl')}<input name="url" type="url" placeholder="https://" /></label>
            <label className="field">{t('importText')}<textarea name="text" rows={8} /></label>
            <div className="button-row">
              <label className="field">{t('importLevel')}
                <select className="language-select" name="level" defaultValue="2">
                  {[1, 2, 3, 4, 5, 6].map(level => <option key={level}>{level}</option>)}
                </select>
              </label>
              <label className="field">{t('importCollection')}<input name="collection" /></label>
            </div>
            {(validation || message) && <p className="form-error" role="alert">{validation || message}</p>}
            <button className="button primary">{t(mutation.isPending ? 'importing' : 'importLesson')}</button>
          </fieldset>
        </form>
      )}
    </section>
  )
}
