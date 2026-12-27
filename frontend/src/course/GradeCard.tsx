import type { Course } from '../api/client'
import { formatScore } from '../format'

type Grade = NonNullable<Course['grade']>

export function GradeCard({ grade }: { grade: Grade }) {
  const color = grade.finalGrade ? 'success' : 'primary'
  return (
    <section
      className={`card shadow-sm mb-4 bg-${color} bg-opacity-10 border-0 border-start border-${color} border-5`}
      aria-labelledby="grade-title"
    >
      <div className="card-body d-flex flex-column flex-md-row align-items-md-center justify-content-between p-4">
        <div className="mb-3 mb-md-0 me-md-4">
          <h2 id="grade-title" className={`h4 fw-bold mb-2 text-${color}`}>
            <i className={`ei ${grade.finalGrade ? 'ei-trophy-fill' : 'ei-bar-chart-fill'}`} /> Ваша успеваемость
          </h2>
          <Works grade={grade} />
        </div>
        <div className="text-md-end flex-shrink-0">
          <div className="fs-5 text-muted mb-1">
            {grade.finalGrade ? 'Итоговый балл:' : 'Текущий балл:'}{' '}
            <span className="fw-bold text-dark fs-2">{formatScore(grade.score)}</span> <span className="fs-4">/ 100</span>
          </div>
          {grade.finalGrade && (
            <div className={`badge fs-5 p-2 px-3 shadow-sm mt-1 ${gradeColor(grade.finalGrade)}`}>Итог: {grade.finalGrade}</div>
          )}
        </div>
      </div>
    </section>
  )
}

function Works({ grade }: { grade: Grade }) {
  if (grade.missingWorks.length > 0) {
    return (
      <p className="text-muted mb-0 small">
        <i className="ei ei-info-circle" /> Для итоговой оценки нужны все обязательные работы: лабораторные с оценкой и
        пройденные тесты. Осталось: {grade.missingWorks.join(', ')}
      </p>
    )
  }
  return (
    <p className="text-success fw-bold mb-0 small">
      <i className="ei ei-check-circle-fill" />{' '}
      {grade.finalGrade ? 'Итоговая оценка утверждена.' : 'Все обязательные работы выполнены.'}
    </p>
  )
}

/** Оценка хранится текстом (GradeScale): «5 (Отлично)», «Зачтено». */
function gradeColor(text: string) {
  if (text.startsWith('5') || text === 'Зачтено') {
    return 'bg-success'
  }
  if (text.startsWith('4')) {
    return 'bg-info text-dark'
  }
  return text.startsWith('3') ? 'bg-warning text-dark' : 'bg-danger'
}
