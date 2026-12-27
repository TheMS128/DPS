import type { Answer, Question } from '../api/client'

/** Ответ, с которого начинается страница: сохранённый раньше или пустой. */
export function initialAnswer({ type, options, fragments, saved }: Question): Answer {
  return {
    ...saved,
    // Порядок вариантов и есть ответ, даже если студент ничего не переставлял.
    selectedOptionIds: type === 'ORDERING' ? options.map(({ id }) => id) : saved.selectedOptionIds,
    gaps: fragments.slice(1).map((_, index) => saved.gaps[index] ?? ''),
  }
}

/** Заполнен ли ответ целиком. */
export function isAnswered({ type, items }: Question, answer: Answer) {
  switch (type) {
    case 'SINGLE':
    case 'MULTIPLE':
      return answer.selectedOptionIds.length > 0
    case 'ORDERING':
      return true
    case 'MATCHING':
      return items.every(({ id }) => answer.pairs[id])
    case 'GAP_FILL':
      return answer.gaps.every((gap) => gap.trim())
    default:
      return Boolean(answer.text?.trim())
  }
}
