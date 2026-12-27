import { useEffect, useEffectEvent, useState } from 'react'

const MINUTE = 60

/** Отсчитывает остаток, который прислал сервер: часы студента могут идти неверно. */
export function Timer({ secondsLeft, onEnd }: { secondsLeft: number; onEnd: () => void }) {
  const [end] = useState(() => Date.now() + secondsLeft * 1000)
  const [left, setLeft] = useState(secondsLeft)

  /** Возвращает false, когда время вышло. */
  const tick = useEffectEvent(() => {
    const rest = Math.max(0, Math.ceil((end - Date.now()) / 1000))
    setLeft(rest)
    if (rest === 0) {
      onEnd()
    }
    return rest > 0
  })

  useEffect(() => {
    const interval = setInterval(() => {
      if (!tick()) {
        clearInterval(interval)
      }
    }, 1000)
    return () => clearInterval(interval)
  }, [])

  return (
    <div className="text-end">
      <small className="text-muted">Осталось времени</small>
      <div
        role="timer"
        aria-label="Осталось времени"
        className={`fw-bold fs-4 font-monospace ${left < MINUTE ? 'text-danger timer-ending' : ''}`}
      >
        <i className="ei ei-stopwatch" /> {format(left)}
      </div>
    </div>
  )
}

function format(seconds: number) {
  const parts = [Math.floor(seconds / MINUTE) % MINUTE, seconds % MINUTE]
  const hours = Math.floor(seconds / MINUTE / MINUTE)
  return (hours > 0 ? [hours, ...parts] : parts).map((part) => String(part).padStart(2, '0')).join(':')
}
