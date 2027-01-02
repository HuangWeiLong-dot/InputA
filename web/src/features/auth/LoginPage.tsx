import { useState, type FormEvent } from 'react'
import { ArrowRight, LoaderCircle } from 'lucide-react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { useAuth } from '../../app/AuthContext'
import { useI18n } from '../../i18n/useI18n'

export function LoginPage() {
  const { t } = useI18n()
  const { token, signIn, signInWithToken, accountLoading } = useAuth()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [pastedToken, setPastedToken] = useState('')
  const [tokenMode, setTokenMode] = useState(false)
  const [error, setError] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  if (token) return <Navigate to="/" replace />

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(false)
    setSubmitting(true)
    try {
      if (tokenMode) await signInWithToken(pastedToken)
      else await signIn(username, password)
      navigate('/', { replace: true })
    } catch {
      setError(true)
      setPassword('')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="login-page">
      <section className="login-panel">
        <div className="login-form-wrap">
          <Link to="/" className="brand login-brand"><span className="brand-mark" />InputA</Link>
          <h2>{t('welcomeBack')}</h2>
          <p>{t('loginSubtitle')}</p>
          <form onSubmit={submit}>
            {tokenMode ? (
              <label className="field">
                <span>{t('token')}</span>
                <textarea
                  value={pastedToken}
                  onChange={(event) => setPastedToken(event.target.value)}
                  rows={4}
                  required
                  autoComplete="off"
                  spellCheck={false}
                  placeholder="Token…"
                />
                <small>{t('tokenHint')}</small>
              </label>
            ) : (
              <>
                <label className="field">
                  <span>{t('username')}</span>
                  <input value={username} onChange={(event) => setUsername(event.target.value)} required autoComplete="username" />
                </label>
                <label className="field">
                  <span>{t('password')}</span>
                  <input type="password" value={password} onChange={(event) => setPassword(event.target.value)} required autoComplete="current-password" />
                </label>
              </>
            )}
            {error && <p className="form-error" role="alert">{t('loginError')}</p>}
            <button className="button primary login-submit" type="submit" disabled={submitting || accountLoading}>
              {submitting || accountLoading ? <LoaderCircle size={18} className="spin" /> : <ArrowRight size={18} />}
              {submitting || accountLoading ? t('signingIn') : t('signIn')}
            </button>
          </form>
          <button className="text-button token-toggle" type="button" onClick={() => { setTokenMode((value) => !value); setError(false) }}>
            {tokenMode ? t('username') + ' + ' + t('password') : t('orToken')}
          </button>
        </div>
      </section>
    </main>
  )
}
