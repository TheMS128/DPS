import { useParams } from 'react-router'
import { useCourse } from '../api/client'
import { ASSESSMENT_TYPES, SUBJECT_TYPES } from '../labels'
import { AppLink } from '../layout/AppLink'
import { LoadError, Loading } from '../layout/LoadState'
import { PAGES } from '../pages'
import { CourseSection } from './CourseSection'
import { GradeCard } from './GradeCard'

export function CoursePage() {
  const { id } = useParams()
  const course = useCourse(Number(id))

  if (course.isPending) {
    return <Loading />
  }
  if (course.isError) {
    return <LoadError error={course.error} retry={() => void course.refetch()} />
  }
  const { title, description, subjectType, assessmentType, grade, sections } = course.data
  return (
    <div className="container py-4">
      <title>{title}</title>
      <div className="mb-3">
        <AppLink href={PAGES.subjects} className="text-decoration-none text-muted">
          <i className="ei ei-arrow-left" /> Назад к списку курсов
        </AppLink>
      </div>

      <div className="mb-4">
        <h1 className="fw-bold display-6">
          {title}{' '}
          <span className="badge bg-secondary bg-opacity-10 text-secondary border border-secondary fs-6 align-middle ms-2">
            {SUBJECT_TYPES[subjectType]}
          </span>{' '}
          <span className="badge bg-primary bg-opacity-10 text-primary border border-primary fs-6 align-middle ms-2">
            {ASSESSMENT_TYPES[assessmentType]}
          </span>
        </h1>
        {description && <p className="text-muted lead fs-6">{description}</p>}
      </div>

      {grade && <GradeCard grade={grade} />}
      {sections.length === 0 && <p className="text-muted">В курсе пока нет материалов.</p>}
      {sections.map((section) => (
        <CourseSection key={section.id} section={section} />
      ))}
    </div>
  )
}
