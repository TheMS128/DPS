import { useQuery } from '@tanstack/react-query'
import createClient from 'openapi-fetch'
import type { components, paths } from './schema'

export type Session = components['schemas']['SessionDto']
export type Course = components['schemas']['CourseDto']
export type SubjectCard = components['schemas']['SubjectCardDto']

const client = createClient<paths>({
  baseUrl: window.location.origin,
  fetch: (request) => fetch(request),
})

export class ApiError extends Error {
  readonly status: number

  constructor(status: number) {
    super(`Сервер ответил кодом ${status}`)
    this.status = status
  }
}

/** Возвращает данные ответа. Остальные коды — ошибка, её обработает запрос, который ждал данные. */
async function data<T>(call: Promise<{ data?: T; response: Response }>): Promise<T> {
  const { data, response } = await call
  if (!response.ok || data === undefined) {
    throw new ApiError(response.status)
  }
  return data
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
