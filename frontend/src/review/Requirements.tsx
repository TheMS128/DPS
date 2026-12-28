import { useState, type SubmitEvent } from 'react'
import { Button } from 'react-bootstrap'
import { useReviewAction, type LabReview, type Requirement, type Session } from '../api/client'
import { explain } from './explain'

const WEIGHTS = { 1: 'обычное', 2: 'важное', 3: 'ключевое' }

/** Список требований, по которым готовятся черновики. Пока он пуст, черновиков нет. */
export function Requirements({ lab, csrf }: { lab: LabReview; csrf: Session['csrf'] }) {
  const [edited, setEdited] = useState<Requirement[]>()
  const save = useReviewAction(lab.id, csrf)

  function submit(event: SubmitEvent) {
    event.preventDefault()
    save.mutate({ kind: 'requirements', requirements: edited ?? [] }, { onSuccess: () => setEdited(undefined) })
  }

  return (
    <section className="border rounded p-3 mb-4" aria-label="Требования к работе">
      <h2 className="h5 fw-bold">Требования к работе</h2>
      <p className="text-muted small">
        По ним локальная модель готовит черновик проверки каждой сданной работы. Оценку ставите вы. Чем конкретнее
        требование, тем точнее черновик: «выводит саму подпоследовательность», а не «работает правильно».
      </p>
      {edited === undefined ? (
        <>
          {lab.requirements.length === 0 ? (
            <p>Требования не заданы, поэтому черновики не готовятся.</p>
          ) : (
            <ol className="mb-3">
              {lab.requirements.map((requirement, index) => (
                <li key={index}>
                  {requirement.text} <span className="text-muted small">({weightName(requirement.weight)})</span>
                </li>
              ))}
            </ol>
          )}
          <Button
            variant="outline-primary"
            size="sm"
            onClick={() => setEdited(lab.requirements.length > 0 ? lab.requirements : [{ text: '', weight: 2 }])}
          >
            {lab.requirements.length > 0 ? 'Изменить требования' : 'Задать требования'}
          </Button>
        </>
      ) : (
        <form onSubmit={submit}>
          {edited.map((requirement, index) => {
            const change = (part: Partial<Requirement>) =>
              setEdited(edited.map((other, i) => (i === index ? { ...other, ...part } : other)))
            return (
              <div key={index} className="d-flex flex-wrap flex-sm-nowrap gap-2 mb-2">
                <input
                  className="form-control form-control-sm"
                  aria-label={`Требование ${index + 1}`}
                  required
                  maxLength={1000}
                  value={requirement.text}
                  onChange={(event) => change({ text: event.target.value })}
                />
                <select
                  className="form-select form-select-sm w-auto"
                  aria-label={`Важность требования ${index + 1}`}
                  value={requirement.weight}
                  onChange={(event) => change({ weight: Number(event.target.value) })}
                >
                  {Object.entries(WEIGHTS).map(([weight, name]) => (
                    <option key={weight} value={weight}>
                      {name}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  className="btn-close align-self-center"
                  aria-label={`Убрать требование ${index + 1}`}
                  onClick={() => setEdited(edited.filter((_, i) => i !== index))}
                />
              </div>
            )
          })}
          <p className="form-text">
            {edited.length === 0
              ? 'Без требований черновики работ без оценки будут удалены.'
              : 'После сохранения черновики работ без оценки подготовятся заново.'}
          </p>
          {save.error && (
            <p className="text-danger" role="alert">
              {explain(save.error)}
            </p>
          )}
          <div className="d-flex flex-wrap gap-2">
            <Button size="sm" variant="outline-primary" onClick={() => setEdited([...edited, { text: '', weight: 2 }])}>
              Добавить требование
            </Button>
            <Button size="sm" type="submit" disabled={save.isPending}>
              Сохранить
            </Button>
            <Button size="sm" variant="link" onClick={() => setEdited(undefined)}>
              Отмена
            </Button>
          </div>
        </form>
      )}
    </section>
  )
}

const weightName = (weight: number) => WEIGHTS[weight as keyof typeof WEIGHTS]
