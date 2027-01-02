import { readFileSync } from 'node:fs'
import { randomUUID } from 'node:crypto'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv, type Plugin } from 'vite'
import { createLingqProxy, createTranslationProxy } from './server/proxy.mjs'

function lingqProxy(): Plugin {
  return {
    name: 'inputa-lingq-proxy',
    configureServer(server) {
      server.middlewares.use(createLingqProxy())
      server.middlewares.use(createTranslationProxy())
    },
    configurePreviewServer(server) {
      server.middlewares.use(createLingqProxy())
      server.middlewares.use(createTranslationProxy())
    },
  }
}

export default defineConfig(({ mode }) => {
  const { VITE_PROXY_ORIGIN: proxyOrigin } = loadEnv(mode, process.cwd())
  if (proxyOrigin) {
    const url = new URL(proxyOrigin)
    if (url.protocol !== 'https:' || url.origin !== proxyOrigin) {
      throw new Error('VITE_PROXY_ORIGIN must be an HTTPS origin without credentials, path or trailing slash')
    }
  }
  return {
    plugins: [react(), lingqProxy(), {
      name: 'inputa-offline-shell',
      apply: 'build',
      generateBundle(_, bundle) {
        const files = ['index.html', 'favicon.svg', ...Object.keys(bundle).filter(name => name.startsWith('assets/'))]
        const source = readFileSync(new URL('./server/offline-worker.js', import.meta.url), 'utf8')
          .replace('__FILES__', JSON.stringify(files)).replace('__BUILD__', randomUUID())
        this.emitFile({ type: 'asset', fileName: 'offline-worker.js', source })
      },
    }],
    server: { host: '127.0.0.1' },
  }
})
