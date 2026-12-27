import { Fragment, type MouseEvent } from 'react'
import { flushSync } from 'react-dom'
import type { Answer, Question } from '../api/client'

interface Props {
  question: Question
  answer: Answer
  onChange: (changes: Partial<Answer>) => void
}

/** Поле ответа для вида вопроса. Перебор полный: для нового вида код не соберётся, пока поля для него нет. */
export function AnswerInput(props: Props) {
  const { question, answer, onChange } = props

  switch (question.type) {
    case 'SINGLE':
      return question.options.map(({ id, text }) => (
        <Choice
          key={id}
          type="radio"
          name={`question-${question.answerId}`}
          label={text}
          checked={answer.selectedOptionIds.includes(id)}
          onChange={() => onChange({ selectedOptionIds: [id] })}
        />
      ))
    case 'MULTIPLE':
      return question.options.map(({ id, text }) => (
        <Choice
          key={id}
          type="checkbox"
          label={text}
          checked={answer.selectedOptionIds.includes(id)}
          onChange={(checked) =>
            onChange({
              selectedOptionIds: checked
                ? [...answer.selectedOptionIds, id]
                : answer.selectedOptionIds.filter((other) => other !== id),
            })
          }
        />
      ))
    case 'TRUE_FALSE':
      return ['true', 'false'].map((value) => (
        <Choice
          key={value}
          type="radio"
          name={`question-${question.answerId}`}
          label={value === 'true' ? 'Верно' : 'Неверно'}
          checked={answer.text === value}
          onChange={() => onChange({ text: value })}
        />
      ))
    case 'SHORT_ANSWER':
    case 'NUMERIC': {
      const numeric = question.type === 'NUMERIC'
      return (
        <input
          type="text"
          className="form-control form-control-lg"
          autoComplete="off"
          aria-label="Ваш ответ"
          inputMode={numeric ? 'decimal' : 'text'}
          placeholder={numeric ? 'Введите число' : 'Введите ответ'}
          value={answer.text ?? ''}
          onChange={(event) => onChange({ text: event.target.value })}
        />
      )
    }
    case 'MATCHING':
      return question.items.map((item) => (
        <label key={item.id} className="row align-items-center mb-3">
          <span className="col-sm-6 fs-5">{item.text}</span>
          <span className="col-sm-6">
            <select
              className="form-select"
              value={answer.pairs[item.id] ?? ''}
              onChange={(event) => onChange({ pairs: { ...answer.pairs, [item.id]: event.target.value } })}
            >
              <option value="">Выберите…</option>
              {question.options.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.text}
                </option>
              ))}
            </select>
          </span>
        </label>
      ))
    case 'ORDERING':
      return <Ordering {...props} />
    case 'GAP_FILL':
      return (
        <div className="fs-5 lh-lg" style={{ whiteSpace: 'pre-wrap' }}>
          {question.fragments.map((fragment, index) => (
            <Fragment key={index}>
              {fragment}
              {index < answer.gaps.length && (
                <input
                  type="text"
                  className="form-control d-inline-block w-auto mx-1"
                  autoComplete="off"
                  aria-label={`Пропуск ${index + 1}`}
                  value={answer.gaps[index]}
                  onChange={(event) => onChange({ gaps: answer.gaps.with(index, event.target.value) })}
                />
              )}
            </Fragment>
          ))}
        </div>
      )
    case 'OPEN':
      return (
        <textarea
          className="form-control"
          rows={5}
          aria-label="Ваш ответ"
          placeholder="Напишите развёрнутый ответ"
          value={answer.text ?? ''}
          onChange={(event) => onChange({ text: event.target.value })}
        />
      )
    default:
      return question.type satisfies never
  }
}

function Choice(props: {
  type: 'radio' | 'checkbox'
  name?: string
  label: string
  checked: boolean
  onChange: (checked: boolean) => void
}) {
  return (
    <label className="form-check fs-5 mb-2">
      <input
        className="form-check-input"
        type={props.type}
        name={props.name}
        checked={props.checked}
        onChange={(event) => props.onChange(event.target.checked)}
      />
      {props.label}
    </label>
  )
}

function Ordering({ question, answer, onChange }: Props) {
  const ids = answer.selectedOptionIds
  const texts = new Map(question.options.map(({ id, text }) => [id, text]))

  function move(event: MouseEvent<HTMLButtonElement>, index: number, target: number) {
    const button = event.currentTarget
    const moved = ids.toSpliced(index, 1).toSpliced(target, 0, ids[index]!)
    flushSync(() => onChange({ selectedOptionIds: moved }))
    // После перемещения фокус теряется, а у крайнего элемента кнопка выключена.
    const other = button.parentElement?.querySelector<HTMLButtonElement>('button:enabled')
    ;(button.disabled ? other : button)?.focus()
  }

  return (
    <ol className="list-group">
      {ids.map((id, index) => (
        <li key={id} className="list-group-item d-flex align-items-center">
          <span className="text-muted me-2">{index + 1}.</span>
          <span className="fs-5 me-auto">{texts.get(id)}</span>
          <button
            type="button"
            className="btn btn-sm btn-outline-secondary ms-2"
            aria-label={`Поднять: ${texts.get(id)}`}
            disabled={index === 0}
            onClick={(event) => move(event, index, index - 1)}
          >
            ↑
          </button>
          <button
            type="button"
            className="btn btn-sm btn-outline-secondary ms-1"
            aria-label={`Опустить: ${texts.get(id)}`}
            disabled={index === ids.length - 1}
            onClick={(event) => move(event, index, index + 1)}
          >
            ↓
          </button>
        </li>
      ))}
    </ol>
  )
}
