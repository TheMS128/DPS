import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { expect, test, vi } from 'vitest'
import type { Course, Lab, Session, SubjectCard } from './api/client'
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

const lab: Lab = {
  id: 23,
  subjectId: 7,
  subjectTitle: 'Базы данных',
  title: 'Запросы',
  description: 'Напишите запросы.',
  hidden: false,
  mandatory: true,
  maxScore: 10,
  deadline: null,
  attachments: [{ id: 41, name: 'task.pdf' }],
  canSubmit: true,
  accept: '.pdf,.docx',
  score: 8.5,
  versions: [
    {
      id: 52,
      number: 2,
      submissionTime: '2026-09-12T09:05:00',
      late: true,
      score: null,
      teacherComment: null,
      files: [{ id: 62, name: 'second.docx' }],
    },
    {
      id: 51,
      number: 1,
      submissionTime: '2026-09-10T10:00:00',
      late: false,
      score: 8.5,
      teacherComment: 'Нет индексов',
      files: [{ id: 61, name: 'first.docx' }],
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

/** Открывает страницу. Ответ задаётся данными, числом — кодом ошибки — или готовым Response. */
function open(responses: Record<string, unknown>, page = '/subjects') {
  const openLogin = vi.fn()
  const sent: Request[] = []
  vi.stubGlobal('fetch', async (request: Request) => {
    sent.push(request)
    const response = responses[new URL(request.url).pathname]
    if (response instanceof Response) {
      return response
    }
    return typeof response === 'number' ? new Response(null, { status: response }) : Response.json(response)
  })
  render(
    <QueryClientProvider client={createQueryClient(openLogin)}>
      <MemoryRouter initialEntries={[page]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return { openLogin, sent }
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
  const { openLogin } = open({ '/api/session': 401 })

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

test('студент видит все версии решения', async () => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/labs/23': lab }, '/subjects/lab?id=23')

  expect(await screen.findByRole('heading', { name: 'Запросы' })).toBeVisible()
  expect(screen.getByRole('link', { name: 'task.pdf' })).toHaveAttribute(
    'href',
    '/subjects/download-lab-attachment?id=23&fileId=41',
  )
  const [second, first] = within(screen.getByRole('list', { name: 'Версии решения' })).getAllByText(/^Версия/)
  expect(second?.closest('li')).toHaveTextContent(/Версия 2.*12.09.2026 09:05.*После срока.*На проверке.*second.docx/)
  expect(first?.closest('li')).toHaveTextContent(/Версия 1.*8,5 из 10.*«Нет индексов».*first.docx/)
  expect(screen.getByText('Пока действует прежняя оценка: 8,5 из 10.')).toBeVisible()
  expect(screen.getByRole('link', { name: 'first.docx' })).toHaveAttribute('href', '/labs/submission-file?fileId=61')
})

test('решение отправляется новой версией', async () => {
  const empty = { ...lab, score: null, versions: [] }
  const { sent } = open(
    { '/api/session': session('ROLE_STUDENT'), '/api/labs/23': empty, '/api/labs/23/submissions': lab },
    '/subjects/lab?id=23',
  )

  await userEvent.click(await screen.findByRole('button', { name: 'Отправить решение' }))
  expect(screen.getByRole('alert')).toHaveTextContent('Добавьте хотя бы один файл.')

  const files = ['a.docx', 'b.PDF', 'setup.exe'].map((name) => new File(['1'], name))
  await userEvent.setup({ applyAccept: false }).upload(screen.getByLabelText('Файлы решения'), files)
  expect(screen.getByRole('alert')).toHaveTextContent('такой тип не принимается: setup.exe')
  await userEvent.click(screen.getByRole('button', { name: 'Убрать файл a.docx' }))
  await userEvent.click(screen.getByRole('button', { name: 'Отправить решение' }))

  expect(await screen.findByRole('status')).toHaveTextContent('Решение отправлено.')
  expect(screen.getByText('Версия 2')).toBeVisible()
  expect(screen.queryByText('b.PDF')).toBeNull()
  const request = sent.find(({ method }) => method === 'POST')
  expect(request?.headers.get('X-CSRF-TOKEN')).toBe('secret')
  expect(request?.headers.get('Content-Type')).toMatch(/^multipart\/form-data/)
})

test('отказ сервера показан, а выбранные файлы остаются', async () => {
  const refusal = Response.json({ detail: 'Работа уже оценена.' }, { status: 409 })
  open(
    { '/api/session': session('ROLE_STUDENT'), '/api/labs/23': lab, '/api/labs/23/submissions': refusal },
    '/subjects/lab?id=23',
  )

  await userEvent.upload(await screen.findByLabelText('Файлы решения'), new File(['1'], 'third.docx'))
  await userEvent.click(screen.getByRole('button', { name: 'Отправить новую версию' }))

  expect(await screen.findByText('Работа уже оценена.')).toBeVisible()
  expect(screen.getByText('third.docx')).toBeVisible()
})

test('оценённую работу нельзя отправить снова, меню преподавателя ведёт к решениям', async () => {
  open(
    { '/api/session': session('ROLE_TEACHER'), '/api/labs/23': { ...lab, canSubmit: false } },
    '/subjects/lab?id=23',
  )

  expect(await screen.findByText('Работа оценена, новую версию отправить нельзя.')).toBeVisible()
  expect(screen.queryByRole('button', { name: 'Отправить новую версию' })).toBeNull()

  await userEvent.click(screen.getByRole('button', { name: 'Оценивание' }))
  expect(screen.getByRole('link', { name: 'Сданные работы' })).toHaveAttribute('href', '/labs/23/submissions')
  expect(screen.getByRole('link', { name: 'Ведомость' })).toHaveAttribute('href', '/course-content/gradebook?subjectId=7')
})
