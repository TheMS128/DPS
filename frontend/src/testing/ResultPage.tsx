import { useSearchParams } from 'react-router'
import { useResult } from '../api/client'
import { formatDateTime, formatScore } from '../format'
import { AppLink } from '../layout/AppLink'
import { LoadError, Loading } from '../layout/LoadState'
import { coursePath, testPath } from '../pages'

export function ResultPage() {
  const [params] = useSearchParams()
  const query = useResult(Number(params.get('attemptId')))

  if (query.isPending) {
    return <Loading />
  }
  if (query.isError) {
    return <LoadError error={query.error} retry={() => void query.refetch()} />
  }
  const result = query.data
  return (
    <div className="container py-5 text-center">
      <title>Результат теста</title>
      <h1 className="h2 fw-bold">Тест завершён</h1>
      <p className="text-muted fs-5">
        {result.testTitle}, {formatDateTime(result.finishedAt)}
      </p>
      <p className="text-muted mb-0">Ваш результат, баллов</p>
      <p className="display-1 fw-bold mb-5">{formatScore(result.score)}</p>
      <div className="d-flex flex-wrap justify-content-center gap-3">
        <AppLink href={coursePath(result.subjectId)} className="btn btn-primary">
          Вернуться к курсу
        </AppLink>
        <AppLink href={testPath(result.testId)} className="btn btn-outline-primary">
          Страница теста
        </AppLink>
      </div>
    </div>
  )
}
