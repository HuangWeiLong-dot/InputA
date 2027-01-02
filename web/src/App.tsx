import { offline } from './offline'
import { Showcase } from './features/showcase/Showcase'
import { Link, Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from './app/AuthContext'
import { AppShell } from './app/AppShell'
import { LoadingState } from './components/Feedback'
import { LoginPage } from './features/auth/LoginPage'
import { ImportPage } from './features/import/ImportPage'
import { HomePage } from './features/home/HomePage'
import { ExplorePage } from './features/explore/ExplorePage'
import { LessonPage } from './features/lesson/LessonPage'
import { CoursePage } from './features/course/CoursePage'
import { ReaderPage } from './features/reader/ReaderPage'
import { VocabularyPage } from './features/vocabulary/VocabularyPage'
import { ReviewPage } from './features/review/ReviewPage'
import { SettingsPage } from './features/settings/SettingsPage'
import { StatsPage } from './features/stats/StatsPage'
import { LessonsPage } from './features/lessons/LessonsPage'
import { useI18n } from './i18n/useI18n'

function ProtectedRoute() {
  const { token, language, accountLoading } = useAuth()
  const location = useLocation()
  if (offline && (/^\/(explore|course)(\/|$)/.test(location.pathname)
    || (/^\/(reader|lesson)\//.test(location.pathname) && !/^\/(reader|lesson)\/-[1-9]\d*\/?$/.test(location.pathname)))) {
    return <Navigate to="/lessons" replace />
  }
  if (!offline && !token && location.pathname === '/') return <Showcase />
  if (!offline && !token) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  if (accountLoading || !language) return <LoadingState />
  return <Outlet />
}

function NotFoundPage() {
  const { t } = useI18n()
  return <div className="state-state"><h1>{t('notFound')}</h1><Link className="button primary" to="/">{t('goHome')}</Link></div>
}

export function App() {
  return (
    <Routes>
      <Route path="/login" element={offline ? <Navigate to="/" replace /> : <LoginPage /> } />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppShell />}>
          <Route path="/import" element={<ImportPage />} />
          <Route index element={<HomePage />} />
          <Route path="/explore" element={<ExplorePage />} />
          <Route path="/lessons" element={<LessonsPage />} />
          <Route path="/lesson/:id" element={<LessonPage />} />
          <Route path="/course/:id" element={<CoursePage />} />
          <Route path="/vocabulary" element={<VocabularyPage />} />
          <Route path="/review" element={<ReviewPage />} />
          <Route path="/stats" element={<StatsPage />} />
          <Route path="/settings" element={<SettingsPage />} />
        </Route>
        <Route path="/reader/:id" element={<ReaderPage />} />
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}
