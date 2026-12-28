import { useState, type SubmitEvent } from 'react'
import { Button } from 'react-bootstrap'
import { useReviewAction, type LabReview, type Session, type Submission } from '../api/client'
import { formatDateTime, formatScore } from '../format'
import { DraftView } from './DraftView'
import { explain } from './explain'

type Version = Submission['versions'][number]

interface Props {
  submission: Submission
  lab: LabReview
  csrf: Session['csrf']
}

/** Решение студента: файлы, черновик проверки и форма оценки последней версии. */
export function SubmissionReview({ submission, lab, csrf }: Props) {
  const [latest, ...previous] = submission.versions
  if (!latest) {
    return null
  }
  return (
    <>
      <VersionInfo version={latest} />
      {previous.length > 0 && (
        <details className="small mb-3">
          <summary>Прежние версии</summary>
          {previous.map((version) => (
            <div key={version.id} className="border-top pt-2 mt-2">
              <VersionInfo version={version} />
              {version.score !== null && <p className="text-success fw-bold mb-1">Оценка {formatScore(version.score)}</p>}
              {version.teacherComment && (
                <p className="text-muted fst-italic" style={{ whiteSpace: 'pre-line' }}>
                  {version.teacherComment}
                </p>
              )}
            </div>
          ))}
        </details>
      )}
      <GradeSection submission={submission} version={latest} lab={lab} csrf={csrf} />
    </>
  )
}

function VersionInfo({ version }: { version: Version }) {
  return (
    <>
      <p className="mb-1">
        <span className="fw-bold">Версия {version.number}</span>{' '}
        <span className="text-muted">от {formatDateTime(version.submissionTime)}</span>
        {version.late && <span className="badge bg-warning text-dark ms-2">После срока</span>}
      </p>
      <ul className="list-unstyled mb-3">
        {version.files.length === 0 && <li className="text-muted">Файлы не сохранились.</li>}
        {version.files.map((file) => (
          <li key={file.id}>
            <a href={`/labs/submission-file?fileId=${file.id}`}>
              <i className="ei ei-paperclip" /> {file.name}
            </a>
          </li>
        ))}
      </ul>
    </>
  )
}

function GradeSection({ submission, version, lab, csrf }: Props & { version: Version }) {
  const { draft } = submission
  const [score, setScore] = useState(version.score === null ? '' : String(version.score))
  const [comment, setComment] = useState(version.teacherComment ?? '')
  const [fromDraft, setFromDraft] = useState(false)
  const action = useReviewAction(lab.id, csrf)

  function takeDraft() {
    setScore(draft?.score == null ? '' : String(draft.score))
    setComment(draft?.comment ?? '')
    setFromDraft(true)
  }

  function submit(event: SubmitEvent) {
    event.preventDefault()
    action.mutate({
      kind: 'grade',
      versionId: version.id,
      grade: { score: Number(score), comment: comment.trim() || null, fromDraft },
    })
  }

  return (
    <>
      {draft && (
        <DraftView
          draft={draft}
          maxScore={lab.maxScore}
          graded={version.score !== null}
          busy={action.isPending}
          take={takeDraft}
          reject={() => {
            setFromDraft(false)
            action.mutate({ kind: 'reject', versionId: version.id })
          }}
          prepare={() => {
            setFromDraft(false)
            action.mutate({ kind: 'prepare', versionId: version.id })
          }}
        />
      )}
      <form onSubmit={submit} className="border-top pt-3" aria-label={`Оценка: ${submission.studentName}`}>
        <div className="mb-2">
          <label className="form-label fw-bold" htmlFor={`score-${version.id}`}>
            Балл, максимум {lab.maxScore}
          </label>
          <input
            id={`score-${version.id}`}
            type="number"
            className="form-control"
            style={{ maxWidth: 160 }}
            min={0}
            max={lab.maxScore}
            step="0.1"
            required
            value={score}
            onChange={(event) => setScore(event.target.value)}
          />
        </div>
        <div className="mb-3">
          <label className="form-label fw-bold" htmlFor={`comment-${version.id}`}>
            Комментарий для студента
          </label>
          <textarea
            id={`comment-${version.id}`}
            className="form-control"
            rows={comment.includes('\n') ? 8 : 2}
            value={comment}
            onChange={(event) => setComment(event.target.value)}
          />
        </div>
        {action.error && (
          <p className="text-danger" role="alert">
            {explain(action.error)}
          </p>
        )}
        {action.isSuccess && action.variables.kind === 'grade' && (
          <p className="text-success" role="status">
            Оценка сохранена.
          </p>
        )}
        <Button type="submit" disabled={action.isPending}>
          {version.score === null ? 'Поставить оценку' : 'Изменить оценку'}
        </Button>
      </form>
    </>
  )
}
