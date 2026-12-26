import { QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiError } from './client'

/** Код 401 означает, что сеанс закончился: дальше только страница входа. */
export function createQueryClient(openLogin: () => void) {
  return new QueryClient({
    queryCache: new QueryCache({
      onError: (error) => {
        if (error instanceof ApiError && error.status === 401) {
          openLogin()
        }
      },
    }),
    defaultOptions: {
      queries: {
        // Повтор поможет при сбое сети или сервера, но не при отказе.
        retry: (count, error) => count < 2 && !(error instanceof ApiError && error.status < 500),
      },
    },
  })
}
