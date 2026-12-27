import { ApiError, type Answer } from '../api/client'

const SAVE_DELAY = 1500
const RETRY_DELAY = 5000

export interface SaveStatus {
  text: string
  problem?: boolean
}

export type Autosave = ReturnType<typeof createAutosave>

/**
 * Сохраняет ответы на сервере по ходу теста. Отправляются только изменённые вопросы:
 * вторая вкладка с тем же тестом не затрёт ответы, которые в ней не трогали.
 */
export function createAutosave(
  send: (answers: Answer[], leaving: boolean) => Promise<unknown>,
  report: (status: SaveStatus) => void,
) {
  const latest = new Map<number, Answer>()
  const changed = new Set<number>()
  let timer: ReturnType<typeof setTimeout> | undefined
  let saving = false
  let stopped = false

  function schedule(delay: number) {
    if (timer === undefined && !saving && !stopped && changed.size > 0) {
      timer = setTimeout(() => void save(false), delay)
    }
  }

  async function save(leaving: boolean) {
    clearTimeout(timer)
    timer = undefined
    if (changed.size === 0 || stopped || (saving && !leaving)) {
      return
    }
    const ids = [...changed]
    changed.clear()
    saving = true
    let delay = SAVE_DELAY
    try {
      await send(
        ids.flatMap((id) => latest.get(id) ?? []),
        leaving,
      )
      const time = new Date().toLocaleTimeString('ru', { hour: '2-digit', minute: '2-digit' })
      tell({ text: `Ответы сохранены в ${time}` })
    } catch (error) {
      const refusal = explainRefusal(error)
      if (refusal) {
        tell({ text: refusal, problem: true })
        stopped = true
      } else {
        ids.forEach((id) => changed.add(id))
        delay = RETRY_DELAY
        tell({ text: 'Нет связи с сервером, последние ответы не сохранены. Пробуем ещё раз.', problem: true })
      }
    }
    saving = false
    schedule(delay)
  }

  function tell(status: SaveStatus) {
    if (!stopped) {
      report(status)
    }
  }

  return {
    change(answer: Answer) {
      latest.set(answer.answerId, answer)
      changed.add(answer.answerId)
      schedule(SAVE_DELAY)
    },
    /** Страницу закрывают или сворачивают: ждать паузы уже нельзя. */
    leave() {
      void save(true)
    },
    /** Пустой запрос продлевает сеанс, пока студент думает. Сбой не страшен: о нём скажет следующее сохранение. */
    ping() {
      if (!stopped) {
        send([], false).catch(() => {})
      }
    },
    /** Ответы уходят вместе с завершением теста, отдельно их сохранять больше не нужно. */
    pause() {
      clearTimeout(timer)
      timer = undefined
      stopped = true
    },
    /** Завершить не удалось: ответы снова сохраняются. */
    resume() {
      stopped = false
      schedule(SAVE_DELAY)
    },
  }
}

/** Объясняет отказ, при котором повторять бесполезно. */
function explainRefusal(error: unknown) {
  if (error instanceof ApiError) {
    if (error.status === 409) {
      return 'Попытка уже завершена, новые ответы не принимаются.'
    }
    // После нового входа у страницы останется старый CSRF-токен.
    if (error.status === 401 || error.status === 403) {
      return 'Сеанс завершён, последние ответы не сохранены. Скопируйте их, войдите снова и откройте тест.'
    }
  }
  return undefined
}
