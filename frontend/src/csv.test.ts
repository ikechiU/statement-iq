import type { Line, Statement } from './api'
import { toCsv } from './csv'

const line = (details: string, amount: number, balance: number | null): Line => ({ date: '2026-01-05', kind: 'Purchase', details, amount, balance, category: 'HEALTH' })
const statement = (account: Statement['account'], ...transactions: Line[]): Statement => ({ bank: 'CIBC', account, from: '2026-01-01', to: '2026-01-31', opening: 0, closing: 0, transactions })

test('lists every transaction of every statement, with the category as shown', () => {
  const csv = toCsv([statement('CHEQUING', line('Gym', -1040.5, 60)), statement('CREDIT_CARD', line('Gym', 12, null))], [{ code: 'HEALTH', label: 'Health' }])
  expect(csv).toBe(
    'Bank,Account,Date,Description,Category,Amount,Balance\r\n' +
      'CIBC,Chequing,2026-01-05,Purchase Gym,Health,-1040.50,60.00\r\n' +
      'CIBC,Credit card,2026-01-05,Purchase Gym,Health,12.00,\r\n',
  )
})

test('commas and quotes stay in one cell, and a formula is not run', () => {
  const formula = { ...line('', -1, null), kind: '=HYPERLINK("x")' }
  const csv = toCsv([statement('CHEQUING', line('Gym, "Main" St', -1, null), formula)], [])
  expect(csv).toContain('"Purchase Gym, ""Main"" St",HEALTH')
  expect(csv).toContain(`"'=HYPERLINK(""x"")"`)
})
