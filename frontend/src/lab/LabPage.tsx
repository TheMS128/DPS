import { useSearchParams } from 'react-router'
import { useLab, type Session } from '../api/client'
import { formatDateTime } from '../format'
import { AppLink } from '../layout/AppLink'
import { LoadError, Loading } from '../layout/LoadState'
import { coursePath } from '../pages'
import { SubmitForm } from './SubmitForm'
import { Versions } from './Versions'

export function LabPage({ csrf }: { csrf: Session['csrf'] }) {
  const [params] = useSearchParams()
  const query = useLab(Number(params.get('id')))

  if (query.isPending) {
    return <Loading />
  }
  if (query.isError) {
    return <LoadError error={query.error} retry={() => void query.refetch()} />
  }
  const lab = query.data
  return (
    <div className="container py-4" style={{ maxWidth: 860 }}>
      <title>{lab.title}</title>
      <AppLink href={coursePath(lab.subjectId)} className="text-decoration-none text-muted">
        <i className="ei ei-arrow-left" /> {lab.subjectTitle}
      </AppLink>
      <h1 className="h2 fw-bold mt-2 mb-3">
        {lab.title} {lab.hidden && <span className="badge bg-secondary fs-6 align-middle">Скрыто</span>}
      </h1>

      <div className="d-flex flex-wrap column-gap-4 text-muted mb-4">
        <span>{lab.mandatory ? 'Обязательная' : 'Дополнительная'}</span>
        <span>Максимум: {lab.maxScore} б.</span>
        <span>{lab.deadline ? `Срок: ${formatDateTime(lab.deadline)}` : 'Без срока сдачи'}</span>
      </div>

      {lab.description && (
        <div className="mb-4" style={{ whiteSpace: 'pre-line' }}>
          {lab.description}
        </div>
      )}

      {lab.attachments.length > 0 && (
        <section className="mb-4">
          <h2 className="h5 fw-bold">Материалы</h2>
          <ul className="list-unstyled mb-0">
            {lab.attachments.map((file) => (
              <li key={file.id} className="mb-1">
                <a href={`/subjects/download-lab-attachment?id=${lab.id}&fileId=${file.id}`}>
                  <i className="ei ei-paperclip" /> {file.name}
                </a>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="border-top pt-4">
        <h2 className="h5 fw-bold">Ваше решение</h2>
        <Versions lab={lab} />
        {lab.canSubmit ? (
          <SubmitForm key={lab.id} lab={lab} csrf={csrf} />
        ) : (
          <p className="text-muted">Работа оценена, новую версию отправить нельзя.</p>
        )}
      </section>
    </div>
  )
}
