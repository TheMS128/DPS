import { act, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { ApiError, type Answer, type Attempt, type AttemptResult, type Question, type Test } from '../api/client'
import { open, session } from '../test/open'
import { createAutosave } from './autosave'

const testPage: Test = {
  id: 22,
  subjectId: 7,
  subjectTitle: 'Сети',
  title: 'Протоколы',
  hidden: false,
  timeLimitMinutes: 20,
  maxAttempts: 2,
  deadline: null,
  attemptsUsed: 1,
  canTake: true,
  hasActiveAttempt: false,
  results: [{ id: 90, testId: 22, testTitle: 'Протоколы', subjectId: 7, finishedAt: '2026-09-10T09:30:00Z', score: 4.5 }],
}

const result: AttemptResult = { ...testPage.results[0]!, id: 91, score: 13 }

const option = (id: string) => ({ id, text: `Вариант ${id}` })

const empty = (answerId: number): Answer => ({ answerId, selectedOptionIds: [], text: null, pairs: {}, gaps: [] })

function question(answerId: number, type: Question['type'], changes: Partial<Question> = {}): Question {
  return {
    answerId,
    type,
    text: `Вопрос ${type}`,
    points: 5,
    options: [],
    items: [],
    fragments: [],
    saved: empty(answerId),
    ...changes,
  }
}

const attempt: Attempt = {
  id: 91,
  testId: 22,
  title: 'Протоколы',
  secondsLeft: null,
  questions: [
    question(1, 'SINGLE', { options: [option('a'), option('b')] }),
    question(2, 'MULTIPLE', { options: [option('c'), option('d'), option('e')] }),
    question(3, 'TRUE_FALSE'),
    question(4, 'SHORT_ANSWER'),
    question(5, 'NUMERIC'),
    question(6, 'MATCHING', { items: [{ id: 'http', text: 'HTTP' }], options: [option('80'), option('22')] }),
    question(7, 'ORDERING', { options: [option('x'), option('y'), option('z')] }),
    question(8, 'GAP_FILL', { fragments: ['Порт ', ' у ', ''] }),
    question(9, 'OPEN'),
  ],
}

const PAGE = '/subjects/take-test?testId=22'

const openAttempt = (data: Attempt, responses: Record<string, unknown> = {}) =>
  open(
    {
      '/api/session': session('ROLE_STUDENT'),
      '/api/tests/22': testPage,
      '/api/tests/22/attempt': data,
      '/api/attempts/91/answers': 204,
      '/api/attempts/91/result': result,
      ...responses,
    },
    PAGE,
  )

const group = async (type: Question['type']) => within(await screen.findByRole('group', { name: new RegExp(`Вопрос ${type}$`) }))

const answersIn = async (request: Request | undefined) => ((await request!.clone().json()) as { answers: Answer[] }).answers

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
})

afterEach(() => {
  vi.useRealTimers()
})

const user = () => userEvent.setup({ advanceTimers: vi.advanceTimersByTime })

const wait = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms))

test('студент начинает тест со страницы с условиями', async () => {
  const { sent } = open(
    { '/api/session': session('ROLE_STUDENT'), '/api/tests/22': testPage, '/api/tests/22/attempt': attempt },
    '/subjects/start-test?testId=22',
  )

  expect(await screen.findByText('Попыток использовано: 1 из 2')).toBeVisible()
  expect(screen.getByRole('link', { name: '10.09.2026 12:30' })).toHaveAttribute('href', '/subjects/test-result?attemptId=90')
  await user().click(screen.getByRole('button', { name: 'Начать тест' }))

  expect(await screen.findByRole('group', { name: /Вопрос SINGLE/ })).toBeVisible()
  expect(sent.find(({ method }) => method === 'POST')?.headers.get('X-CSRF-TOKEN')).toBe('secret')
  expect(screen.getByRole('button', { name: 'Курсы' })).toHaveClass('disabled')
})

