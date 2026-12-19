import type { WordRecord } from '../api/types'

/** 本地日期键（YYYY-MM-DD）；不要用 ISO 字符串的 UTC 日期，否则跨时区会差一天。 */
function dayKey(date: Date): string {
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export interface WordActivity {
  /** 今天有状态变更的词数。 */
  today: number
  /** 连续多少天有状态变更；今天还没动过时从昨天开始算。 */
  streak: number
  /** 最近一次词状态变更的本地日期，没有记录时为 null。 */
  lastActive: string | null
}

/**
 * 每日进度与连续天数只从本机词状态推导：`WordRecord.updatedAt` 是唯一可信的
 * 活动时间，LingQ 不提供这类数据，也不写回。
 */
export function wordActivity(words: WordRecord[], now = new Date()): WordActivity {
  const days = new Set<string>()
  let today = 0
  const todayKey = dayKey(now)
  for (const word of words) {
    const date = new Date(word.updatedAt)
    if (Number.isNaN(date.getTime())) continue
    const key = dayKey(date)
    days.add(key)
    if (key === todayKey) today += 1
  }

  const cursor = new Date(now)
  if (!days.has(todayKey)) cursor.setDate(cursor.getDate() - 1)
  let streak = 0
  while (days.has(dayKey(cursor))) {
    streak += 1
    cursor.setDate(cursor.getDate() - 1)
  }

  const sorted = [...days].sort()
  return {
    today,
    streak,
    lastActive: sorted.length > 0 ? sorted[sorted.length - 1] : null,
  }
}

/** 0–1 的完成比例，用于进度条；目标非法时返回 0。 */
export function goalProgress(today: number, goal: number): number {
  if (!Number.isFinite(goal) || goal <= 0) return 0
  return Math.min(1, Math.max(0, today / goal))
}
