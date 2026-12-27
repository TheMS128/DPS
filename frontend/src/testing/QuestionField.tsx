import type { Answer, Question } from '../api/client'
import { AnswerInput } from './AnswerInput'

interface Props {
  number: number
  question: Question
  answer: Answer
  onChange: (answer: Answer) => void
}

export function QuestionField({ number, question, answer, onChange }: Props) {
  return (
    <fieldset className="mb-5">
      <legend className="float-none h5 fw-bold mb-2">
        <span className="text-muted">{number}.</span> {question.text}
      </legend>
      <div className="small text-muted mb-3">
        {[
          `${question.points} б.`,
          question.type === 'MULTIPLE' && 'можно выбрать несколько ответов',
          question.type === 'ORDERING' && 'расставьте по порядку кнопками со стрелками',
          question.type === 'OPEN' && 'ответ проверяет ИИ, отвечайте своими словами',
        ]
          .filter(Boolean)
          .join(' · ')}
      </div>
      <AnswerInput question={question} answer={answer} onChange={(changes) => onChange({ ...answer, ...changes })} />
    </fieldset>
  )
}
