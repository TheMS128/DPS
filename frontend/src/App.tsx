import { Route, Routes } from 'react-router'
import { useSession } from './api/client'
import { CoursePage } from './course/CoursePage'
import { Header } from './layout/Header'
import { LoadError, Loading } from './layout/LoadState'
import { LabPage } from './lab/LabPage'
import { PAGES } from './pages'
import { ReviewPage } from './review/ReviewPage'
import { SubjectsPage } from './subjects/SubjectsPage'
import { AttemptPage } from './testing/AttemptPage'
import { ResultPage } from './testing/ResultPage'
import { TestPage } from './testing/TestPage'

export function App() {
  const session = useSession()

  if (session.isPending) {
    return <Loading />
  }
  if (session.isError) {
    return <LoadError error={session.error} retry={() => void session.refetch()} />
  }
  return (
    <>
      <Header session={session.data} />
      <main className="flex-grow-1">
        <div className="container h-100">
          <Routes>
            <Route path={PAGES.subjects} element={<SubjectsPage role={session.data.role} />} />
            <Route path={PAGES.course} element={<CoursePage />} />
            <Route path={PAGES.lab} element={<LabPage csrf={session.data.csrf} />} />
            <Route path={PAGES.labReview} element={<ReviewPage csrf={session.data.csrf} />} />
            <Route path={PAGES.test} element={<TestPage csrf={session.data.csrf} />} />
            <Route path={PAGES.attempt} element={<AttemptPage csrf={session.data.csrf} />} />
            <Route path={PAGES.testResult} element={<ResultPage />} />
          </Routes>
        </div>
      </main>
    </>
  )
}
