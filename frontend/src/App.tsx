import { Route, Routes } from 'react-router'
import { useSession } from './api/client'
import { Header } from './layout/Header'
import { LoadError, Loading } from './layout/LoadState'
import { SubjectsPage } from './subjects/SubjectsPage'

/** Адреса страниц перечислены ещё в FrontendController (lms-app) и vite.config.ts. */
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
            <Route path="/subjects" element={<SubjectsPage role={session.data.role} />} />
          </Routes>
        </div>
      </main>
    </>
  )
}
