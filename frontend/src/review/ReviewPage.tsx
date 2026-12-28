import { Accordion } from 'react-bootstrap'
import { useParams } from 'react-router'
import { useLabReview, type LabReview, type Session, type Submission } from '../api/client'
import { formatScore } from '../format'
import { AppLink } from '../layout/AppLink'
import { LoadError, Loading } from '../layout/LoadState'
import { coursePath } from '../pages'
import { Requirements } from './Requirements'
import { SubmissionReview } from './SubmissionReview'

/** Проверка лабораторной: требования для черновиков и решения студентов. */
export function ReviewPage({ csrf }: { csrf: Session['csrf'] }) {
  const query = useLabReview(Number(useParams().id))

  if (query.isPending) {
    return <Loading />
  }
  // Сбой фонового обновления не должен убирать страницу с начатой оценкой.
  if (query.data === undefined) {
    return <LoadError error={query.error} retry={() => void query.refetch()} />
  }
  const lab = query.data
  return (
    <div className="container py-4" style={{ maxWidth: 960 }}>
      <title>{`Проверка: ${lab.title}`}</title>
      <AppLink href={coursePath(lab.subjectId)} className="text-decoration-none text-muted">
        <i className="ei ei-arrow-left" /> {lab.subjectTitle}
      </AppLink>
      <h1 className="h2 fw-bold mt-2 mb-4">{lab.title}: сданные работы</h1>

      <Requirements key={lab.id} lab={lab} csrf={csrf} />

      {lab.submissions.length === 0 ? (
        <p className="text-muted">Пока никто не сдал работу.</p>
      ) : (
        <Accordion>
          {lab.submissions.map((submission) => (
            <Accordion.Item key={submission.id} eventKey={String(submission.id)}>
              <Accordion.Header as="h2">
                <SubmissionTitle submission={submission} lab={lab} />
              </Accordion.Header>
              <Accordion.Body>
                {/* Новая версия — новая форма: начатая оценка относилась к прежним файлам. */}
                <SubmissionReview key={submission.versions[0]?.id} submission={submission} lab={lab} csrf={csrf} />
              </Accordion.Body>
            </Accordion.Item>
          ))}
        </Accordion>
      )}
    </div>
  )
}

function SubmissionTitle({ submission, lab }: { submission: Submission; lab: LabReview }) {
  const [latest, ...previous] = submission.versions
  const graded = latest !== undefined && latest.score !== null
  return (
    <span className="d-flex flex-wrap align-items-center gap-2 flex-grow-1 me-3">
      <span className="fw-bold">{submission.studentName}</span>
      <span className="text-muted small">{submission.groupName ?? 'Без группы'}</span>
      <span className="ms-auto d-flex flex-wrap gap-1">
        {latest?.late && <span className="badge bg-warning text-dark">После срока</span>}
        {!graded && previous.some((version) => version.score !== null) && (
          <span className="badge bg-danger">Изменена после оценки</span>
        )}
        {!graded && submission.draft?.status === 'READY' && <span className="badge bg-info text-dark">Черновик готов</span>}
        {graded ? (
          <span className="badge bg-success">
            {formatScore(latest.score!)} из {lab.maxScore}
          </span>
        ) : (
          <span className="badge bg-primary">Не проверена</span>
        )}
      </span>
    </span>
  )
}
