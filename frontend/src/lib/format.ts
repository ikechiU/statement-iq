const cad = new Intl.NumberFormat('en-CA', { style: 'currency', currency: 'CAD' })
const day = new Intl.DateTimeFormat('en-CA', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' })

export const money = (amount: number) => cad.format(amount)

/** "2026-11-04" as a day, not a moment, so no time zone can move it. */
export const date = (iso: string) => day.format(new Date(`${iso}T00:00:00Z`))
