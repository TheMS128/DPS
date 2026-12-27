import type { SubjectCard } from './api/client'

export const SUBJECT_TYPES: Record<SubjectCard['subjectType'], string> = {
  STANDARD: 'Стандартная',
  COURSE_PROJECT: 'Курсовой проект',
  PRACTICE: 'Практика',
  DIPLOMA: 'ВКР/Диплом',
}

export const ASSESSMENT_TYPES: Record<SubjectCard['assessmentType'], string> = {
  CREDIT: 'Зачет',
  DIFF_CREDIT: 'Диф. зачет',
  EXAM: 'Экзамен',
}
