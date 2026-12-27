import { Button } from 'react-bootstrap'
import { useNavigate, useSearchParams } from 'react-router'
import { ApiError, useStartAttempt, useTest, type Session, type Test } from '../api/client'
import { formatDateTime, formatScore } from '../format'
import { AppLink } from '../layout/AppLink'
import { LoadError, Loading } from '../layout/LoadState'
import { attemptPath, coursePath, testResultPath } from '../pages'

type Csrf = Session['csrf']

export function TestPage({ csrf }: { csrf: Csrf }) {
  const [params] = useSearchParams()
  const query = useTest(Number(params.get('testId')))

  if (query.isPending) {
    return <Loading />
  }
  if (query.isError) {
    return <LoadError error={query.error} retry={() => void query.refetch()} />
  }
  const test = query.data
  return (
    <div className="container py-4" style={{ maxWidth: 860 }}>
      <title>{test.title}</title>
      <AppLink href={coursePath(test.subjectId)} className="text-decoration-none text-muted">
        <i className="ei ei-arrow-left" /> {test.subjectTitle}
      </AppLink>
      <h1 className="h2 fw-bold mt-2 mb-3">
        {test.title} {test.hidden && <span className="badge bg-secondary fs-6 align-middle">Скрыто</span>}
      </h1>

      <div className="d-flex flex-wrap column-gap-4 text-muted mb-4">
        <span>{test.timeLimitMinutes ? `Время: ${test.timeLimitMinutes} мин` : 'Без лимита времени'}</span>
        <span>
          Попыток использовано: {test.attemptsUsed}
          {test.maxAttempts !== null && ` из ${test.maxAttempts}`}
        </span>
        <span>{test.deadline ? `Срок: ${formatDateTime(test.deadline)}` : 'Без срока сдачи'}</span>
      </div>

      <Start key={test.id} test={test} csrf={csrf} />
      {test.results.length > 0 && <Results results={test.results} />}
    </div>
  )
}

function Start({ test, csrf }: { test: Test; csrf: Csrf }) {
  const navigate = useNavigate()
  const start = useStartAttempt(test.id, csrf)

  if (test.hasActiveAttempt) {
    return (
      <>
        <p>У вас есть незавершённая попытка, сохранённые ответы на месте.</p>
        <AppLink href={attemptPath(test.id)} className="btn btn-warning btn-lg">
          Продолжить тест
        </AppLink>
      </>
    )
  }
  if (!test.canTake) {
    return <p className="text-muted">Начать тест нельзя: попытки исчерпаны или срок сдачи истёк.</p>
  }
  return (
    <>
      {test.timeLimitMinutes && <p className="text-muted">Отсчёт времени начнётся сразу после нажатия кнопки.</p>}
      {start.error && (
        <p className="text-danger" role="alert">
          {explain(start.error)}
        </p>
      )}
      <Button
        size="lg"
        disabled={start.isPending}
        onClick={() => start.mutate(undefined, { onSuccess: () => void navigate(attemptPath(test.id)) })}
      >
        Начать тест
      </Button>
    </>
  )
}

function Results({ results }: { results: Test['results'] }) {
  return (
    <section className="border-top mt-4 pt-4">
      <h2 className="h5 fw-bold">Ваши результаты</h2>
      <ul className="list-group">
        {results.map((result) => (
          <li key={result.id} className="list-group-item d-flex justify-content-between">
            <AppLink href={testResultPath(result.id)}>{formatDateTime(result.finishedAt)}</AppLink>
            <b>{formatScore(result.score)} б.</b>
          </li>
        ))}
      </ul>
    </section>
  )
}

function explain(error: Error) {
  if (error instanceof ApiError) {
    if (error.detail) {
      return error.detail
    }
    if (error.status === 401) {
      return 'Сеанс закончился. Войдите снова.'
    }
    if (error.status === 403) {
      return 'Тест больше недоступен.'
    }
  }
  return 'Не удалось начать тест. Проверьте соединение и попробуйте ещё раз.'
}
