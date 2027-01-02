import en from './en.json'

function t(key: keyof typeof en, values?: Record<string, string | number>) {
  let text: string = en[key] ?? key
  if (values) {
    for (const [name, value] of Object.entries(values)) {
      text = text.replaceAll(`{${name}}`, String(value))
    }
  }
  return text
}

export function useI18n() {
  return { t, language: 'en' as const }
}
