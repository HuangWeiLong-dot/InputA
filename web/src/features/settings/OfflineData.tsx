import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { exportLibrary, exportRecords, preview } from '../../storage/archives'

export function OfflineData({ language }: { language: string }) {
  const query = useQueryClient()
  const [result, setResult] = useState('')
  const [pending, setPending] = useState<Awaited<ReturnType<typeof preview>>>()
  const [busy, setBusy] = useState(false)
  async function run(action: () => Promise<void>) {
    setBusy(true)
    setResult('')
    try {
      await action()
    } catch {
      setResult(
        'Check the language, file format, available storage and size. A library must contain at least one lesson.',
      )
    } finally {
      setBusy(false)
    }
  }
  async function download(type: 'library' | 'records') {
    const blob = type === 'library' ? await exportLibrary(language) : await exportRecords(language)
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = 'InputA-' + language + '-' + type + (type === 'library' ? '.zip' : '.json')
    a.click()
    setTimeout(() => URL.revokeObjectURL(a.href), 30000)
  }
  return (
    <section className="settings-section offline-files">
      <h2>Offline backups · {language.toUpperCase()}</h2>
      <p>
        Exchange lessons and recordings (ZIP) or word levels, notes and linked groups (JSON) with InputA for
        Android. Import adds missing entries only. Reading positions and completion stay on this device.
      </p>
      <div className="button-row">
        <button
          disabled={busy}
          className="button secondary"
          onClick={() => void run(() => download('library'))}
        >
          Export lessons
        </button>
        <button
          disabled={busy}
          className="button secondary"
          onClick={() => void run(() => download('records'))}
        >
          Export learning records
        </button>
      </div>
      <label>
        Preview backup (up to 128 MiB)
        <input
          disabled={busy}
          type="file"
          accept=".zip,.json,application/zip,application/json"
          onChange={(e) => {
            const file = e.target.files?.[0]
            e.target.value = ''
            setPending(undefined)
            if (file) void run(async () => setPending(await preview(file, language)))
          }}
        />
      </label>
      {pending && (
        <div>
          <p>{pending.summary}</p>
          <div className="button-row">
            <button
              disabled={busy}
              className="button primary"
              onClick={() =>
                void run(async () => {
                  await pending.apply()
                  setPending(undefined)
                  await query.invalidateQueries()
                  setResult('Import complete. Existing entries were kept.')
                })
              }
            >
              Import backup
            </button>
            <button disabled={busy} className="button secondary" onClick={() => setPending(undefined)}>
              Cancel
            </button>
          </div>
        </div>
      )}
      <span role="status">{busy ? 'Working…' : result}</span>
    </section>
  )
}
