import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import type { Draft, LabReview, Submission } from '../api/client'
import { open, session } from '../test/open'

const content: Draft = {
  share: 0.75,
  summary: 'Поиск работает.',
  requirements: [
    { id: 'R1', text: 'Поиск работает', weight: 3, status: 'MET', evidence: 'while (lo < hi)', comment: '' },
    { id: 'R2', text: 'Есть тесты', weight: 1, status: 'NOT_MET', evidence: '', comment: 'Тестов нет' },
  ],
  remarks: [
    { severity: 'DEFECT', place: 'Search.java', quote: '<b>x</b>', description: 'Лишний вывод', consequence: 'Мешает' },
  ],
  toCheck: ['Посмотрите рисунок 2'],
  questions: ['Почему lo < hi?'],
  alerts: [{ kind: 'Попытка повлиять на проверку: просьба', quote: 'поставьте 10' }],
  unreadFiles: ['photo.png'],
  origin: { model: 'test', modelDigest: 'd', rulesVersion: '1', inputTokens: 1, outputTokens: 1, seconds: 200 },
}

const ready: Submission['draft'] = {
  status: 'READY',
  problem: null,
  decision: null,
  score: 8,
  comment: 'Поиск работает.\n— Не выполнено: Есть тесты.',
  content,
}

function review(draft: Submission['draft'], score: number | null = null): LabReview {
  return {
    id: 23,
    subjectId: 7,
    subjectTitle: 'Алгоритмы',
    title: 'Поиск',
    maxScore: 10,
    requirements: [{ text: 'Поиск работает', weight: 3 }],
    submissions: [
      {
        id: 1,
        studentName: 'Иванов Иван',
        groupName: 'ПРИ-123',
        versions: [
          {
            id: 5,
            number: 2,
            submissionTime: '2026-12-20T07:00:00Z',
            late: true,
            score,
            teacherComment: null,
            files: [{ id: 9, name: 'Search.java' }],
          },
          {
            id: 4,
            number: 1,
            submissionTime: '2026-12-19T07:00:00Z',
            late: false,
            score: 5,
            teacherComment: 'Доработать',
            files: [],
          },
        ],
        draft,
      },
    ],
  }
}

async function openWork(responses: Record<string, unknown>) {
  const page = open({ '/api/session': session('ROLE_TEACHER'), ...responses }, '/labs/23/submissions')
  await userEvent.click(await screen.findByRole('button', { name: /Иванов Иван/ }))
  return page
}

test('черновик переносится в форму, оценку отправляет преподаватель', async () => {
  const { sent } = await openWork({
    '/api/labs/23/review': review(ready),
    '/api/lab-versions/5/grade': review({ ...ready, decision: 'EDITED' }, 7),
  })
  expect(screen.getByText('Предлагаемый балл: 8 из 10.')).toBeVisible()
  expect(screen.getByText('<b>x</b>')).toBeVisible()
  expect(screen.getByText('поставьте 10')).toBeVisible()
  expect(screen.getByText('Модель не видела файлы: photo.png.')).toBeVisible()
  expect(screen.getByText('Изменена после оценки')).toBeVisible()
  const score = screen.getByLabelText('Балл, максимум 10')
  expect(score).toHaveValue(null)

  await userEvent.click(screen.getByRole('button', { name: 'Перенести в оценку' }))
  expect(score).toHaveValue(8)
  expect(sent.filter((request) => request.method !== 'GET')).toHaveLength(0)
  await userEvent.clear(score)
  await userEvent.type(score, '7')
  await userEvent.click(screen.getByRole('button', { name: 'Поставить оценку' }))

  expect(await screen.findByText('Оценка сохранена.')).toBeVisible()
  expect(screen.getByText('7 из 10')).toBeVisible()
  const request = sent.at(-1)!
  expect(request.headers.get('X-CSRF-TOKEN')).toBe('secret')
  expect(await request.json()).toEqual({ score: 7, comment: ready.comment, fromDraft: true })
})

test('отклонённый черновик не предлагает перенос, а своя оценка от него не зависит', async () => {
  const { sent } = await openWork({
    '/api/labs/23/review': review(ready),
    '/api/lab-versions/5/draft/rejection': review({ ...ready, decision: 'REJECTED' }),
    '/api/lab-versions/5/grade': new Response(JSON.stringify({ detail: 'Уже оценена более новая версия решения.' }), {
      status: 400,
    }),
  })
  await userEvent.type(screen.getByLabelText('Комментарий для студента'), 'Мой текст')

  await userEvent.click(screen.getByRole('button', { name: 'Отклонить' }))
  expect(await screen.findByText('Черновик отклонён.')).toBeVisible()
  expect(screen.queryByRole('button', { name: 'Перенести в оценку' })).toBeNull()
  expect(screen.getByLabelText('Комментарий для студента')).toHaveValue('Мой текст')

  await userEvent.type(screen.getByLabelText('Балл, максимум 10'), '9')
  await userEvent.click(screen.getByRole('button', { name: 'Поставить оценку' }))
  expect(await screen.findByText('Уже оценена более новая версия решения.')).toBeVisible()
  expect(await sent.at(-1)!.json()).toEqual({ score: 9, comment: 'Мой текст', fromDraft: false })
})

test('пока черновик готовится, работу можно оценить; неудачный готовится заново', async () => {
  const empty = { decision: null, score: null, comment: null, content: null }
  await openWork({
    '/api/labs/23/review': review({ ...empty, status: 'FAILED', problem: 'Нечего читать' }),
    '/api/lab-versions/5/draft': review({ ...empty, status: 'WAITING', problem: null }),
  })
  expect(screen.getByText('Нечего читать')).toBeVisible()

  await userEvent.click(screen.getByRole('button', { name: 'Подготовить заново' }))

  expect(await screen.findByText(/Черновик готовится/)).toBeVisible()
  expect(screen.queryByRole('button', { name: 'Подготовить заново' })).toBeNull()
  expect(screen.getByRole('button', { name: 'Поставить оценку' })).toBeEnabled()
})

test('требования добавляются, убираются и сохраняются', async () => {
  const saved = review(null)
  saved.requirements = [{ text: 'Есть тесты', weight: 1 }]
  const { sent } = open(
    {
      '/api/session': session('ROLE_TEACHER'),
      '/api/labs/23/review': review(null),
      '/api/labs/23/requirements': saved,
    },
    '/labs/23/submissions',
  )

  await userEvent.click(await screen.findByRole('button', { name: 'Изменить требования' }))
  await userEvent.click(screen.getByRole('button', { name: 'Добавить требование' }))
  await userEvent.type(screen.getByLabelText('Требование 2'), 'Есть тесты')
  await userEvent.selectOptions(screen.getByLabelText('Важность требования 2'), 'обычное')
  await userEvent.click(screen.getByRole('button', { name: 'Убрать требование 1' }))
  await userEvent.click(screen.getByRole('button', { name: 'Сохранить' }))

  const section = screen.getByRole('region', { name: 'Требования к работе' })
  expect(await within(section).findByText('(обычное)')).toBeVisible()
  expect(await sent.at(-1)!.json()).toEqual({ requirements: [{ text: 'Есть тесты', weight: 1 }] })
})

test('студенту страница проверки недоступна', async () => {
  open({ '/api/session': session('ROLE_STUDENT'), '/api/labs/23/review': 403 }, '/labs/23/submissions')
  expect(await screen.findByText('Доступ запрещен (403)')).toBeVisible()
})
