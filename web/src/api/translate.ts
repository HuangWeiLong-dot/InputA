/** 弹窗译文行：只发送单词和语言代码，不发送任意 URL；Pages 构建时经配置的代理源。 */
const proxyOrigin = import.meta.env.VITE_PROXY_ORIGIN ?? ''

export const TRANSLATION_TARGETS = ['zh', 'en', 'ja', 'ko'] as const
export type TranslationTarget = (typeof TRANSLATION_TARGETS)[number]

export async function translateWord(
  text: string,
  source: string,
  target: string,
): Promise<string | null> {
  try {
    const response = await fetch(`${proxyOrigin}/api/translate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ text, source, target }),
    })
    if (!response.ok) return null
    const data: unknown = await response.json()
    const translation = (data as { translation?: unknown } | null)?.translation
    if (typeof translation !== 'string') return null
    const trimmed = translation.trim()
    return trimmed || null
  } catch {
    return null
  }
}
