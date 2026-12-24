export interface Line {
  date: string
  kind: string
  details: string
  amount: number
  balance: number | null
  category: string
}

export interface Statement {
  bank: string
  account: 'CHEQUING' | 'CREDIT_CARD'
  from: string
  to: string
  opening: number
  closing: number
  transactions: Line[]
}

export interface Assessment {
  income: number
  spending: number
  debtPayments: number
  cardDebt: number
  score: number | null
  reasons: { text: string; points: number }[]
  notes: string[]
}

export interface Category {
  code: string
  label: string
}

export interface Upload {
  statements: Statement[]
  refused: { file: number; reason: string }[]
}

async function request(path: string, init?: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(`/api${path}`, init)
  } catch {
    throw new Error('We could not reach the server. Check your connection and try again.')
  }
  if (response.status === 413) throw new Error('Those files are too large. Add up to 5 MB at a time.')
  if (response.status === 429) throw new Error('That was a lot of requests at once. Wait a minute and try again.')
  if (response.status === 503) throw new Error('The server is busy. Please try again in a minute.')
  if (!response.ok) throw new Error('Something went wrong on our side. Please try again.')
  return response
}

const call = async <T>(path: string, init?: RequestInit) => (await request(path, init)).json() as Promise<T>

export function readStatements(files: File[]) {
  const body = new FormData()
  files.forEach((file) => body.append('files', file))
  return call<Upload>('/statements', { method: 'POST', body })
}

export const assess = (statements: Statement[]) =>
  call<{ assessment: Assessment; band: string }>('/assessment', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ statements }),
  })

export const getSample = () => call<Statement[]>('/sample')
export const SAMPLE_PDF = '/api/sample.pdf'
export const getSamplePdf = async () =>
  new File([await (await request('/sample.pdf')).blob()], 'sample-statement.pdf', { type: 'application/pdf' })
export const getCategories = () => call<Category[]>('/categories')
