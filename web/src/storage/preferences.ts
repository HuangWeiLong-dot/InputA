import { offline } from '../offline'
import { z } from 'zod'

export const preferenceSchema = z.object({
  autoCreateLingq: z.boolean(),
  pronounceOnTap: z.boolean(),
  readerMode: z.enum(['page', 'sentence', 'scroll']),
  fontScale: z.number().min(0.85).max(1.35),
  /** 每日目标：当天统计页里「今日操作词数」的目标值。 */
  dailyGoal: z.number().int().min(5).max(200),
  /** 译文目标语言；空串表示跟随界面语言。 */
  translationLanguage: z.enum(['', 'zh', 'en', 'ja', 'ko']),
  /** 弹窗最后一行是否显示机器翻译。 */
  autoTranslate: z.boolean(),
})

export type Preferences = z.infer<typeof preferenceSchema>

export const defaultPreferences: Preferences = {
  autoCreateLingq: true,
  pronounceOnTap: false,
  readerMode: 'page',
  fontScale: 1,
  dailyGoal: 20,
  translationLanguage: '',
  autoTranslate: true,
}

/** 与 Android 的 effectiveTranslationLanguage() 一致：未选时跟随界面语言。 */
export function effectiveTranslationLanguage(preferences: Preferences): 'zh' | 'en' | 'ja' | 'ko' {
  if (preferences.translationLanguage) return preferences.translationLanguage
  return 'en'
}

const preferencesKey = offline ? 'inputa.offline.preferences' : 'inputa.preferences'

export function loadPreferences(): Preferences {
  try {
    const raw = localStorage.getItem(preferencesKey)
    if (!raw) return defaultPreferences
    const saved = JSON.parse(raw)
    // 英文界面迁移时保留原先跟随中文界面的翻译目标。
    if (saved?.appLanguage === 'zh' && !saved.translationLanguage) saved.translationLanguage = 'zh'
    const parsed = preferenceSchema.partial().safeParse(saved)
    return parsed.success ? { ...defaultPreferences, ...parsed.data } : defaultPreferences
  } catch {
    return defaultPreferences
  }
}

export function savePreferences(preferences: Preferences) {
  localStorage.setItem(preferencesKey, JSON.stringify(preferences))
}

export function loadLearningLanguage(): string | null {
  return localStorage.getItem('inputa.language')
}

export function saveLearningLanguage(language: string) {
  localStorage.setItem('inputa.language', language)
}
