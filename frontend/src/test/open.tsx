import { QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { vi } from 'vitest'
import type { Session } from '../api/client'
import { createQueryClient } from '../api/queryClient'
import { App } from '../App'

export function session(role: Session['role']): Session {
  return {
    email: 'user@test.com',
    fullName: 'Пользователь',
    role,
    group: null,
    csrf: { headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'secret' },
  }
}

/** Открывает страницу. Ответ задаётся данными, числом — кодом ошибки — или готовым Response. */
export function open(responses: Record<string, unknown>, page = '/subjects') {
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
