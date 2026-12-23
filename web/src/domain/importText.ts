const maxBytes = 4 * 1024 * 1024
export const maxCharacters = 400_000

export class ImportError extends Error {
  readonly key: 'importBadUrl' | 'importFormat' | 'importLarge' | 'importEmpty' | 'importBlocked'

  constructor(key: ImportError['key']) {
    super(key)
    this.key = key
  }
}

function extract(raw: string, html: boolean, title: string) {
  let body = raw
  if (html) {
    // 在惰性模板中只取纯文本，不挂载外部节点，也不加载图片或执行脚本。
    const template = document.createElement('template')
    template.innerHTML = raw
    const doc = template.content
    title = doc.querySelector('title')?.textContent?.trim() || doc.querySelector('h1')?.textContent?.trim() || title
    doc.querySelectorAll('script, style, title, noscript, iframe, nav, footer, aside, svg, form, [hidden]').forEach(el => el.remove())
    const article = doc.querySelector('article') ?? doc.querySelector('main') ?? doc
    article.querySelectorAll('p, li, div, section, h1, h2, h3, h4, h5, h6, blockquote, tr').forEach(el => {
      el.before('\n\n')
      el.after('\n\n')
    })
    article.querySelectorAll('br').forEach(el => el.replaceWith('\n'))
    body = (article.textContent ?? '').replace(/\n[ \t]*\n(?:\s*\n)*/g, '\n\n')
  }
  body = body.trim()
  if (!body) throw new ImportError('importEmpty')
  if (body.length > maxCharacters) throw new ImportError('importLarge')
  return { title, body }
}

export async function readSource(source: File | string, signal: AbortSignal) {
  if (typeof source !== 'string') {
    if (!/\.(txt|md|markdown|html?)$/i.test(source.name)) throw new ImportError('importFormat')
    if (source.size > maxBytes) throw new ImportError('importLarge')
    return extract(await source.text(), /\.html?$/i.test(source.name), source.name.replace(/\.[^.]+$/, ''))
  }
  const url = URL.canParse(source) && new URL(source)
  if (!url || url.protocol !== 'https:' || url.username || url.password) throw new ImportError('importBadUrl')
  const response = await fetch(url, {
    credentials: 'omit', referrerPolicy: 'no-referrer', redirect: 'error',
    signal: AbortSignal.any([signal, AbortSignal.timeout(15000)]),
  })
  const type = response.headers.get('content-type')?.split(';')[0].trim().toLowerCase()
  if (!response.ok || !response.body || !type || !['text/html', 'text/plain', 'text/markdown'].includes(type)) {
    throw new ImportError('importBlocked')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let bytes = 0
  let raw = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    bytes += value.byteLength
    if (bytes > maxBytes) {
      void reader.cancel()
      throw new ImportError('importLarge')
    }
    raw += decoder.decode(value, { stream: true })
  }
  return extract(raw + decoder.decode(), type === 'text/html', url.hostname)
}
