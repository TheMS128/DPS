import { useState } from 'react'
import { Container, Modal, Nav, Navbar, NavDropdown } from 'react-bootstrap'
import { useMatch, useSearchParams } from 'react-router'
import { useLab, type Session } from '../api/client'
import { PAGES } from '../pages'
import { buildMenu, type OpenItem } from './menu'
import { MenuEntry, PostItem } from './MenuEntry'

export function Header({ session }: { session: Session }) {
  const [aboutOpen, setAboutOpen] = useState(false)
  const open = useOpenItem()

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
              <Nav.Link href="/">Главная</Nav.Link>
              {buildMenu(session.role, open).map((group) => (
                <NavDropdown key={group.title} title={group.title}>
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
              <NavDropdown title={<b>{session.email}</b>} align="end">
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

/** У лабораторной курс известен только из ответа сервера. Запрос тот же, что у самой страницы, второй раз он не уходит. */
function useOpenItem(): OpenItem {
  const course = useMatch(PAGES.course)
  const onLab = useMatch(PAGES.lab) !== null
  const [params] = useSearchParams()
  const lab = useLab(onLab ? Number(params.get('id')) : undefined)

  if (course) {
    return { courseId: Number(course.params.id) }
  }
  return onLab && lab.data ? { courseId: lab.data.subjectId, labId: lab.data.id } : {}
}
