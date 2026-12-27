import { skipToken, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import createClient from 'openapi-fetch'
import type { components, paths } from './schema'

export type Session = components['schemas']['SessionDto']
export type Course = components['schemas']['CourseDto']
export type Lab = components['schemas']['LabPageDto']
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

/** Возвращает данные ответа. Остальные коды — ошибка, её обработает запрос, который ждал данные. */
async function data<T>(call: Promise<{ data?: T; error?: unknown; response: Response }>): Promise<T> {
  const { data, error, response } = await call
  if (!response.ok || data === undefined) {
    throw new ApiError(response.status, detailOf(error))
  }
  return data
}

/** Текст из ответа ProblemDetail. */
function detailOf(error: unknown) {
  if (typeof error === 'object' && error !== null && 'detail' in error && typeof error.detail === 'string') {
    return error.detail
  }
  return undefined
}

export function useSession() {
  return useQuery({ queryKey: ['session'], queryFn: () => data(client.GET('/api/session')), staleTime: Infinity })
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
          headers: { [csrf.headerName]: csrf.token },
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
