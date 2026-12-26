import type { SubjectCard } from '../api/client'

const SUBJECT_TYPES: Record<SubjectCard['subjectType'], string> = {
  STANDARD: 'Стандартная',
  COURSE_PROJECT: 'Курсовой проект',
  PRACTICE: 'Практика',
  DIPLOMA: 'ВКР/Диплом',
}

const ASSESSMENT_TYPES: Record<SubjectCard['assessmentType'], string> = {
  CREDIT: 'Зачет',
  DIFF_CREDIT: 'Диф. зачет',
  EXAM: 'Экзамен',
}

/** @param manages пользователь ведёт предмет, а не учится на нём */
export function SubjectCardView({ subject, manages }: { subject: SubjectCard; manages: boolean }) {
  return (
    <div className="card h-100 shadow-sm subject-card">
      <div className="card-header bg-white border-0 pt-3">
        <div className="d-flex justify-content-between align-items-start">
          <h2 className="h5 card-title fw-bold text-dark mb-0 text-truncate" title={subject.title}>
            {subject.title}
          </h2>
          {manages && <Status published={subject.published} />}
        </div>
        <div className="mt-2">
          <span className="badge bg-light text-dark border me-1 fw-normal">{SUBJECT_TYPES[subject.subjectType]}</span>
          <span className="badge bg-light text-dark border fw-normal">{ASSESSMENT_TYPES[subject.assessmentType]}</span>
        </div>
      </div>

      <div className="card-body d-flex flex-column">
        <p className="card-text text-muted small clamp-text">{subject.description ?? 'Нет описания'}</p>
        <div className="d-flex justify-content-between align-items-center mt-auto pt-3 border-top small text-muted">
          <Count icon="ei-file-earmark-text" title="Лекции" value={subject.lectureCount} />
          <Count icon="ei-check-circle" title="Тесты" value={subject.testCount} />
          {subject.groupCount !== null && <Count icon="ei-people" title="Группы" value={subject.groupCount} />}
        </div>
      </div>

      <div className="card-footer bg-white border-top-0 pb-3 d-grid">
        {manages ? (
          <a href={`/course-content?subjectId=${subject.id}`} className="btn btn-primary">
            <i className="ei ei-gear-fill" /> Управление
          </a>
        ) : (
          <a href={`/subjects/details/${subject.id}`} className="btn btn-outline-primary">
            Открыть курс
          </a>
        )}
      </div>
    </div>
  )
}

function Status({ published }: { published: boolean }) {
  const title = published ? 'Опубликован' : 'Черновик'
  return (
    <i
      className={`ei ei-circle-fill small ms-2 flex-shrink-0 ${published ? 'text-success' : 'text-warning'}`}
      role="img"
      aria-label={title}
      title={title}
    />
  )
}

function Count({ icon, title, value }: { icon: string; title: string; value: number }) {
  return (
    <span title={title}>
      <i className={`ei ${icon}`} role="img" aria-label={title} /> {value}
    </span>
  )
}
