import type { Line, Statement } from './api'

/** Categories the visitor corrected, by description. Kept in this browser only. */
export type Corrections = Record<string, string>

const KEY = 'statementiq.corrections'

/** A description without its reference and store numbers, so the same merchant matches next month. */
export function correctionKey(line: Line): string {
  const words = `${line.kind} ${line.details}`.toUpperCase().replace(/[#\d]+/g, ' ').replace(/\s+/g, ' ').trim()
  return `${line.amount < 0 ? 'out' : 'in'}:${words}`
}

/**
 * Whether a correction should reach every line worded the same. "Deposit" alone, or an e-Transfer that names
 * nobody, could be anything, so there only the one line changes.
 */
export function namesSomeone(line: Line): boolean {
  const words = correctionKey(line).split(':').slice(1).join(':')
  if (/E-?TRANSFER/.test(words)) return /\b(TO|FROM): \S/.test(words)
  return words.includes(' ')
}

export function correct(statements: Statement[], chosen: Line, category: string): Statement[] {
  const key = correctionKey(chosen)
  const everywhere = namesSomeone(chosen)
  return change(statements, (line) => (line === chosen || (everywhere && correctionKey(line) === key) ? category : line.category))
}

export function applyCorrections(statements: Statement[], corrections: Corrections): Statement[] {
  return change(statements, (line) => (Object.hasOwn(corrections, correctionKey(line)) ? corrections[correctionKey(line)] : line.category))
}

function change(statements: Statement[], category: (line: Line) => string): Statement[] {
  return statements.map((statement) => ({
    ...statement,
    transactions: statement.transactions.map((line) => ({ ...line, category: category(line) })),
  }))
}

export function loadCorrections(): Corrections {
  try {
    const saved: unknown = JSON.parse(localStorage.getItem(KEY) ?? '{}')
    return saved && typeof saved === 'object' && !Array.isArray(saved) ? (saved as Corrections) : {}
  } catch {
    return {}
  }
}

export function saveCorrections(corrections: Corrections) {
  try {
    if (Object.keys(corrections).length === 0) localStorage.removeItem(KEY)
    else localStorage.setItem(KEY, JSON.stringify(corrections))
  } catch {
    // Storage is blocked: corrections last until the page is closed.
  }
}
