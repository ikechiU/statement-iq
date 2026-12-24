import { useState } from 'react'
import type { Category, Line, Statement } from '@/api'
import { date, money } from '@/lib/format'

const name = (s: Statement) => `${s.bank} ${s.account === 'CHEQUING' ? 'chequing' : 'credit card'}`

interface Props {
  statements: Statement[]
  categories: Category[]
  onCorrect: (line: Line, category: string) => void
}

export function Transactions({ statements, categories, onCorrect }: Props) {
  const [picked, setPicked] = useState(0)
  const [onlyUnknown, setOnlyUnknown] = useState(false)
  const index = Math.min(picked, statements.length - 1)
  const statement = statements[index]
  const unknown = statement.transactions.filter((line) => line.category === 'UNKNOWN').length
  const lines = onlyUnknown ? statement.transactions.filter((line) => line.category === 'UNKNOWN') : statement.transactions

  return (
    <section className="rounded-xl border bg-card p-4 sm:p-6">
      <h2 className="text-lg">Transactions</h2>
      <p className="mt-1 text-sm text-muted-foreground">
        Change a category that is wrong and the score updates. This browser remembers it for the same description next time.
      </p>
      <div className="mt-4 flex flex-wrap items-center gap-4">
        <label className="text-sm">
          <span className="mr-2">Statement</span>
          <select className="rounded-md border border-input bg-card px-2 py-1.5" value={index} onChange={(e) => setPicked(Number(e.target.value))}>
            {statements.map((s, i) => (
              <option key={i} value={i}>
                {name(s)}, {date(s.from)} to {date(s.to)}
              </option>
            ))}
          </select>
        </label>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" checked={onlyUnknown} onChange={(e) => setOnlyUnknown(e.target.checked)} />
          Only not recognized ({unknown})
        </label>
      </div>

      {lines.length === 0 ? (
        <p className="mt-6 text-muted-foreground">{onlyUnknown ? 'Every transaction here is recognized.' : 'This statement has no transactions.'}</p>
      ) : (
        <ul className="mt-4 divide-y">
          {lines.map((line, i) => {
            const text = `${line.kind} ${line.details}`.trim()
            return (
              <li key={i} className="grid grid-cols-[1fr_auto] items-center gap-x-4 gap-y-1 py-3 sm:grid-cols-[7rem_1fr_13rem_7rem]">
                <span className="text-sm text-muted-foreground">{date(line.date)}</span>
                <span className="order-3 col-span-2 min-w-0 break-words sm:order-none sm:col-span-1">{text}</span>
                <select
                  aria-label={`Category of ${text}, ${date(line.date)}`}
                  className={`order-4 col-span-2 w-full rounded-md border px-2 py-1.5 text-sm sm:order-none sm:col-span-1 ${line.category === 'UNKNOWN' ? 'border-transparent bg-warning-bg text-warning-foreground' : 'border-input bg-card'}`}
                  value={line.category}
                  onChange={(e) => onCorrect(line, e.target.value)}
                >
                  {categories.map((c) => (
                    <option key={c.code} value={c.code}>
                      {c.label}
                    </option>
                  ))}
                </select>
                <span className="text-right font-medium tabular-nums">{money(line.amount)}</span>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
