import { useState } from 'react'
import { Container, Modal, Nav, Navbar, NavDropdown } from 'react-bootstrap'
import { useMatch, useSearchParams } from 'react-router'
import { useLab, useLabReview, useResult, useTest, type Session } from '../api/client'
import { PAGES } from '../pages'
import { buildMenu, type OpenItem } from './menu'
import { MenuEntry, PostItem } from './MenuEntry'

export function Header({ session }: { session: Session }) {
  const [aboutOpen, setAboutOpen] = useState(false)
  const open = useOpenItem()
  // Во время теста меню выключено, чтобы не уйти со страницы случайно.
  const inAttempt = useMatch(PAGES.attempt) !== null

  return (
    <header>
      <Navbar expand="lg" className="navbar-custom py-3">
        <Container>
          <Navbar.Brand href="/" className="d-inline-flex align-items-center">
            <img src="/images/logo-mark.svg" alt="" width="36" height="36" className="me-2" />
            <span className="brand-dark">Edu</span>
            <span className="text-primary">System</span>
          </Navbar.Brand>
          <Navbar.Toggle aria-controls="main-menu" label="Меню" />
          <Navbar.Collapse id="main-menu">
            <Nav className="flex-grow-1 ms-lg-3">
              <Nav.Link href="/" disabled={inAttempt}>
                Главная
              </Nav.Link>
              {buildMenu(session.role, open).map((group) => (
                <NavDropdown key={group.title} title={group.title} disabled={inAttempt}>
                  {group.items.map((item, index) => (
                    <MenuEntry key={index} item={item} csrf={session.csrf} />
                  ))}
                </NavDropdown>
              ))}
              <NavDropdown title="Справка">
                <NavDropdown.Item as="button" type="button" onClick={() => setAboutOpen(true)}>
                  О системе…
                </NavDropdown.Item>
              </NavDropdown>
            </Nav>
            <Nav className="align-items-center">
              <NavDropdown title={<b>{session.email}</b>} align="end" disabled={inAttempt}>
                <NavDropdown.Item href="/account/password">Сменить пароль</NavDropdown.Item>
                <PostItem title="Выйти" csrf={session.csrf} action="/logout" className="text-danger" />
              </NavDropdown>
            </Nav>
          </Navbar.Collapse>
        </Container>
      </Navbar>

      <Modal show={aboutOpen} onHide={() => setAboutOpen(false)} centered aria-labelledby="about-title">
        <Modal.Header closeButton closeLabel="Закрыть">
          <Modal.Title id="about-title" className="h5 fw-bold">
            <img src="/images/logo-mark.svg" alt="" width="28" height="28" className="me-2" />
            EduSystem
          </Modal.Title>
        </Modal.Header>
        <Modal.Body>Учебная платформа: курсы, лекции, тесты, лабораторные работы, ведомости и отчёты.</Modal.Body>
      </Modal>
    </header>
  )
}

/** У лабораторной и теста курс известен только из ответа сервера. Запрос тот же, что у самой страницы, второй раз он не уходит. */
function useOpenItem(): OpenItem {
  const course = useMatch(PAGES.course)
  const lab = useLab(useOpenId(PAGES.lab, 'id')).data
  const reviewed = useMatch(PAGES.labReview)
  const review = useLabReview(reviewed ? Number(reviewed.params.id) : undefined).data
  const test = useTest(useOpenId(PAGES.test, 'testId')).data
  const result = useResult(useOpenId(PAGES.testResult, 'attemptId')).data

  if (course) {
    return { courseId: Number(course.params.id) }
  }
  return {
    courseId: lab?.subjectId ?? review?.subjectId ?? test?.subjectId ?? result?.subjectId,
    labId: lab?.id ?? review?.id,
  }
}

/** Идентификатор из параметра адреса, если открыта указанная страница. */
function useOpenId(page: string, name: string) {
  const opened = useMatch(page) !== null
  const [params] = useSearchParams()
  return opened ? Number(params.get(name)) : undefined
}
