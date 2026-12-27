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
  const status = error instanceof ApiError ? error.status : undefined

  // При коде 401 уже открывается страница входа, сообщение только мелькнуло бы.
  if (status === 401) {
    return <Loading />
  }
  if (status === 403) {
    return (
      <Refusal
        title="Доступ запрещен (403)"
        text="У вас нет прав для просмотра этой страницы. Если вы считаете, что это ошибка, обратитесь к администратору."
        image="/images/access-denied.svg"
      />
    )
  }
  if (status === 404) {
    return <Refusal title="Страница не найдена (404)" text="Возможно, запись удалена или в адресе ошибка." />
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

function Refusal({ title, text, image }: { title: string; text: string; image?: string }) {
  return (
    <div className="text-center py-5">
      <title>{title}</title>
      {image && <img src={image} alt="" width="300" className="mb-4" />}
      <h1 className="display-5 fw-bold">{title}</h1>
      <p className="lead text-muted mb-4">{text}</p>
      <a href="/" className="btn btn-primary btn-lg px-4">
        <i className="ei ei-house-door" /> На главную
      </a>
    </div>
  )
}
