import { Component, type ErrorInfo, type ReactNode } from 'react'

interface Props {
  children: ReactNode
}

interface State {
  error: Error | null
}

/**
 * 没有边界时，任意渲染错误都会让整棵树卸载，页面变成纯黑。
 * 这里把错误显示出来，至少能知道坏在哪。
 */
export class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null }

  static getDerivedStateFromError(error: Error): State {
    return { error }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('InputA crashed while rendering', error, info.componentStack)
  }

  render() {
    const { error } = this.state
    if (!error) return this.props.children
    return (
      <div className="state-state" style={{ padding: '2rem', color: '#e9eaee', fontFamily: 'system-ui, sans-serif' }}>
        <h1 style={{ marginBottom: '.5rem' }}>Something went wrong</h1>
        <p style={{ color: '#9aa0b0', marginBottom: '.75rem' }}>The interface crashed while rendering. Details:</p>
        <pre style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word', color: '#ff9a9a', fontSize: '.8rem' }}>
          {error.name}: {error.message}
        </pre>
        <button className="button primary" style={{ marginTop: '1rem' }} onClick={() => window.location.reload()}>
          Reload
        </button>
      </div>
    )
  }
}
