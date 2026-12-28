import type { ReactNode } from 'react'
import { Button, Spinner } from 'react-bootstrap'
import type { Draft, Submission } from '../api/client'
import { formatScore } from '../format'

const STATUSES: Record<Draft['requirements'][number]['status'], { title: string; color: string }> = {
  MET: { title: 'Выполнено', color: 'bg-success' },
  PARTIAL: { title: 'Частично', color: 'bg-warning text-dark' },
  NOT_MET: { title: 'Не выполнено', color: 'bg-danger' },
  NOT_VISIBLE: { title: 'Не видно в тексте', color: 'bg-secondary' },
}

const SEVERITIES: Record<Draft['remarks'][number]['severity'], string> = {
  ERROR: 'Ошибка',
  DEFECT: 'Недочёт',
  STYLE: 'Стиль',
}

const DECISIONS = {
  ACCEPTED: 'Оценка поставлена по черновику.',
  EDITED: 'Оценка поставлена по черновику с правками.',
  REJECTED: 'Черновик отклонён.',
}

interface Props {
  draft: NonNullable<Submission['draft']>
  maxScore: number
  graded: boolean
  busy: boolean
  take: () => void
  reject: () => void
  prepare: () => void
}

/** Черновик проверки. Всё, что в нём есть, написала модель, поэтому решает преподаватель. */
export function DraftView({ draft, maxScore, graded, busy, take, reject, prepare }: Props) {
  const again = !graded && (
    <Button size="sm" variant="outline-secondary" disabled={busy} onClick={prepare}>
      Подготовить заново
    </Button>
  )
  if (draft.content === null) {
    return (
      <section className="border rounded p-3 mb-3" aria-label="Черновик проверки">
        {draft.status === 'WAITING' ? (
          <p className="mb-0">
            <Spinner size="sm" aria-hidden="true" className="me-2" />
            Черновик готовится. Обычно это занимает несколько минут на работу, оценить её можно и без него.
          </p>
        ) : (
          <p>Черновик не получился.</p>
        )}
        {draft.problem && <p className="text-muted small mt-2">{draft.problem}</p>}
        {draft.status === 'FAILED' && again}
      </section>
    )
  }
  const { content, decision } = draft
  const body = (
    <>
      <p>{content.summary}</p>
      {content.alerts.length > 0 && (
        <div className="alert alert-warning">
          <h4 className="h6 fw-bold">Обратите внимание</h4>
          <ul className="mb-0">
            {content.alerts.map((alert, index) => (
              <li key={index}>
                {alert.kind}
                {alert.quote && <Quote text={alert.quote} />}
              </li>
            ))}
          </ul>
        </div>
      )}
      {content.unreadFiles.length > 0 && (
        <p className="alert alert-secondary">Модель не видела файлы: {content.unreadFiles.join(', ')}.</p>
      )}

      <Block title="Требования">
        <ul className="list-group">
          {content.requirements.map((check) => (
            <li key={check.id} className="list-group-item">
              <span className={`badge ${STATUSES[check.status].color} me-2`}>{STATUSES[check.status].title}</span>
              {check.text}
              {check.comment && <div className="text-muted small mt-1">{check.comment}</div>}
              {check.evidence && <Quote text={check.evidence} />}
            </li>
          ))}
        </ul>
      </Block>
      {content.remarks.length > 0 && (
        <Block title="Замечания">
          <ul className="list-group">
            {content.remarks.map((remark, index) => (
              <li key={index} className="list-group-item">
                <span className="fw-bold">{SEVERITIES[remark.severity]}</span>
                {remark.place && <span className="text-muted"> · {remark.place}</span>}
                <div>{remark.description}</div>
                <div className="text-muted small">{remark.consequence}</div>
                <Quote text={remark.quote} />
              </li>
            ))}
          </ul>
        </Block>
      )}
      <TextList title="Проверьте сами" items={content.toCheck} />
      <TextList title="Вопросы для защиты" items={content.questions} />
      <p className="text-muted small">
        Модель {content.origin.model}, правила версии {content.origin.rulesVersion}, {content.origin.seconds} с.
      </p>
    </>
  )
  const suggestion =
    draft.score === null
      ? 'Балл не предложен: большую часть требований по тексту не проверить.'
      : `Предлагаемый балл: ${formatScore(draft.score)} из ${maxScore}.`

  return (
    <section className="border rounded p-3 mb-3" aria-label="Черновик проверки">
      <h3 className="h6 fw-bold">Черновик проверки</h3>
      {decision !== null && <p className="mb-2">{DECISIONS[decision]}</p>}
      <p className="fw-bold mb-2">{suggestion}</p>
      {decision === null && !graded ? (
        body
      ) : (
        <details className="mb-2">
          <summary>Показать черновик</summary>
          <div className="mt-2">{body}</div>
        </details>
      )}
      {!graded && (
        <div className="d-flex flex-wrap gap-2">
          {decision !== 'REJECTED' && (
            <>
              <Button size="sm" disabled={busy} onClick={take}>
                Перенести в оценку
              </Button>
              <Button size="sm" variant="outline-danger" disabled={busy} onClick={reject}>
                Отклонить
              </Button>
            </>
          )}
          {again}
        </div>
      )}
    </section>
  )
}

function Block({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="mb-3">
      <h4 className="h6 fw-bold">{title}</h4>
      {children}
    </div>
  )
}

function TextList({ title, items }: { title: string; items: string[] }) {
  return (
    items.length > 0 && (
      <Block title={title}>
        <ul className="mb-0">
          {items.map((item, index) => (
            <li key={index}>{item}</li>
          ))}
        </ul>
      </Block>
    )
  )
}

/** Цитата из работы: переносы и отступы кода сохраняются. */
function Quote({ text }: { text: string }) {
  return (
    <pre className="bg-light border rounded small p-2 mt-1 mb-0" style={{ whiteSpace: 'pre-wrap' }}>
      {text}
    </pre>
  )
}
