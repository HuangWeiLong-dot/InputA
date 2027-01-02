import { offline } from '../offline'
import { BookOpen, Compass, House, LibraryBig, LogOut, Settings, Sparkles, TrendingUp } from 'lucide-react'
import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../app/AuthContext'
import { useI18n } from '../i18n/useI18n'

const items = [
  { to: '/', label: 'navHome', icon: House, end: true },
  { to: '/explore', label: 'navExplore', icon: Compass, end: false },
  { to: '/lessons', label: 'navLessons', icon: BookOpen, end: false },
  { to: '/vocabulary', label: 'navVocabulary', icon: LibraryBig, end: false },
  { to: '/review', label: 'navReview', icon: Sparkles, end: false },
  { to: '/stats', label: 'navStats', icon: TrendingUp, end: false },
] as const

export function AppShell() {
  const { t } = useI18n()
  const { profile, languages, language, selectLanguage, signOut } = useAuth()
  const navigation = (
    <>
      {items.filter(item => !offline || item.to !== '/explore').map(({ to, label, icon: Icon, end }) => (
        <NavLink key={to} to={to} end={end} className={({ isActive }) => `nav-item${isActive ? ' active' : ''}`}>
          <Icon size={19} /><span>{t(label)}</span>
        </NavLink>
      ))}
    </>
  )
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <NavLink to="/" className="brand"><span className="brand-mark" /><span>InputA</span></NavLink>
        <nav className="side-nav" aria-label="Primary">{navigation}</nav>
        <div className="sidebar-bottom">
          <NavLink to="/settings" className={({ isActive }) => `nav-item${isActive ? ' active' : ''}`}>
            <Settings size={19} /><span>{t('navSettings')}</span>
          </NavLink>
          <div className="account-card">
            <div className="avatar">{profile?.displayName.slice(0, 1).toUpperCase() || 'A'}</div>
            <div><strong>{offline ? 'Offline library' : profile?.displayName || profile?.username}</strong><span>{offline ? 'On this device' : 'LingQ'}</span></div>
            <button className="icon-button" onClick={signOut} aria-label={offline ? 'Exit offline mode' : t('signOut')} title={offline ? 'Exit offline mode' : t('signOut')}><LogOut size={17} /></button>
          </div>
        </div>
      </aside>
      <div className="workspace">
        <header className="topbar">
          <NavLink to="/" className="brand mobile-brand"><span className="brand-mark" /><span>InputA</span></NavLink>
          {languages.length > 1 ? (
            <select className="language-select" value={language ?? ''} onChange={(event) => selectLanguage(event.target.value)} aria-label={t('language')}>
              {languages.map((item) => <option key={item.code} value={item.code}>{item.name}</option>)}
            </select>
          ) : <span className="language-label"><BookOpen size={16} />{languages[0]?.name ?? language}</span>}
          <NavLink className="icon-button mobile-settings" to="/settings" aria-label={t('navSettings')} title={t('navSettings')}><Settings size={19} /></NavLink>
        </header>
        <main className="page-content"><Outlet key={language} /></main>
      </div>
      <nav className="bottom-nav" aria-label="Primary">{navigation}</nav>
    </div>
  )
}
