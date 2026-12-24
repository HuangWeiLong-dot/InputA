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
    plugins: [react(), lingqProxy()],
    server: { host: '127.0.0.1' },
  }
})
