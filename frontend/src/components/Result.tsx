import type { Assessment } from '@/api'
import { money } from '@/lib/format'

export function Result({ assessment, band }: { assessment: Assessment; band: string }) {
  const { score, reasons, notes } = assessment
  const figures = [
    ['Income', assessment.income],
    ['Spending', assessment.spending],
    ['Loan payments, part of spending', assessment.debtPayments],
  ] as const
  return (
    <section aria-label="Affordability" className="grid gap-4 md:grid-cols-2">
      <div className="rounded-xl bg-panel p-6 text-panel-foreground">
        <h2 className="text-lg">Affordability</h2>
        {score !== null && (
          <p className="mt-2 font-heading text-6xl font-semibold">
            {score}
            <span className="text-xl font-normal opacity-80"> out of 100</span>
          </p>
        )}
        <p className="mt-1 text-2xl text-accent">{band}</p>
        {score !== null && (
          <div aria-hidden="true" className="mt-4 h-2 overflow-hidden rounded-full bg-white/15">
            <div className="h-full rounded-full bg-accent" style={{ width: `${score}%` }} />
          </div>
        )}
        <p className="mt-4 text-sm opacity-80">A guide with limits we chose. It is not a credit score or a lending decision.</p>
      </div>

      <div className="rounded-xl border bg-card p-6">
        <h2 className="text-lg">An average month</h2>
        <dl className="mt-3 space-y-2">
          {figures.map(([label, amount]) => (
            <div key={label} className="flex justify-between gap-4">
              <dt className="text-muted-foreground">{label}</dt>
              <dd className="font-medium tabular-nums">{money(amount)}</dd>
            </div>
          ))}
          <div className="flex justify-between gap-4 border-t pt-2">
            <dt className="text-muted-foreground">Owed on credit cards now</dt>
            <dd className="font-medium tabular-nums">{money(assessment.cardDebt)}</dd>
          </div>
        </dl>
      </div>

      <div className="rounded-xl border bg-card p-6">
        <h2 className="text-lg">What lowered the score</h2>
        {reasons.length === 0 ? (
          <p className="mt-3 text-muted-foreground">{score === null ? 'There is no score yet.' : 'Nothing. No points were lost.'}</p>
        ) : (
          <ul className="mt-3 space-y-2">
            {reasons.map((reason) => (
              <li key={reason.text} className="flex justify-between gap-4">
                <span>{reason.text}</span>
                {score !== null && <span className="whitespace-nowrap font-medium text-destructive tabular-nums">−{reason.points}</span>}
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="rounded-xl border bg-card p-6">
        <h2 className="text-lg">Before you rely on this</h2>
        {notes.length === 0 ? (
          <p className="mt-3 text-muted-foreground">Nothing to add.</p>
        ) : (
          <ul className="mt-3 list-disc space-y-2 pl-5 text-sm">
            {notes.map((note) => (
              <li key={note}>{note}</li>
            ))}
          </ul>
        )}
      </div>
    </section>
  )
}
