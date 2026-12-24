import type { Line, Statement } from './api'
import { applyCorrections, correct, correctionKey, loadCorrections, namesSomeone, saveCorrections } from './corrections'

const line = (kind: string, details: string, amount = -10, category = 'UNKNOWN'): Line => ({ date: '2026-01-05', kind, details, amount, balance: null, category })
const statement = (...transactions: Line[]): Statement => ({ bank: 'Scotiabank', account: 'CHEQUING', from: '2026-01-01', to: '2026-01-31', opening: 0, closing: 0, transactions })
const categories = (statements: Statement[]) => statements.flatMap((s) => s.transactions.map((l) => l.category))

test('the same merchant matches whatever its store or reference number', () => {
  expect(correctionKey(line('Point of sale purchase', 'Fictional Gym #12'))).toBe(correctionKey(line('Point of sale purchase', 'Fictional Gym #9912')))
  expect(correctionKey(line('Refund', 'Gym', 10))).not.toBe(correctionKey(line('Refund', 'Gym', -10)))
})

test('a correction reaches the same merchant in every statement', () => {
  const gym = line('Purchase', 'Fictional Gym #1')
  const statements = [statement(gym, line('Purchase', 'Other Place')), statement(line('Purchase', 'Fictional Gym #2'))]
  expect(categories(correct(statements, gym, 'HEALTH'))).toEqual(['HEALTH', 'UNKNOWN', 'HEALTH'])
})

test('a line that names nobody is corrected alone', () => {
  const rent = line('Withdrawal', '10020030 Free Interac E-Transfer', -900, 'E_TRANSFER_OUT')
  const friend = line('Withdrawal', '10020031 Free Interac E-Transfer', -20, 'E_TRANSFER_OUT')
  expect(categories(correct([statement(rent, friend)], rent, 'HOUSING'))).toEqual(['HOUSING', 'E_TRANSFER_OUT'])
  expect(namesSomeone(line('Deposit', ''))).toBe(false)
  expect(namesSomeone(line('INTERAC e-Transfer To: Sam Okafor', ''))).toBe(true)
})

test('saved corrections apply to new statements, and damaged storage is ignored', () => {
  saveCorrections({ [correctionKey(line('Purchase', 'Fictional Gym'))]: 'HEALTH' })
  expect(categories(applyCorrections([statement(line('Purchase', 'Fictional Gym #77'))], loadCorrections()))).toEqual(['HEALTH'])
  localStorage.setItem('statementiq.corrections', '{broken')
  expect(loadCorrections()).toEqual({})
  saveCorrections({})
  expect(localStorage.length).toBe(0)
})
