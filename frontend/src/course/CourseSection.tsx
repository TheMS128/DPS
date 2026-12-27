import type { ReactNode } from 'react'
import type { Course } from '../api/client'
import { formatDate, formatDateTime, formatScore } from '../format'
import { AppLink } from '../layout/AppLink'
import { labPath } from '../pages'

type Section = Course['sections'][number]
type Item = Section['items'][number]
type Lab = NonNullable<Item['lab']>

export function CourseSection({ section }: { section: Section }) {
  return (
    <details className="card shadow-sm mb-3" open>
      <summary className="card-header fs-5 fw-bold py-3">
        {section.title} {section.hidden && <span className="badge bg-secondary fs-6 align-middle ms-2">Скрыт</span>}
      </summary>
      <ul className="list-group list-group-flush">
        {section.items.length === 0 && <li className="list-group-item text-muted">В разделе пока ничего нет.</li>}
        {section.items.map((item) => (
          <li key={item.id} className="list-group-item py-3">
            <CourseItem item={item} />
          </li>
        ))}
      </ul>
    </details>
  )
}

function CourseItem({ item }: { item: Item }) {
  const { lecture, test, lab } = item

  if (lecture) {
    return (
      <>
        <ItemTitle item={item} icon="ei-file-earmark-text text-primary">
          <span className="fw-bold">{item.title}</span>
        </ItemTitle>
        {lecture.dateAdded && <small className="text-muted ms-2">{formatDate(lecture.dateAdded)}</small>}
        <ul className="list-unstyled ms-4 mb-0">
          {lecture.files.map((file) => (
            <li key={file.id} className="mt-1">
              <a href={`/subjects/download-lecture?id=${lecture.id}&fileId=${file.id}`}>{file.name}</a>
            </li>
          ))}
        </ul>
      </>
    )
  }
  if (test) {
    return (
      <>
        <ItemTitle item={item} icon="ei-check2-circle text-danger">
          <AppLink className="fw-bold" href={`/subjects/start-test?testId=${test.id}`}>
            {item.title}
          </AppLink>
        </ItemTitle>
        <Details
          parts={[
            test.mandatory ? 'Обязательный' : 'Дополнительный',
            test.timeLimitMinutes === null ? 'без лимита времени' : `${test.timeLimitMinutes} мин`,
            test.maxAttempts === null ? 'попытки не ограничены' : `попыток: ${test.maxAttempts}`,
            test.deadline && `срок: ${formatDateTime(test.deadline)}`,
          ]}
        />
      </>
    )
  }
  if (lab) {
    return (
      <div className="d-flex flex-wrap align-items-center gap-2">
        <div className="me-auto">
          <ItemTitle item={item} icon="ei-beaker text-info">
            <AppLink className="fw-bold" href={labPath(lab.id)}>
              {item.title}
            </AppLink>
          </ItemTitle>
          <Details
            parts={[
              lab.mandatory ? 'Обязательная' : 'Дополнительная',
              `до ${lab.maxScore} б.`,
              lab.deadline && `срок: ${formatDateTime(lab.deadline)}`,
            ]}
          />
        </div>
        <LabState lab={lab} />
      </div>
    )
  }
  return null
}

function ItemTitle({ item, icon, children }: { item: Item; icon: string; children: ReactNode }) {
  return (
    <>
      <i className={`ei ${icon} me-1`} /> {children}{' '}
      {item.hidden && <span className="badge bg-secondary ms-1">Скрыто</span>}
    </>
  )
}

function Details({ parts }: { parts: (string | null)[] }) {
  return <div className="small text-muted ms-4">{parts.filter(Boolean).join(' · ')}</div>
}

/** У преподавателя своего решения нет, поэтому состояние не показывается. */
function LabState({ lab }: { lab: Lab }) {
  switch (lab.state) {
    case 'NOT_SUBMITTED':
      return <span className="badge bg-secondary">Не сдано</span>
    case 'ON_REVIEW':
      return (
        <span className="badge bg-primary">
          На проверке{lab.score !== null && `, пока ${formatScore(lab.score)} из ${lab.maxScore}`}
        </span>
      )
    case 'GRADED':
      return (
        <span className="badge bg-success">
          {formatScore(lab.score ?? 0)} из {lab.maxScore}
        </span>
      )
    default:
      return null
  }
}
