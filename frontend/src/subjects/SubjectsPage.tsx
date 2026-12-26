import type { Session } from '../api/client'
import { useSubjects } from '../api/client'
import { LoadError, Loading } from '../layout/LoadState'
import { SubjectCardView } from './SubjectCardView'

const HEADINGS: Record<Session['role'], { title: string; icon: string }> = {
  ROLE_STUDENT: { title: 'Моё обучение', icon: 'ei-mortarboard-fill text-primary' },
  ROLE_TEACHER: { title: 'Мои предметы', icon: 'ei-briefcase-fill text-success' },
  ROLE_ADMIN: { title: 'Все предметы', icon: 'ei-grid-fill text-secondary' },
  ROLE_DEANERY: { title: 'Предметы', icon: 'ei-grid-fill text-secondary' },
}

export function SubjectsPage({ role }: { role: Session['role'] }) {
  const subjects = useSubjects()
  const heading = HEADINGS[role]

  return (
    <div className="container py-4">
      <title>{heading.title}</title>
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h1 className="fw-bold">
          <i className={`ei ${heading.icon}`} /> {heading.title}
        </h1>
        {role === 'ROLE_ADMIN' && (
          <a href="/admin/subject/create" className="btn btn-primary">
            <i className="ei ei-plus-lg" /> Новый предмет
          </a>
        )}
      </div>

      {subjects.isPending && <Loading />}
      {subjects.isError && <LoadError error={subjects.error} retry={() => void subjects.refetch()} />}
      {subjects.data?.length === 0 && (
        <div className="text-center py-5 text-muted">
          <img src="/images/empty-courses.svg" alt="" width="280" />
          <p className="mt-3">Список пуст.</p>
        </div>
      )}
      {!!subjects.data?.length && (
        <div className="row row-cols-1 row-cols-md-2 row-cols-lg-3 g-4">
          {subjects.data.map((subject) => (
            <div key={subject.id} className="col">
              <SubjectCardView subject={subject} manages={role === 'ROLE_ADMIN' || role === 'ROLE_TEACHER'} />
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
