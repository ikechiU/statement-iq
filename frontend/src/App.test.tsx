import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App } from './App'
import type { Statement } from './api'

const gym: Statement = {
  bank: 'Scotiabank',
  account: 'CHEQUING',
  from: '2026-01-01',
  to: '2026-01-31',
  opening: 100,
  closing: 60,
  transactions: [{ date: '2026-01-05', kind: 'Purchase', details: 'Fictional Gym #1', amount: -40, balance: 60, category: 'UNKNOWN' }],
}
let sent: Statement[][]

beforeEach(() => {
  sent = []
  localStorage.clear()
  vi.stubGlobal('fetch', async (url: string, init?: RequestInit) => {
    if (url === '/api/categories') return Response.json([{ code: 'UNKNOWN', label: 'Not recognized' }, { code: 'HEALTH', label: 'Health' }])
    if (url === '/api/sample') return Response.json([gym])
    if (url === '/api/statements') {
      const files = (init!.body as FormData).getAll('files') as File[]
      return Response.json({
        statements: files.some((f) => f.name === 'good.pdf') ? [gym] : [],
        refused: files.flatMap((f, file) => (f.name === 'good.pdf' ? [] : [{ file, reason: 'This is not a layout we can read yet.' }])),
      })
    }
    sent.push(JSON.parse(init!.body as string).statements)
    return Response.json({ assessment: { income: 0, spending: 40, debtPayments: 0, cardDebt: 0, score: 90, reasons: [{ text: 'A reason', points: 10 }], notes: [] }, band: 'Comfortable' })
  })
})
afterEach(() => vi.unstubAllGlobals())

const pdf = (name: string) => new File(['x'], name, { type: 'application/pdf' })

test('shows the score, names a refused file, and rescored with a remembered correction', async () => {
  const user = userEvent.setup()
  render(<App />)
  await user.upload(screen.getByTestId('files'), [pdf('good.pdf'), pdf('other.pdf')])

  expect(await screen.findByText('Comfortable')).toBeInTheDocument()
  expect(screen.getByRole('alert')).toHaveTextContent('other.pdf: This is not a layout we can read yet.')

  await user.selectOptions(screen.getByRole('combobox', { name: /Fictional Gym/ }), 'HEALTH')
  await waitFor(() => expect(sent.at(-1)![0].transactions[0].category).toBe('HEALTH'))
  expect(await screen.findByText(/remembers 1 category correction/)).toBeInTheDocument()

  await user.click(screen.getByRole('button', { name: 'Start over' }))
  await user.upload(screen.getByTestId('files'), pdf('good.pdf'))
  await screen.findByText('Comfortable')
  expect(sent.at(-1)![0].transactions[0].category).toBe('HEALTH')
})

test('the same statement twice is not added again', async () => {
  const user = userEvent.setup()
  render(<App />)
  await user.upload(screen.getByTestId('files'), pdf('good.pdf'))
  await screen.findByText('Comfortable')
  await user.upload(screen.getByTestId('files'), pdf('good.pdf'))

  await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('is already here'))
  expect(sent.at(-1)).toHaveLength(1)
})

test('corrections to the sample are not remembered', async () => {
  const user = userEvent.setup()
  render(<App />)
  await user.click(screen.getByRole('button', { name: /made-up person/ }))
  await user.selectOptions(await screen.findByRole('combobox', { name: /Fictional Gym/ }), 'HEALTH')

  await waitFor(() => expect(sent.at(-1)![0].transactions[0].category).toBe('HEALTH'))
  expect(localStorage.length).toBe(0)
})

test('files over 5 MB together are not sent', async () => {
  const user = userEvent.setup()
  render(<App />)
  const half = (name: string) => new File([new Uint8Array(2.6 * 1024 * 1024)], name, { type: 'application/pdf' })
  await user.upload(screen.getByTestId('files'), [half('good.pdf'), half('other.pdf')])

  expect(await screen.findByText(/more than 5 MB together/)).toBeInTheDocument()
  expect(sent).toHaveLength(0)
})

test('feedback goes by email, from the start page and from a result', async () => {
  const user = userEvent.setup()
  render(<App />)
  const link = () => screen.getByRole('link', { name: 'hello@ikechi.dev' })
  expect(link()).toHaveAttribute('href', 'mailto:hello@ikechi.dev?subject=Statement%20IQ%20feedback')

  await user.upload(screen.getByTestId('files'), pdf('good.pdf'))
  await screen.findByText('Comfortable')
  expect(link()).toBeInTheDocument()
})

test('the sample PDF can be read, previewed or downloaded, and is not mixed with a real statement', async () => {
  const user = userEvent.setup()
  const original = fetch
  vi.stubGlobal('fetch', async (url: string, init?: RequestInit) => {
    if (url === '/api/sample.pdf') return new Response('x')
    if (url === '/api/statements' && ((init!.body as FormData).get('files') as File).name === 'sample-statement.pdf') {
      return Response.json({ statements: [{ ...gym, from: '2025-01-01', to: '2025-01-31' }], refused: [] })
    }
    return original(url, init)
  })
  render(<App />)
  expect(screen.getByRole('link', { name: /Preview it/ })).toHaveAttribute('target', '_blank')
  expect(screen.getByRole('link', { name: 'Download it' })).toHaveAttribute('download', 'sample-statement.pdf')

  await user.click(screen.getByRole('button', { name: 'Read the sample PDF' }))
  expect(await screen.findByRole('heading', { name: 'A sample result' })).toBeInTheDocument()

  await user.upload(screen.getByTestId('files'), pdf('good.pdf'))
  expect(await screen.findByRole('heading', { name: 'Your result' })).toBeInTheDocument()
  expect(sent.at(-1)).toHaveLength(1)
})
