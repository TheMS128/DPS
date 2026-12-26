import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { expect, test, vi } from 'vitest'
import type { Session, SubjectCard } from './api/client'
import { createQueryClient } from './api/queryClient'
import { App } from './App'

const subject: SubjectCard = {
  id: 7,
  title: 'Базы данных',
  description: null,
  published: false,
  subjectType: 'COURSE_PROJECT',
  assessmentType: 'EXAM',
  lectureCount: 3,
  testCount: 2,
  groupCount: 4,
}

function session(role: Session['role']): Session {
  return {
    email: 'user@test.com',
    fullName: 'Пользователь',
    role,
    csrf: { headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'secret' },
  }
}

/** Открывает страницу. Ответ задаётся данными или числом — кодом ошибки. */
function open(responses: Record<string, unknown>) {
  const openLogin = vi.fn()
  vi.stubGlobal('fetch', async (request: Request) => {
    const response = responses[new URL(request.url).pathname]
    return typeof response === 'number' ? new Response(null, { status: response }) : Response.json(response)
  })
  render(
    <QueryClientProvider client={createQueryClient(openLogin)}>
      <MemoryRouter initialEntries={['/subjects']}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return openLogin
}

test('студент открывает курс и не видит управления', async () => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/subjects': [{ ...subject, groupCount: null }] })

  expect(await screen.findByRole('link', { name: 'Открыть курс' })).toHaveAttribute('href', '/subjects/details/7')
  expect(screen.getByRole('heading', { name: 'Моё обучение' })).toBeVisible()
  expect(screen.getByText('Нет описания')).toBeVisible()
  expect(screen.queryByLabelText('Черновик')).toBeNull()
  expect(screen.queryByLabelText('Группы')).toBeNull()
  expect(screen.queryByRole('button', { name: 'Содержание' })).toBeNull()
})

test('преподаватель управляет предметом и видит черновик', async () => {
  open({ '/api/session': session('ROLE_TEACHER'), '/api/subjects': [subject] })

  expect(await screen.findByRole('link', { name: 'Управление' })).toHaveAttribute('href', '/course-content?subjectId=7')
  expect(screen.getByLabelText('Черновик')).toBeVisible()
  expect(screen.getByLabelText('Группы').parentElement).toHaveTextContent('4')
  expect(screen.queryByRole('link', { name: 'Новый предмет' })).toBeNull()
  expect(screen.queryByRole('button', { name: 'Администрирование' })).toBeNull()
})

test('администратор может создать предмет, список пуст', async () => {
  open({ '/api/session': session('ROLE_ADMIN'), '/api/subjects': [] })

  expect(await screen.findByText('Список пуст.')).toBeVisible()
  expect(screen.getByRole('link', { name: 'Новый предмет' })).toHaveAttribute('href', '/admin/subject/create')
  expect(screen.getByRole('button', { name: 'Администрирование' })).toBeVisible()
})

test('выход отправляет форму с CSRF-токеном', async () => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/subjects': [] })

  await userEvent.click(await screen.findByRole('button', { name: 'user@test.com' }))
  const form = screen.getByRole('button', { name: 'Выйти' }).closest('form')
  expect(form).toHaveAttribute('action', '/logout')
  expect(form).toHaveFormValues({ _csrf: 'secret' })
})

test('закончившийся сеанс ведёт на страницу входа', async () => {
  const openLogin = open({ '/api/session': 401 })

  await vi.waitFor(() => expect(openLogin).toHaveBeenCalledOnce())
  expect(screen.queryByText(/Не удалось загрузить/)).toBeNull()
})

test('после ошибки загрузку можно повторить', async () => {
  const responses: Record<string, unknown> = { '/api/session': session('ROLE_STUDENT'), '/api/subjects': 404 }
  open(responses)

  const retry = await screen.findByRole('button', { name: 'Повторить' })
  responses['/api/subjects'] = [subject]
  await userEvent.click(retry)
  expect(await screen.findByText('Базы данных')).toBeVisible()
})
