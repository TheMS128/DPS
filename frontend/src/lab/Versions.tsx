import type { Lab } from '../api/client'
import { formatDateTime, formatScore } from '../format'

type Version = Lab['versions'][number]

/** Все отправки студента, начиная с последней. */
export function Versions({ lab }: { lab: Lab }) {
  const [latest] = lab.versions

  if (!latest) {
    return <p className="text-muted">Работа ещё не сдана.</p>
  }
  return (
    <>
      {latest.score === null && lab.score !== null && (
        <p>
          Пока действует прежняя оценка: {formatScore(lab.score)} из {lab.maxScore}.
        </p>
      )}
      <ol className="list-group mb-4" aria-label="Версии решения">
        {lab.versions.map((version) => (
          <li key={version.id} className="list-group-item py-3">
            <VersionView version={version} maxScore={lab.maxScore} latest={version === latest} />
          </li>
        ))}
      </ol>
    </>
  )
}

function VersionView({ version, maxScore, latest }: { version: Version; maxScore: number; latest: boolean }) {
  return (
    <>
      <div className="d-flex flex-wrap align-items-center gap-2">
        <span className="fw-bold">Версия {version.number}</span>
        <span className="text-muted small">{formatDateTime(version.submissionTime)}</span>
        {version.late && <span className="badge bg-warning text-dark">После срока</span>}
        <span className="ms-auto">
          <VersionState version={version} maxScore={maxScore} latest={latest} />
        </span>
      </div>
      {version.teacherComment && <p className="fst-italic mt-2 mb-0" style={{ whiteSpace: 'pre-line' }}>«{version.teacherComment}»</p>}
      <ul className="list-unstyled mt-2 mb-0">
        {version.files.length === 0 && <li className="text-muted small">Файлы не сохранились.</li>}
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

function VersionState({ version, maxScore, latest }: { version: Version; maxScore: number; latest: boolean }) {
  if (version.score !== null) {
    return (
      <span className="badge bg-success">
        {formatScore(version.score)} из {maxScore}
      </span>
    )
  }
  return latest ? (
    <span className="badge bg-primary">На проверке</span>
  ) : (
    <span className="badge bg-secondary">Заменена новой</span>
  )
}
