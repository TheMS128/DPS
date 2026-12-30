import { skipToken, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import createClient from 'openapi-fetch'
import type { components, paths } from './schema'

type Csrf = components['schemas']['CsrfDto']
/** В браузере CSRF-токен есть всегда: без него отвечает только вход мобильного приложения. */
export type Session = components['schemas']['SessionDto'] & { csrf: Csrf }
export type Course = components['schemas']['CourseDto']
export type Lab = components['schemas']['LabPageDto']
export type LabReview = components['schemas']['LabReviewDto']
export type Submission = components['schemas']['LabSubmissionDto']
export type Draft = components['schemas']['ReviewDraft']
export type Requirement = components['schemas']['LabRequirement']
export type Grade = components['schemas']['GradeDto']
export type Test = components['schemas']['TestPageDto']
export type Attempt = components['schemas']['AttemptDto']
export type Question = components['schemas']['AttemptQuestionDto']
export type Answer = components['schemas']['AnswerDto']
export type AttemptResult = components['schemas']['AttemptResultDto']
export type SubjectCard = components['schemas']['SubjectCardDto']

const client = createClient<paths>({
  baseUrl: window.location.origin,
  fetch: (request) => fetch(request),
})

export class ApiError extends Error {
  readonly status: number

  /** Объяснение для пользователя, если сервер его прислал. */
  readonly detail?: string

  constructor(status: number, detail?: string) {
    super(`Сервер ответил кодом ${status}`)
    this.status = status
    this.detail = detail
  }
}

type Call<T> = Promise<{ data?: T; error?: unknown; response: Response }>

/** Ждёт успешного ответа. Остальные коды — ошибка, её обработает тот, кто отправил запрос. */
async function done<T>(call: Call<T>) {
  const { data, error, response } = await call
  if (!response.ok) {
    throw new ApiError(response.status, detailOf(error))
  }
  return { data, status: response.status }
}

/** Возвращает данные ответа. */
async function data<T>(call: Call<T>): Promise<T> {
  const { data, status } = await done(call)
  if (data === undefined) {
    throw new ApiError(status)
  }
  return data
}

const withToken = (csrf: Session['csrf']) => ({ [csrf.headerName]: csrf.token })

/** Повтор поможет при сбое сети или сервера, но не при отказе. */
export const retryFailure = (count: number, error: Error) =>
  count < 2 && !(error instanceof ApiError && error.status < 500)

/** Текст из ответа ProblemDetail. */
function detailOf(error: unknown) {
  if (typeof error === 'object' && error !== null && 'detail' in error && typeof error.detail === 'string') {
    return error.detail
  }
  return undefined
}

async function loadSession(): Promise<Session> {
  const session = await data(client.GET('/api/session'))
  if (session.csrf === null) {
    throw new Error('Сервер не прислал CSRF-токен')
  }
  return { ...session, csrf: session.csrf }
}

export function useSession() {
  return useQuery({ queryKey: ['session'], queryFn: loadSession, staleTime: Infinity })
}

export function useSubjects() {
  return useQuery({ queryKey: ['subjects'], queryFn: () => data(client.GET('/api/subjects')) })
}

export function useCourse(id: number) {
  return useQuery({
    queryKey: ['course', id],
    queryFn: () => data(client.GET('/api/subjects/{id}', { params: { path: { id } } })),
  })
}

/** @param id без него запрос не отправляется */
export function useLab(id: number | undefined) {
  return useQuery({
    queryKey: ['lab', id],
    queryFn: id === undefined ? skipToken : () => data(client.GET('/api/labs/{id}', { params: { path: { id } } })),
  })
}

/** Отправляет новую версию решения. Ответ — обновлённая страница лабораторной. */
export function useSubmitLab(id: number, csrf: Session['csrf']) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (files: File[]) => {
      const form = new FormData()
      files.forEach((file) => form.append('files', file))
      return data(
        client.POST('/api/labs/{id}/submissions', {
          params: { path: { id } },
          headers: withToken(csrf),
          // Типы описывают файлы строками, поэтому тело собирается отдельно.
          body: { files: [] },
          bodySerializer: () => form,
        }),
      )
    },
    onSuccess: (lab) => {
      queryClient.setQueryData(['lab', id], lab)
      void queryClient.invalidateQueries({ queryKey: ['course', lab.subjectId] })
    },
  })
}

const DRAFT_POLL_INTERVAL = 15_000

