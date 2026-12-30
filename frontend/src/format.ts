const DATE = new Intl.DateTimeFormat('ru-RU', { day: '2-digit', month: '2-digit', year: 'numeric' })
const TIME = new Intl.DateTimeFormat('ru-RU', { hour: '2-digit', minute: '2-digit' })
const SCORE = new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 1 })

// Сервер присылает момент времени, а показывается он по часовому поясу браузера.
export const formatDate = (value: string) => DATE.format(new Date(value))

export const formatDateTime = (value: string) => `${formatDate(value)} ${TIME.format(new Date(value))}`

export const formatScore = (value: number) => SCORE.format(value)
