import type { LearningLanguage } from './api/types'

// 身份固定到当前文档，避免切换时尚未结束的写入落入另一套数据库。
const base = import.meta.env.BASE_URL
export const offline =
  typeof location !== 'undefined' &&
  (base === '/'
    ? /^\/offline(?:\/|$)/.test(location.pathname)
    : new URLSearchParams(location.search).has('offline'))
export const offlineUrl = base === '/' ? '/offline/' : base + '?offline=1#/'
export const loginUrl = base === '/' ? '/login' : base + '#/login'
const names = new Intl.DisplayNames(['en'], { type: 'language' })
export const offlineLanguages: LearningLanguage[] =
  'en es fr de it pt ru ja zh yue ko ar hi nl sv pl tr uk vi th id fi da no cs el he hu ro fa bn ca tl ms lo km my'
    .split(' ')
    .map((code) => ({
      code,
      name: names.of(code) ?? code,
      knownWords: null,
      lingqCount: null,
      wordsRead: null,
      level: null,
      isActive: false,
    }))
    .sort((a, b) => a.name.localeCompare(b.name))
export function localLanguage() {
  const saved = localStorage.getItem('inputa.offline.language')
  return offlineLanguages.find((item) => item.code === saved)?.code ?? 'en'
}
