import { offline } from './offline'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, HashRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { App } from './App'
import { AuthProvider } from './app/AuthContext'
import { PreferencesProvider } from './app/PreferencesContext'
import { applyStoredCustomCss } from './storage/customCss'
import { ErrorBoundary } from './components/ErrorBoundary'
import './index.css'

// 在 React 挂载前应用用户样式，避免首帧闪默认主题。
applyStoredCustomCss()

const queryClient = new QueryClient({
  defaultOptions: {
    queries: { retry: 1, refetchOnWindowFocus: false, staleTime: offline ? 0 : 60_000, networkMode: offline ? 'always' : 'online' },
    mutations: { retry: 0 },
  },
})

const app = (
  <QueryClientProvider client={queryClient}>
    <PreferencesProvider>
      <AuthProvider>
        <App />
      </AuthProvider>
    </PreferencesProvider>
  </QueryClientProvider>
)

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ErrorBoundary>
      {import.meta.env.BASE_URL === '/' ? <BrowserRouter basename={offline ? '/offline' : '/'}>{app}</BrowserRouter> : <HashRouter>{app}</HashRouter>}
    </ErrorBoundary>
  </StrictMode>,
)

if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  void navigator.serviceWorker.register(import.meta.env.BASE_URL + 'offline-worker.js', {updateViaCache:'none'})
    .catch(() => console.warn('Offline reload unavailable.'))
}
