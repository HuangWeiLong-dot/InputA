import { Flame, TrendingUp } from 'lucide-react'
import { Link } from 'react-router-dom'
import { usePreferences } from '../../app/PreferencesContext'
import { useWords } from '../../app/useWords'
import { CountUp } from '../../components/CountUp'
import { LoadingState } from '../../components/Feedback'
import { goalProgress, wordActivity } from '../../domain/stats'
import { useI18n } from '../../i18n/useI18n'

export function StatsPage() {
  const { t } = useI18n()
  const { words, loading } = useWords()
  const { preferences } = usePreferences()

  const known = words.filter((word) => word.status === 0).length
  const learning = words.filter((word) => word.status >= 1).length
  const ignored = words.filter((word) => word.status === -1).length
  const activity = wordActivity(words)
  const progress = goalProgress(activity.today, preferences.dailyGoal)

  return (
    <div className="page-stack stats-page">
      <div className="page-heading">
        <div><span className="eyebrow">{t('localProgress')}</span><h1>{t('statsTitle')}</h1></div>
      </div>
      <p className="stat-source">{t('computedLocally')}</p>

      {loading ? <LoadingState /> : (
        <>
          <section>
            <div className="stat-grid">
              <Link className="stat-card" to="/vocabulary">
                <strong><CountUp value={known} /></strong><span>{t('knownWords')}</span>
              </Link>
              <Link className="stat-card accent" to="/review">
                <strong><CountUp value={learning} /></strong><span>{t('learningWords')}</span>
              </Link>
              <Link className="stat-card" to="/vocabulary?status=-1">
                <strong><CountUp value={ignored} /></strong><span>{t('ignoredWords')}</span>
              </Link>
            </div>
          </section>

          <section>
            <div className="section-heading"><h2>{t('dailyGoal')}</h2></div>
            <div className="goal-card">
              <div className="goal-header">
                <strong><CountUp value={activity.today} /> / {preferences.dailyGoal}</strong>
                <span>{t('todayWords')}</span>
              </div>
              <div
                className="goal-track"
                role="progressbar"
                aria-valuemin={0}
                aria-valuemax={preferences.dailyGoal}
                aria-valuenow={activity.today}
              >
                <span className="goal-fill" style={{ width: `${Math.round(progress * 100)}%` }} />
              </div>
              <div className="goal-meta">
                <span><Flame size={15} />{t('streakDays', { count: activity.streak })}</span>
                {activity.lastActive && (
                  <span><TrendingUp size={15} />{t('lastActive', { date: activity.lastActive })}</span>
                )}
              </div>
            </div>
          </section>
        </>
      )}
    </div>
  )
}
