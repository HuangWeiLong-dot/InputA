import { Check, Flame, TrendingUp } from 'lucide-react'
import { Link } from 'react-router-dom'
import { usePreferences } from '../../app/PreferencesContext'
import { useWords } from '../../app/useWords'
import { CountUp } from '../../components/CountUp'
import { EmptyState, ErrorState } from '../../components/Feedback'
import { goalProgress, wordActivity } from '../../domain/stats'
import { useI18n } from '../../i18n/useI18n'

export function StatsPage() {
  const { t } = useI18n()
  const { words, loading, error, refetch } = useWords()
  const { preferences } = usePreferences()

  const known = words.filter((word) => word.status === 0).length
  const learning = words.filter((word) => word.status >= 1).length
  const ignored = words.filter((word) => word.status === -1).length
  const activity = wordActivity(words)
  const goal = preferences.dailyGoal
  const progress = goalProgress(activity.today, goal)
  const goalReached = activity.today >= goal
  const progressNow = Math.min(activity.today, goal)

  return (
    <div className="page-stack stats-page">
      <div className="page-heading">
        <div><span className="eyebrow">{t('localProgress')}</span><h1>{t('statsTitle')}</h1></div>
      </div>

      {loading ? <StatsSkeleton /> : error ? (
        <ErrorState message={t('statsLoadError')} onRetry={() => { void refetch() }} />
      ) : words.length === 0 ? (
        <EmptyState
          title={t('statsEmptyTitle')}
          body={t('statsEmptyBody')}
          action={<Link className="button primary" to="/explore">{t('statsEmptyAction')}</Link>}
        />
      ) : (
        <>
          <p className="stat-source">{t('computedLocally')}</p>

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
                <strong><CountUp value={activity.today} /> / {goal}</strong>
                <span>{t('todayWords')}</span>
              </div>
              <div
                className="goal-track"
                role="progressbar"
                aria-label={t('dailyGoal')}
                aria-valuemin={0}
                aria-valuemax={goal}
                aria-valuenow={progressNow}
                aria-valuetext={`${activity.today} / ${goal}`}
              >
                <span className="goal-fill" style={{ width: `${Math.round(progress * 100)}%` }} />
              </div>
              <div className="goal-meta">
                <span><Flame size={15} />{t('streakDays', { count: activity.streak })}</span>
                {activity.lastActive && (
                  <span><TrendingUp size={15} />{t('lastActive', { date: activity.lastActive })}</span>
                )}
                {goalReached && (
                  <span className="goal-reached"><Check size={15} />{t('goalReached')}</span>
                )}
              </div>
            </div>
          </section>
        </>
      )}
    </div>
  )
}

function StatsSkeleton() {
  const { t } = useI18n()
  return (
    <div className="stats-skeleton" role="status" aria-live="polite">
      <span className="visually-hidden">{t('loading')}</span>
      <div className="stat-grid" aria-hidden="true">
        {[0, 1, 2].map((index) => (
          <div className="stat-card stats-skeleton-card" key={index}>
            <span className="skeleton-line skeleton-number" />
            <span className="skeleton-line skeleton-label" />
          </div>
        ))}
      </div>
      <div className="goal-card stats-skeleton-goal" aria-hidden="true">
        <div className="goal-header">
          <span className="skeleton-line skeleton-fraction" />
          <span className="skeleton-line skeleton-caption" />
        </div>
        <span className="skeleton-line skeleton-track" />
        <span className="skeleton-line skeleton-meta" />
      </div>
    </div>
  )
}
