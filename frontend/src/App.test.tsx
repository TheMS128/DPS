import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { expect, test, vi } from 'vitest'
import type { Course, Session, SubjectCard } from './api/client'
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

const course: Course = {
  id: 7,
  title: 'Базы данных',
  description: null,
  subjectType: 'STANDARD',
  assessmentType: 'EXAM',
  grade: { score: 41.25, missingWorks: ['Индексы'], finalGrade: null },
  sections: [
    {
      id: 1,
      title: 'Введение',
      hidden: false,
      items: [
        {
          id: 11,
          title: 'Модели данных',
          hidden: false,
          lecture: { id: 21, dateAdded: '2026-09-01T10:00:00', files: [{ id: 31, name: 'lecture.pdf' }] },
          test: null,
          lab: null,
        },
        {
          id: 12,
          title: 'Входной тест',
          hidden: false,
          lecture: null,
          test: { id: 22, mandatory: false, timeLimitMinutes: 20, maxAttempts: null, deadline: '2026-09-10T23:59:00' },
          lab: null,
        },
        {
          id: 13,
          title: 'Запросы',
          hidden: false,
          lecture: null,
          test: null,
          lab: { id: 23, mandatory: true, maxScore: 10, deadline: null, state: 'GRADED', score: 8.5 },
        },
      ],
    },
  ],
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
function open(responses: Record<string, unknown>, page = '/subjects') {
  const openLogin = vi.fn()
  vi.stubGlobal('fetch', async (request: Request) => {
    const response = responses[new URL(request.url).pathname]
    return typeof response === 'number' ? new Response(null, { status: response }) : Response.json(response)
  })
  render(
    <QueryClientProvider client={createQueryClient(openLogin)}>
      <MemoryRouter initialEntries={[page]}>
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
  const responses: Record<string, unknown> = { '/api/session': session('ROLE_STUDENT'), '/api/subjects': 400 }
  open(responses)

  const retry = await screen.findByRole('button', { name: 'Повторить' })
  responses['/api/subjects'] = [subject]
  await userEvent.click(retry)
  expect(await screen.findByText('Базы данных')).toBeVisible()
})

test('студент видит содержание курса и свою успеваемость', async () => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/subjects/7': course }, '/subjects/details/7')

  expect(await screen.findByRole('heading', { name: /Базы данных/ })).toBeVisible()
  expect(screen.getByRole('link', { name: 'lecture.pdf' })).toHaveAttribute(
    'href',
    '/subjects/download-lecture?id=21&fileId=31',
  )
  expect(screen.getByRole('link', { name: 'Входной тест' })).toHaveAttribute('href', '/subjects/start-test?testId=22')
  expect(screen.getByText('Дополнительный · 20 мин · попытки не ограничены · срок: 10.09.2026 23:59')).toBeVisible()
  expect(screen.getByRole('link', { name: 'Запросы' })).toHaveAttribute('href', '/subjects/lab?id=23')
  expect(screen.getByText('8,5 из 10')).toBeVisible()
  expect(screen.getByRole('region', { name: 'Ваша успеваемость' })).toHaveTextContent(/Осталось: Индексы.*Текущий балл: 41,3/)
})

test('утверждённая оценка показана вместо текущего балла', async () => {
  const grade = { score: 90, missingWorks: [], finalGrade: '5 (Отлично)' }
  open({ '/api/session': session('ROLE_STUDENT'), '/api/subjects/7': { ...course, grade } }, '/subjects/details/7')

  expect(await screen.findByText('Итог: 5 (Отлично)')).toHaveClass('bg-success')
  expect(screen.getByText('Итоговая оценка утверждена.')).toBeVisible()
})

test('преподаватель видит скрытое, а меню ведёт в открытый курс', async () => {
  const section = course.sections[0]!
  const lecture = section.items[0]!
  const lab = section.items[2]!
  const sections = [
    { ...section, hidden: true, items: [{ ...lecture, hidden: true }, { ...lab, lab: { ...lab.lab!, state: null, score: null } }] },
  ]
  open(
    { '/api/session': session('ROLE_TEACHER'), '/api/subjects/7': { ...course, grade: null, sections } },
    '/subjects/details/7',
  )

  expect(await screen.findByText('Скрыт')).toBeVisible()
  expect(screen.getByText('Скрыто')).toBeVisible()
  expect(screen.queryByText('Не сдано')).toBeNull()
  expect(screen.queryByText('Ваша успеваемость')).toBeNull()

  await userEvent.click(screen.getByRole('button', { name: 'Курсы' }))
  expect(screen.getByRole('link', { name: 'Панель курса' })).toHaveAttribute('href', '/course-content?subjectId=7')
  await userEvent.click(screen.getByRole('button', { name: /Статус/ }))
  expect(screen.getByRole('button', { name: 'Опубликован' }).closest('form')).toHaveFormValues({
    subjectId: '7',
    status: 'PUBLISHED',
    _csrf: 'secret',
  })
})

test('курс открывается из списка без перезагрузки', async () => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/subjects': [subject], '/api/subjects/7': course })

  await userEvent.click(await screen.findByRole('link', { name: 'Открыть курс' }))
  expect(await screen.findByText('Модели данных')).toBeVisible()
})

test.each([
  [403, 'Доступ запрещен (403)'],
  [404, 'Страница не найдена (404)'],
])('на ответ %i показано объяснение', async (status, title) => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/subjects/7': status }, '/subjects/details/7')

  expect(await screen.findByRole('heading', { name: title })).toBeVisible()
})
