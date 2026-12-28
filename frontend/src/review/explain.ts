import { ApiError } from '../api/client'

export function explain(error: Error) {
  if (error instanceof ApiError) {
    if (error.detail) {
      return error.detail
    }
    if (error.status === 401) {
      return 'Сеанс закончился. Войдите снова и повторите.'
    }
    if (error.status === 403) {
      return 'У вас больше нет прав на эту работу.'
    }
  }
  return 'Не удалось сохранить. Проверьте соединение и попробуйте ещё раз.'
}
