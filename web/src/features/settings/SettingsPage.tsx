import {offline} from '../../offline'
import {lazy,Suspense} from 'react'
import { useState, type ChangeEvent } from 'react'
import { Code2, Database, Globe2, LogOut, RotateCcw, Type } from 'lucide-react'
import { useAuth } from '../../app/AuthContext'
import { usePreferences } from '../../app/PreferencesContext'
import { useI18n } from '../../i18n/useI18n'
import type { Preferences } from '../../storage/preferences'
import {
  MAX_CUSTOM_CSS_BYTES,
  clearCustomCss,
  customCssBytes,
  loadCustomCss,
  saveCustomCss,
  validateCustomCss,
  type CustomCssError,
} from '../../storage/customCss'

const ERROR_KEYS: Record<CustomCssError, 'customCssTooLarge' | 'customCssScript' | 'customCssImportBlocked' | 'customCssInvalid'> = {
  tooLarge: 'customCssTooLarge',
  script: 'customCssScript',
  importRule: 'customCssImportBlocked',
  invalid: 'customCssInvalid',
}

const OfflineData=lazy(async()=>({default:(await import('./OfflineData')).OfflineData}))

export function SettingsPage() {
  const { t } = useI18n()
  const { preferences, update } = usePreferences()
  const { profile, signOut, language } = useAuth()
  const [stored] = useState(loadCustomCss)
  const [css, setCss] = useState(stored.css)
  const [cssEnabled, setCssEnabled] = useState(stored.enabled)
  const [cssError, setCssError] = useState<CustomCssError | null>(null)
  const [cssStatus, setCssStatus] = useState<'applied' | 'copied' | null>(null)

  const cssBytes = customCssBytes(css)
  const overLimit = cssBytes > MAX_CUSTOM_CSS_BYTES

  function applyCss(nextCss = css, nextEnabled = cssEnabled) {
    const error = saveCustomCss(nextCss, nextEnabled)
    if (error) {
      setCssError(error)
      setCssStatus(null)
      return
    }
    setCssEnabled(nextEnabled)
    setCssError(null)
    setCssStatus('applied')
  }

  function toggleCss(next: boolean) {
    if (next) {
      applyCss(css, true)
    } else {
      saveCustomCss(css, false)
      setCssEnabled(false)
      setCssError(null)
      setCssStatus('applied')
    }
  }

  async function importFile(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    if (file.size > MAX_CUSTOM_CSS_BYTES) {
      setCssError('tooLarge')
      setCssStatus(null)
      return
    }
    const text = await file.text()
    setCss(text)
    setCssError(validateCustomCss(text))
    setCssStatus(null)
  }

  function exportCss() {
    const blob = new Blob([css], { type: 'text/css;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = 'inputa-custom.css'
    link.click()
    URL.revokeObjectURL(url)
  }

  async function copyCss() {
    try {
      await navigator.clipboard.writeText(css)
      setCssStatus('copied')
    } catch {
      setCssStatus(null)
    }
  }

  function resetCss() {
    clearCustomCss()
    setCss('')
    setCssEnabled(false)
    setCssError(null)
    setCssStatus('applied')
  }

  return (
    <div className="page-stack settings-page">
      <div className="page-heading"><div><span className="eyebrow">InputA</span><h1>{t('settingsTitle')}</h1></div></div>
      <section className="settings-section">
        <div className="settings-section-title"><Type size={19} /><h2>{t('readingPreferences')}</h2></div>
        <div className="setting-row">
          <label htmlFor="reader-mode"><strong>{t('readerMode')}</strong></label>
          <select id="reader-mode" value={preferences.readerMode} onChange={(event) => update({ readerMode: event.target.value as Preferences['readerMode'] })}>
            <option value="page">{t('pageMode')}</option>
            <option value="sentence">{t('sentenceMode')}</option>
            <option value="scroll">{t('scrollMode')}</option>
          </select>
        </div>
        <div className="setting-row">
          <label htmlFor="font-scale"><strong>{t('fontSize')}</strong><small>{Math.round(preferences.fontScale * 100)}%</small></label>
          <input id="font-scale" type="range" min="0.85" max="1.35" step="0.05" value={preferences.fontScale} onChange={(event) => update({ fontScale: Number(event.target.value) })} />
        </div>
        <div className="setting-row">
          <label htmlFor="daily-goal"><strong>{t('goalSetting')}</strong><small>{preferences.dailyGoal}</small></label>
          <input id="daily-goal" type="range" min="5" max="100" step="5" value={preferences.dailyGoal} onChange={(event) => update({ dailyGoal: Number(event.target.value) })} />
        </div>
        <Toggle label={t('autoCreate')} checked={preferences.autoCreateLingq} onChange={(checked) => update({ autoCreateLingq: checked })} />
        <Toggle label={t('pronounceOnTap')} checked={preferences.pronounceOnTap} onChange={(checked) => update({ pronounceOnTap: checked })} />
        <button className="button secondary" onClick={() => update({ readerMode: 'page', fontScale: 1, autoCreateLingq: true, pronounceOnTap: false, translationLanguage: '', autoTranslate: true })}><RotateCcw size={16} />{t('resetSettings')}</button>
      </section>
      {offline ? <Suspense fallback={<p>Loading backups…</p>}><OfflineData language={language!}/></Suspense> : <section className="settings-section">
        <div className="settings-section-title"><Globe2 size={19} /><h2>{t('wordPopup')}</h2></div>
        <div className="setting-row">
          <label><strong>{t('translationLanguage')}</strong></label>
          <div className="segmented-control translation-targets" role="group" aria-label={t('translationLanguage')}>
            {([['', 'translationAuto'], ['zh', 'Chinese'], ['en', 'English'], ['ja', 'Japanese'], ['ko', 'Korean']] as const).map(([value, label]) => (
              <button
                key={value || 'auto'}
                className={preferences.translationLanguage === value ? 'active' : ''}
                aria-pressed={preferences.translationLanguage === value}
                onClick={() => update({ translationLanguage: value })}
              >
                {value ? label : t(label)}
              </button>
            ))}
          </div>
        </div>
        <Toggle label={t('translateWord')} checked={preferences.autoTranslate !== false} onChange={(checked) => update({ autoTranslate: checked })} />
        <p className="settings-hint">{t('translationHint')}</p>
      </section>}
      <section className="settings-section">
        <div className="settings-section-title"><Code2 size={19} /><h2>{t('customCssTitle')}</h2></div>
        <p className="settings-hint">{t('customCssHint')}</p>
        <div className="css-toolbar">
          <label className="button secondary">
            {t('customCssImport')}
            <input type="file" accept=".css,text/css" className="visually-hidden" onChange={(event) => void importFile(event)} />
          </label>
          <button className="button secondary" onClick={exportCss} disabled={!css.trim()}>{t('customCssExport')}</button>
          <button className="button secondary" onClick={() => void copyCss()} disabled={!css.trim()}>{t('customCssCopy')}</button>
          <button className="button secondary" onClick={resetCss} disabled={!css && !cssEnabled}>{t('customCssReset')}</button>
        </div>
        <textarea
          className="css-editor"
          value={css}
          onChange={(event) => { setCss(event.target.value); setCssStatus(null) }}
          placeholder={t('customCssPlaceholder')}
          spellCheck={false}
          aria-label={t('customCssTitle')}
        />
        <div className="css-footer">
          <span className={overLimit ? 'css-size over' : 'css-size'}>
            {Math.round(cssBytes / 1024 * 10) / 10} / {MAX_CUSTOM_CSS_BYTES / 1024} KB
          </span>
          <Toggle label={t('customCssEnable')} checked={cssEnabled} onChange={toggleCss} />
        </div>
        <div className="button-row">
          <button className="button primary" onClick={() => applyCss(css, true)} disabled={overLimit}>{t('customCssApply')}</button>
        </div>
        {cssError && <p className="form-error">{t(ERROR_KEYS[cssError])}</p>}
        {!cssError && cssStatus && (
          <p className="muted">{cssStatus === 'copied' ? t('customCssCopied') : t('customCssApplied')}</p>
        )}
      </section>
      <section className="settings-section privacy-section">
        <div className="settings-section-title"><Database size={19} /><h2>{t('privacyTitle')}</h2></div>
        <p>{offline ? 'Offline lessons, vocabulary and notes are separate from account data. Clearing browser storage removes them. Back up your library before clearing data.' : t('privacyBody')}</p>
        <div className="account-settings"><div className="avatar">{profile?.displayName.slice(0, 1).toUpperCase() || 'A'}</div><div><strong>{offline?'Offline library':profile?.displayName || profile?.username}</strong>{!offline&&<span>LingQ</span>}</div><button className="button secondary" onClick={signOut}><LogOut size={16} />{offline?'Exit offline mode':t('signOut')}</button></div>
      </section>
    </div>
  )
}

function Toggle({ label, checked, onChange }: { label: string; checked: boolean; onChange: (value: boolean) => void }) {
  return (
    <label className="setting-row toggle-row">
      <strong>{label}</strong>
      <input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} />
      <span className="toggle-track" aria-hidden="true"><span /></span>
    </label>
  )
}
