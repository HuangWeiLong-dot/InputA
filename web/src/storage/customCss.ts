const STORAGE_KEY = 'inputa.custom-css'
const STYLE_ATTRIBUTE = 'data-inputa-user-css'

/** 维护者确认的上限：64KB（按 UTF-8 字节计）。 */
export const MAX_CUSTOM_CSS_BYTES = 64 * 1024

export interface CustomCssState {
  css: string
  enabled: boolean
}

export type CustomCssError = 'tooLarge' | 'script' | 'importRule' | 'invalid'

let activeSheet: CSSStyleSheet | null = null

function readStored(): CustomCssState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return { css: '', enabled: false }
    const parsed = JSON.parse(raw) as Partial<CustomCssState>
    return {
      css: typeof parsed.css === 'string' ? parsed.css : '',
      enabled: parsed.enabled === true,
    }
  } catch {
    return { css: '', enabled: false }
  }
}

export function loadCustomCss(): CustomCssState {
  return readStored()
}

export function customCssBytes(css: string): number {
  return new TextEncoder().encode(css).length
}

const FORBIDDEN: Array<{ pattern: RegExp; error: CustomCssError }> = [
  { pattern: /<script\b/i, error: 'script' },
  { pattern: /<\/script/i, error: 'script' },
  { pattern: /javascript:/i, error: 'script' },
  { pattern: /expression\s*\(/i, error: 'script' },
  { pattern: /-moz-binding/i, error: 'script' },
  { pattern: /@import\b/i, error: 'importRule' },
]

/**
 * 只放行 CSS：拒绝脚本/表达式与 `@import`（后者能加载任意远端样式）。
 * 解析失败或解析出 0 条规则时也拒绝，避免把乱码写进主题层。
 */
export function validateCustomCss(css: string): CustomCssError | null {
  if (customCssBytes(css) > MAX_CUSTOM_CSS_BYTES) return 'tooLarge'
  for (const rule of FORBIDDEN) {
    if (rule.pattern.test(css)) return rule.error
  }
  if (!css.trim()) return null
  try {
    if (typeof CSSStyleSheet !== 'undefined' && 'replaceSync' in CSSStyleSheet.prototype) {
      const probe = new CSSStyleSheet()
      probe.replaceSync(css)
      if (probe.cssRules.length === 0) return 'invalid'
    } else {
      const probe = document.createElement('style')
      probe.textContent = css
      document.head.append(probe)
      const rules = probe.sheet?.cssRules.length ?? 0
      probe.remove()
      if (rules === 0) return 'invalid'
    }
  } catch {
    return 'invalid'
  }
  return null
}

function removeActive() {
  if (activeSheet) {
    document.adoptedStyleSheets = document.adoptedStyleSheets.filter((sheet) => sheet !== activeSheet)
    activeSheet = null
  }
  for (const node of document.querySelectorAll(`style[${STYLE_ATTRIBUTE}]`)) node.remove()
}

/** 用户层永远排在内置主题之后；支持时用 Constructable Stylesheet，否则注入 <style>。 */
export function applyCustomCss(css: string, enabled: boolean) {
  removeActive()
  const value = css.trim()
  if (!enabled || !value) return
  if (typeof CSSStyleSheet !== 'undefined'
    && 'replaceSync' in CSSStyleSheet.prototype
    && 'adoptedStyleSheets' in document) {
    try {
      const sheet = new CSSStyleSheet()
      sheet.replaceSync(value)
      activeSheet = sheet
      document.adoptedStyleSheets = [...document.adoptedStyleSheets, sheet]
      return
    } catch {
      // 回退到 <style> 注入。
    }
  }
  const style = document.createElement('style')
  style.setAttribute(STYLE_ATTRIBUTE, '')
  style.textContent = value
  document.head.append(style)
}

export function saveCustomCss(css: string, enabled: boolean): CustomCssError | null {
  // 关闭时只改开关，不校验内容——否则用户无法关掉一份写坏的样式。
  const error = enabled ? validateCustomCss(css) : null
  if (error) return error
  localStorage.setItem(STORAGE_KEY, JSON.stringify({ css, enabled }))
  applyCustomCss(css, enabled)
  return null
}

export function clearCustomCss() {
  localStorage.removeItem(STORAGE_KEY)
  applyCustomCss('', false)
}

/** 在 React 挂载前调用：首帧就带上用户主题，避免闪一下默认样式。 */
export function applyStoredCustomCss() {
  const { css, enabled } = readStored()
  if (enabled) applyCustomCss(css, true)
}
