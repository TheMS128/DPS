import { Alert, Button, Spinner } from 'react-bootstrap'
import { ApiError } from '../api/client'

export function Loading() {
  return (
    <div className="text-center py-5">
      <Spinner role="status" variant="primary">
        <span className="visually-hidden">Загрузка…</span>
      </Spinner>
    </div>
  )
}

export function LoadError({ error, retry }: { error: Error; retry: () => void }) {
  // При коде 401 уже открывается страница входа, сообщение только мелькнуло бы.
  if (error instanceof ApiError && error.status === 401) {
    return <Loading />
  }
  return (
    <Alert variant="danger" className="m-4 d-flex justify-content-between align-items-center">
      Не удалось загрузить данные. Проверьте соединение и попробуйте ещё раз.
      <Button variant="outline-danger" onClick={retry}>
        Повторить
      </Button>
    </Alert>
  )
}
