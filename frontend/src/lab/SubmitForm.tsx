import { useRef, useState, type SubmitEvent } from 'react'
import { Button, Spinner } from 'react-bootstrap'
import { ApiError, useSubmitLab, type Lab, type Session } from '../api/client'

/** Файлы можно добавлять по частям и убирать до отправки. Окончательно их проверяет сервер. */
export function SubmitForm({ lab, csrf }: { lab: Lab; csrf: Session['csrf'] }) {
  const [files, setFiles] = useState<File[]>([])
  const [problem, setProblem] = useState<string>()
  const input = useRef<HTMLInputElement>(null)
  const submit = useSubmitLab(lab.id, csrf)
  const resubmission = lab.versions.length > 0

  function add(selected: File[]) {
    const allowed = lab.accept.split(',')
    const suits = (file: File) => allowed.some((extension) => file.name.toLowerCase().endsWith(extension))
    const rejected = selected.filter((file) => !suits(file)).map((file) => file.name)
    setFiles([...files, ...selected.filter(suits)])
    setProblem(
      rejected.length > 0
        ? `Не добавлены, такой тип не принимается: ${rejected.join(', ')}. Если файл нужен, приложите его в архиве.`
        : undefined,
    )
    submit.reset()
  }

  function send(event: SubmitEvent) {
    event.preventDefault()
    if (files.length === 0) {
      setProblem('Добавьте хотя бы один файл.')
      return
    }
    setProblem(undefined)
    submit.mutate(files, { onSuccess: () => setFiles([]) })
  }

  const error = problem ?? (submit.error ? explain(submit.error) : undefined)
  return (
    <form onSubmit={send}>
      <input
        ref={input}
        type="file"
        multiple
        hidden
        accept={lab.accept}
        aria-label="Файлы решения"
        onChange={(event) => {
          add([...(event.target.files ?? [])])
          // Иначе повторный выбор того же файла не вызвал бы событие.
          event.target.value = ''
        }}
      />
      {files.length > 0 && (
        <ul className="list-group mb-3" aria-label="Файлы к отправке">
          {files.map((file, index) => (
            <li key={index} className="list-group-item d-flex justify-content-between align-items-center">
              <span className="text-truncate me-2">{file.name}</span>
              <button
                type="button"
                className="btn-close"
                aria-label={`Убрать файл ${file.name}`}
                disabled={submit.isPending}
                onClick={() => setFiles(files.filter((other) => other !== file))}
              />
            </li>
          ))}
        </ul>
      )}
      {error && (
        <p className="text-danger mb-2" role="alert">
          {error}
        </p>
      )}
      {submit.isSuccess && (
        <p className="text-success mb-2" role="status">
          Решение отправлено.
        </p>
      )}

      <div className="form-text">
        Принимаются документы, презентации, таблицы, изображения, архивы и файлы с кодом.
        {resubmission && ' Отправка создаст новую версию, прежние сохранятся.'}
        {lab.score !== null && ' Прежняя оценка действует, пока преподаватель не проверит новую версию.'}
      </div>
      <div className="d-flex flex-wrap gap-2 mt-2">
        <Button variant="outline-primary" disabled={submit.isPending} onClick={() => input.current?.click()}>
          <i className="ei ei-plus-lg" /> Добавить файлы
        </Button>
        <Button type="submit" disabled={submit.isPending}>
          {submit.isPending && <Spinner size="sm" aria-hidden="true" className="me-2" />}
          {resubmission ? 'Отправить новую версию' : 'Отправить решение'}
        </Button>
      </div>
    </form>
  )
}

function explain(error: Error) {
  if (error instanceof ApiError) {
    if (error.detail) {
      return error.detail
    }
    if (error.status === 401) {
      return 'Сеанс закончился. Войдите снова и повторите отправку.'
    }
    if (error.status === 403) {
      return 'Работа больше недоступна для сдачи.'
    }
    if (error.status === 413) {
      return 'Файлы слишком большие.'
    }
  }
  return 'Не удалось отправить решение. Проверьте соединение и попробуйте ещё раз.'
}
