import { useState } from 'react'
import { Container, Modal, Nav, Navbar, NavDropdown } from 'react-bootstrap'
import type { Session } from '../api/client'
import { buildMenu } from './menu'

export function Header({ session }: { session: Session }) {
  const [aboutOpen, setAboutOpen] = useState(false)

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
              {buildMenu(session.role).map((group) => (
                <NavDropdown key={group.title} title={group.title}>
                  {group.items.map((item, index) =>
                    item === 'divider' ? (
                      <NavDropdown.Divider key={index} />
                    ) : (
                      <NavDropdown.Item key={index} href={item.href} disabled={!item.href}>
                        {item.title}
                      </NavDropdown.Item>
                    ),
                  )}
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
                <form action="/logout" method="post">
                  <input type="hidden" name={session.csrf.parameterName} value={session.csrf.token} />
                  <NavDropdown.Item as="button" type="submit" className="text-danger">
                    Выйти
                  </NavDropdown.Item>
                </form>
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