test('отказ начать тест объяснён', async () => {
  const refusal = Response.json({ detail: 'Попытки исчерпаны.' }, { status: 409 })
  open(
    { '/api/session': session('ROLE_STUDENT'), '/api/tests/22': testPage, '/api/tests/22/attempt': refusal },
    '/subjects/start-test?testId=22',
  )

  await user().click(await screen.findByRole('button', { name: 'Начать тест' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Попытки исчерпаны.')
})

test('без начатой попытки открывается страница теста', async () => {
  openAttempt(attempt, { '/api/tests/22/attempt': 409 })

  expect(await screen.findByRole('button', { name: 'Начать тест' })).toBeVisible()
})

test('ответы на вопросы всех видов сохраняются и отправляются', async () => {
  const { sent } = openAttempt(attempt)
  const { click, type, selectOptions } = user()

  await click((await group('SINGLE')).getByLabelText('Вариант b'))
  await click((await group('MULTIPLE')).getByLabelText('Вариант c'))
  await click((await group('MULTIPLE')).getByLabelText('Вариант d'))
  await click((await group('MULTIPLE')).getByLabelText('Вариант c'))
  await click((await group('TRUE_FALSE')).getByLabelText('Неверно'))
  await type((await group('SHORT_ANSWER')).getByLabelText('Ваш ответ'), 'TCP')
  await type((await group('NUMERIC')).getByLabelText('Ваш ответ'), '3,14')
  await selectOptions((await group('MATCHING')).getByLabelText(/HTTP/), 'Вариант 80')
  await click((await group('ORDERING')).getByRole('button', { name: 'Поднять: Вариант y' }))
  expect((await group('ORDERING')).getByRole('button', { name: 'Опустить: Вариант y' })).toHaveFocus()
  await type((await group('GAP_FILL')).getByLabelText('Пропуск 2'), 'HTTP')
  const expected = [
    { ...empty(1), selectedOptionIds: ['b'] },
    { ...empty(2), selectedOptionIds: ['d'] },
    { ...empty(3), text: 'false' },
    { ...empty(4), text: 'TCP' },
    { ...empty(5), text: '3,14' },
    { ...empty(6), pairs: { http: '80' } },
    { ...empty(7), selectedOptionIds: ['y', 'x', 'z'] },
    { ...empty(8), gaps: ['', 'HTTP'] },
  ]

  await wait(5000)
  expect(screen.getByText(/Ответы сохранены в/)).toBeVisible()
  const saved = new Map<number, Answer>()
  for (const request of sent.filter(({ method }) => method === 'PATCH')) {
    ;(await answersIn(request)).forEach((answer) => saved.set(answer.answerId, answer))
  }
  expect([...saved.values()]).toEqual(expected)

  await click(screen.getByRole('button', { name: 'Завершить тест' }))
  expect(await screen.findByText('Нет полного ответа на вопросы: 8, 9.')).toBeVisible()
  await click(screen.getByRole('button', { name: 'Завершить' }))

  expect(await screen.findByRole('heading', { name: 'Тест завершён' })).toBeVisible()
  expect(screen.getByText('13')).toBeVisible()
  expect(await answersIn(sent.find(({ method }) => method === 'POST'))).toEqual([...expected, empty(9)])
})

test('сохранённые ответы возвращаются на страницу', async () => {
  const saved: Partial<Answer>[] = [
    { selectedOptionIds: ['b'] },
    { selectedOptionIds: ['c', 'e'] },
    { text: 'true' },
    { text: 'UDP' },
    { text: '5' },
    { pairs: { http: '22' } },
    { selectedOptionIds: ['x'] },
    { gaps: ['80', ''] },
    { text: 'Своими словами' },
  ]
  openAttempt({
    ...attempt,
    questions: attempt.questions.map((item, index) => ({ ...item, saved: { ...item.saved, ...saved[index] } })),
  })

  expect((await group('SINGLE')).getByLabelText('Вариант b')).toBeChecked()
  expect((await group('MULTIPLE')).getByLabelText('Вариант e')).toBeChecked()
  expect((await group('MULTIPLE')).getByLabelText('Вариант d')).not.toBeChecked()
  expect((await group('TRUE_FALSE')).getByLabelText('Верно')).toBeChecked()
  expect((await group('SHORT_ANSWER')).getByLabelText('Ваш ответ')).toHaveValue('UDP')
  expect((await group('MATCHING')).getByLabelText(/HTTP/)).toHaveValue('22')
  expect((await group('GAP_FILL')).getByLabelText('Пропуск 1')).toHaveValue('80')
  expect((await group('OPEN')).getByLabelText('Ваш ответ')).toHaveValue('Своими словами')
})

test('когда время вышло, тест отправляется сам вместе с несохранённым ответом', async () => {
  const { sent } = openAttempt({ ...attempt, secondsLeft: 3661 })

  expect(await screen.findByRole('timer')).toHaveTextContent('01:01:01')
  await wait(3_660_000)
  await user().click((await group('SINGLE')).getByLabelText('Вариант a'))
  await wait(1000)

  expect(await screen.findByRole('heading', { name: 'Тест завершён' })).toBeVisible()
  const submits = sent.filter(({ method }) => method === 'POST')
  expect(submits).toHaveLength(1)
  expect((await answersIn(submits[0]))[0]?.selectedOptionIds).toEqual(['a'])
  expect(sent.filter(({ method }) => method === 'PATCH').length).toBeGreaterThanOrEqual(12)
})

test('после неудачной отправки ответы на месте и тест можно завершить снова', async () => {
  const responses = { '/api/attempts/91/result': 401 as unknown }
  openAttempt(attempt, responses)
  const { click } = user()

  await click((await group('SINGLE')).getByLabelText('Вариант a'))
  await click(screen.getByRole('button', { name: 'Завершить тест' }))
  await click(await screen.findByRole('button', { name: 'Завершить' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('Сеанс завершён, тест не отправлен.')
  expect((await group('SINGLE')).getByLabelText('Вариант a')).toBeChecked()
  expect(screen.getByRole('button', { name: 'Завершить тест' })).toBeEnabled()
})

test('уход со страницы сохраняет ответ сразу', async () => {
  const { sent } = openAttempt(attempt)

  await user().click((await group('SINGLE')).getByLabelText('Вариант a'))
  window.dispatchEvent(new Event('pagehide'))

  const request = sent.find(({ method }) => method === 'PATCH')
  expect(request?.keepalive).toBe(true)
  expect(await answersIn(request)).toEqual([{ ...empty(1), selectedOptionIds: ['a'] }])
})

test('при сбое сохранения повторяется последний ответ, при отказе сохранение прекращается', async () => {
  const send = vi.fn<(answers: Answer[], leaving: boolean) => Promise<unknown>>().mockResolvedValue(undefined)
  const report = vi.fn()
  const autosave = createAutosave(send, report)
  const text = (value: string) => ({ ...empty(1), text: value })

  send.mockRejectedValueOnce(new TypeError('сеть'))
  autosave.change(text('п'))
  await vi.advanceTimersByTimeAsync(1500)
  expect(report).toHaveBeenLastCalledWith({ text: expect.stringContaining('Нет связи'), problem: true })
  autosave.change(text('первый'))
  await vi.advanceTimersByTimeAsync(5000)
  expect(send).toHaveBeenLastCalledWith([text('первый')], false)
  expect(report).toHaveBeenLastCalledWith({ text: expect.stringContaining('Ответы сохранены') })

  send.mockRejectedValueOnce(new ApiError(409))
  autosave.change(text('второй'))
  await vi.advanceTimersByTimeAsync(1500)
  expect(report).toHaveBeenLastCalledWith({ text: expect.stringContaining('Попытка уже завершена'), problem: true })
  autosave.change(text('третий'))
  await vi.advanceTimersByTimeAsync(60_000)
  expect(send).toHaveBeenCalledTimes(3)
})
