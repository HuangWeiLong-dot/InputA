import { offlineUrl } from '../../offline'
import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import './showcase.css'

const chapters = [
  ['InputA', 'Learn a language through the stories you love.'],
  ['Read in context.', 'Open a lesson or bring your own text.'],
  ['To stay a little longer.', 'The last rays of sunlight linger on the mountains.'],
  ['Words in context.', 'See how a single word fits into a sentence.'],
  ['Make it yours.', 'Save a word and revisit it in review.'],
  ['InputA', 'Ready for the first page?'],
]

export function Showcase() {
  const host = useRef<HTMLElement>(null)
  const [fallback, setFallback] = useState(false)
  useEffect(() => {
    const root = host.current!
    let active = true
    let dispose: (() => void) | undefined
    import('./scene')
      .then(({ mount }) => {
        if (active) dispose = mount(root)
      })
      .catch(() => {
        if (active) setFallback(true)
      })
    return () => {
      active = false
      dispose?.()
      window.scrollTo(0, 0)
    }
  }, [])
  return (
    <main className={fallback ? 'showcase static-tour' : 'showcase'} ref={host}>
      <div className="stage">
        <canvas aria-hidden="true" />
        <header>
          <button type="button" aria-label="Back to the beginning" onClick={() => window.scrollTo(0, 0)}>
            <span className="brand-mark" />
          </button>
          <nav><a href={offlineUrl}>Read offline</a><Link to="/login">Sign in</Link></nav>
        </header>
        {chapters.map(([title, description], index) => (
          <section
            key={description}
            className={['intro', 'opposite', 'middle', 'middle', 'opposite', 'intro'][index]}
          >
            {index === 0 ? <h1>{title}</h1> : <h2>{title}</h2>}
            <p>{description}</p>
            {index === 5 && (
              <Link className="button primary" to="/login">
                Start reading
              </Link>
            )}
          </section>
        ))}
        <footer>Scroll to explore</footer>
      </div>
    </main>
  )
}
