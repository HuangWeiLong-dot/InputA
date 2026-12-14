import { useEffect, useRef, useState, useSyncExternalStore } from 'react'

const REDUCED_MOTION_QUERY = '(prefers-reduced-motion: reduce)'

function subscribeReducedMotion(onChange: () => void) {
  const query = window.matchMedia(REDUCED_MOTION_QUERY)
  query.addEventListener('change', onChange)
  return () => query.removeEventListener('change', onChange)
}

function usePrefersReducedMotion() {
  return useSyncExternalStore(
    subscribeReducedMotion,
    () => window.matchMedia(REDUCED_MOTION_QUERY).matches,
    () => false,
  )
}

interface CountUpProps {
  value: number
  durationMs?: number
}

/**
 * 数字到达时从旧值过渡到新值；`prefers-reduced-motion` 时直接显示最终值。
 * CSS 的脉冲动画挂在 span 上，用 key 让每次变化都重新触发一次。
 */
export function CountUp({ value, durationMs = 600 }: CountUpProps) {
  const reduced = usePrefersReducedMotion()
  const animate = !reduced && durationMs > 0
  const [display, setDisplay] = useState(value)
  const previous = useRef(value)

  useEffect(() => {
    const from = previous.current
    previous.current = value
    if (!animate || from === value) return
    let frame = 0
    const start = performance.now()
    const tick = (now: number) => {
      const progress = Math.min(1, (now - start) / durationMs)
      const eased = 1 - Math.pow(1 - progress, 3)
      setDisplay(Math.round(from + (value - from) * eased))
      if (progress < 1) frame = requestAnimationFrame(tick)
    }
    frame = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frame)
  }, [value, durationMs, animate])

  return <span key={value} className="count-value">{animate ? display : value}</span>
}
