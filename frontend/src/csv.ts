import type { Category, Statement } from './api'

const HEADINGS = ['Bank', 'Account', 'Date', 'Description', 'Category', 'Amount', 'Balance']

/** Text from a statement. A spreadsheet would run a cell that starts like a formula, so those get a quote first. */
function text(value: string): string {
  const safe = /^[=+\-@\t\r]/.test(value) ? `'${value}` : value
  return /[",\r\n]/.test(safe) ? `"${safe.replaceAll('"', '""')}"` : safe
}

const amount = (value: number | null) => (value === null ? '' : value.toFixed(2))

/** Every transaction, with the categories as they are on screen. */
export function toCsv(statements: Statement[], categories: Category[]): string {
  const labels = new Map(categories.map((c) => [c.code, c.label]))
  const rows = statements.flatMap((s) =>
    s.transactions.map((line) => [
      text(s.bank),
      s.account === 'CHEQUING' ? 'Chequing' : 'Credit card',
      line.date,
      text(`${line.kind} ${line.details}`.trim()),
      text(labels.get(line.category) ?? line.category),
      amount(line.amount),
      amount(line.balance),
    ]),
  )
  return [HEADINGS, ...rows].map((row) => row.join(',') + '\r\n').join('')
}

/** Made and saved in the browser; nothing is sent. The first character tells Excel the text is UTF-8. */
export function downloadCsv(statements: Statement[], categories: Category[], name: string) {
  const url = URL.createObjectURL(new Blob(['\uFEFF', toCsv(statements, categories)], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = name
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