/** @param id без него запрос не отправляется */
export function useLabReview(id: number | undefined) {
  return useQuery({
    queryKey: ['review', id],
    queryFn:
      id === undefined ? skipToken : () => data(client.GET('/api/labs/{id}/review', { params: { path: { id } } })),
    // Пока черновики готовятся, страница сама узнаёт о новых.
    refetchInterval: ({ state }) =>
      state.data?.submissions.some(({ draft }) => draft?.status === 'WAITING') ? DRAFT_POLL_INTERVAL : false,
  })
}

/** Действие преподавателя на странице проверки. Ответ на любое из них — обновлённая страница. */
export type ReviewAction =
  | { kind: 'requirements'; requirements: Requirement[] }
  | { kind: 'grade'; versionId: number; grade: Grade }
  | { kind: 'reject' | 'prepare'; versionId: number }

export function useReviewAction(labId: number, csrf: Session['csrf']) {
  const queryClient = useQueryClient()
  const headers = withToken(csrf)
  return useMutation({
    mutationFn: (action: ReviewAction) => {
      switch (action.kind) {
        case 'requirements':
          return data(
            client.PUT('/api/labs/{id}/requirements', {
              params: { path: { id: labId } },
              headers,
              body: { requirements: action.requirements },
            }),
          )
        case 'grade':
          return data(
            client.PUT('/api/lab-versions/{id}/grade', {
              params: { path: { id: action.versionId } },
              headers,
              body: action.grade,
            }),
          )
        case 'reject':
          return data(
            client.POST('/api/lab-versions/{id}/draft/rejection', { params: { path: { id: action.versionId } }, headers }),
          )
        case 'prepare':
          return data(client.POST('/api/lab-versions/{id}/draft', { params: { path: { id: action.versionId } }, headers }))
      }
    },
    onSuccess: async (review) => {
      // Опрос, начатый до действия, вернул бы прежнее состояние.
      await queryClient.cancelQueries({ queryKey: ['review', labId] })
      queryClient.setQueryData(['review', labId], review)
    },
  })
}

/** @param id без него запрос не отправляется */
export function useTest(id: number | undefined) {
  return useQuery({
    queryKey: ['test', id],
    queryFn: id === undefined ? skipToken : () => data(client.GET('/api/tests/{id}', { params: { path: { id } } })),
  })
}

export function useStartAttempt(testId: number, csrf: Session['csrf']) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () =>
      done(client.POST('/api/tests/{id}/attempt', { params: { path: { id: testId } }, headers: withToken(csrf) })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['test', testId] }),
  })
}

/** Ответы дальше живут на странице, поэтому попытка читается один раз и после ухода со страницы забывается. */
export function useAttempt(testId: number) {
  return useQuery({
    queryKey: ['attempt', testId],
    queryFn: () => data(client.GET('/api/tests/{id}/attempt', { params: { path: { id: testId } } })),
    staleTime: Infinity,
    gcTime: 0,
  })
}

const SAVE_TIMEOUT = 15_000

/** @param leaving страницу закрывают: запрос должен её пережить */
export const saveAnswers = (attemptId: number, answers: Answer[], csrf: Session['csrf'], leaving: boolean) =>
  done(
    client.PATCH('/api/attempts/{id}/answers', {
      params: { path: { id: attemptId } },
      headers: withToken(csrf),
      body: { answers },
      keepalive: leaving,
      signal: AbortSignal.timeout(SAVE_TIMEOUT),
    }),
  )

/** Завершает попытку. Повторять безопасно: завершённая попытка вернёт тот же результат. */
export function useSubmitAttempt(attempt: Attempt, csrf: Session['csrf']) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (answers: Answer[]) =>
      data(
        client.POST('/api/attempts/{id}/result', {
          params: { path: { id: attempt.id } },
          headers: withToken(csrf),
          body: { answers },
        }),
      ),
    retry: retryFailure,
    onSuccess: (result) => {
      queryClient.setQueryData(['result', attempt.id], result)
      void queryClient.invalidateQueries({ queryKey: ['test', attempt.testId] })
      void queryClient.invalidateQueries({ queryKey: ['course', result.subjectId] })
    },
  })
}

/** @param attemptId без него запрос не отправляется */
export function useResult(attemptId: number | undefined) {
  return useQuery({
    queryKey: ['result', attemptId],
    queryFn:
      attemptId === undefined
        ? skipToken
        : () => data(client.GET('/api/attempts/{id}/result', { params: { path: { id: attemptId } } })),
  })
}
