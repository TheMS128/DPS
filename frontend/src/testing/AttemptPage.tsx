import { useEffect, useState } from 'react'
import { Button, Modal, Spinner } from 'react-bootstrap'
import { Navigate, useNavigate, useSearchParams } from 'react-router'
import { ApiError, saveAnswers, useAttempt, useSubmitAttempt, type Answer, type Attempt, type Session } from '../api/client'
import { LoadError, Loading } from '../layout/LoadState'
import { testPath, testResultPath } from '../pages'
import { initialAnswer, isAnswered } from './answers'
import { createAutosave, type SaveStatus } from './autosave'
import { QuestionField } from './QuestionField'
import { Timer } from './Timer'

type Csrf = Session['csrf']

const PING_INTERVAL = 5 * 60 * 1000

export function AttemptPage({ csrf }: { csrf: Csrf }) {
  const [params] = useSearchParams()
  const testId = Number(params.get('testId'))
  const query = useAttempt(testId)

  if (query.isPending) {
    return <Loading />
  }
  if (query.isError) {
    // Попытка не начата или уже завершена.
    return query.error instanceof ApiError && query.error.status === 409 ? (
      <Navigate to={testPath(testId)} replace />
    ) : (
      <LoadError error={query.error} retry={() => void query.refetch()} />
    )
  }
  return <AttemptForm key={query.data.id} attempt={query.data} csrf={csrf} />
}

function AttemptForm({ attempt, csrf }: { attempt: Attempt; csrf: Csrf }) {
  const navigate = useNavigate()
  const [answers, setAnswers] = useState(() => attempt.questions.map(initialAnswer))
  const [status, setStatus] = useState<SaveStatus>({ text: 'Ответы сохраняются автоматически' })
  const [autosave] = useState(() =>
    createAutosave((changed, leaving) => saveAnswers(attempt.id, changed, csrf, leaving), setStatus),
  )
  const [confirming, setConfirming] = useState(false)
  const [timeOver, setTimeOver] = useState(false)
  const submit = useSubmitAttempt(attempt, csrf)
  const limited = attempt.secondsLeft !== null

  useEffect(() => {
    const onHide = () => {
      if (document.visibilityState === 'hidden') {
        autosave.leave()
      }
    }
    document.addEventListener('visibilitychange', onHide)
    window.addEventListener('pagehide', autosave.leave)
    return () => {
      document.removeEventListener('visibilitychange', onHide)
      window.removeEventListener('pagehide', autosave.leave)
      autosave.leave()
    }
  }, [autosave])

  useEffect(() => {
    // Без лимита времени сеанс продлевался бы бесконечно.
    if (limited) {
      const interval = setInterval(autosave.ping, PING_INTERVAL)
      return () => clearInterval(interval)
    }
  }, [autosave, limited])

  function change(index: number, answer: Answer) {
    setAnswers((current) => current.with(index, answer))
    autosave.change(answer)
  }

  function finish() {
    setConfirming(false)
    if (submit.isPending) {
      return
    }
    autosave.pause()
    submit.mutate(answers, {
      onSuccess: (result) => void navigate(testResultPath(result.id), { replace: true }),
      onError: autosave.resume,
    })
  }

  const unanswered = attempt.questions.flatMap((question, index) =>
    isAnswered(question, answers[index]!) ? [] : [index + 1],
  )
  return (
    <div className="container py-4" style={{ maxWidth: 860 }}>
      <title>{attempt.title}</title>
      <div className="d-flex justify-content-between align-items-center mb-4 py-3 border-bottom sticky-top bg-light">
        <h1 className="h2 fw-bold mb-0">{attempt.title}</h1>
        {attempt.secondsLeft !== null && (
          <Timer
            secondsLeft={attempt.secondsLeft}
            onEnd={() => {
              setTimeOver(true)
              finish()
            }}
          />
        )}
      </div>

      <fieldset disabled={timeOver || submit.isPending}>
        {attempt.questions.map((question, index) => (
          <QuestionField
            key={question.answerId}
            number={index + 1}
            question={question}
            answer={answers[index]!}
            onChange={(answer) => change(index, answer)}
          />
        ))}
      </fieldset>

      <div className="border-top pt-4 pb-5">
        {timeOver && !submit.error && <p role="status">Время вышло, ответы отправляются на проверку.</p>}
        {submit.isPaused && <p className="text-danger">Нет связи. Тест отправится, когда она появится, не закрывайте страницу.</p>}
        {submit.error && (
          <p className="text-danger" role="alert">
            {explain(submit.error)}
          </p>
        )}
        <Button size="lg" disabled={submit.isPending} onClick={() => (timeOver ? finish() : setConfirming(true))}>
          {submit.isPending && <Spinner size="sm" aria-hidden="true" className="me-2" />}
          Завершить тест
        </Button>
      </div>

      <div
        role="status"
        className={`position-fixed bottom-0 end-0 m-3 px-3 py-2 rounded shadow-sm small bg-white border ${
          status.problem ? 'text-danger border-danger' : 'text-muted'
        }`}
      >
        {status.text}
      </div>

      {/* Не confirm(): он остановил бы таймер и сохранение. */}
      <Modal show={confirming} onHide={() => setConfirming(false)} centered aria-labelledby="finish-title">
        <Modal.Header closeButton closeLabel="Закрыть">
          <Modal.Title id="finish-title" className="h5 fw-bold">
            Завершить тест?
          </Modal.Title>
        </Modal.Header>
        <Modal.Body>
          {unanswered.length > 0 && <p>Нет полного ответа на вопросы: {unanswered.join(', ')}.</p>}
          Изменить ответы будет нельзя.
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setConfirming(false)}>
            Вернуться к вопросам
          </Button>
          <Button onClick={finish}>Завершить</Button>
        </Modal.Footer>
      </Modal>
    </div>
  )
}

function explain(error: Error) {
  if (error instanceof ApiError && (error.status === 401 || error.status === 403)) {
    return 'Сеанс завершён, тест не отправлен. Войдите снова и откройте тест: сохранённые ответы останутся.'
  }
  return 'Не удалось отправить тест. Проверьте соединение и попробуйте ещё раз.'
}
