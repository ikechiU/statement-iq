import { useEffect, useRef, useState } from 'react'
import { assess, getCategories, getSample, getSamplePdf, readStatements, SAMPLE_PDF, type Assessment, type Category, type Line, type Statement } from './api'
import { Result } from './components/Result'
import { ThemeToggle } from './components/ThemeToggle'
import { Transactions } from './components/Transactions'
import { Upload } from './components/Upload'
import { Button } from './components/ui/button'
import { applyCorrections, correct, correctionKey, loadCorrections, namesSomeone, saveCorrections } from './corrections'
import { downloadCsv } from './csv'

const MOST_FILES = 12
const MB = 1024 * 1024
const FEEDBACK_EMAIL = 'hello@ikechi.dev'

const sameStatement = (a: Statement, b: Statement) => a.bank === b.bank && a.account === b.account && a.from === b.from && a.to === b.to

export function App() {
  const [statements, setStatements] = useState<Statement[]>([])
  const [categories, setCategories] = useState<Category[]>([])
  const [result, setResult] = useState<{ assessment: Assessment; band: string } | null>(null)
  const [isSample, setIsSample] = useState(false)
  const [corrections, setCorrections] = useState(loadCorrections)
  const [busy, setBusy] = useState(false)
  const [problems, setProblems] = useState<string[]>([])
  const latest = useRef(0)

  useEffect(() => {
    document.title = statements.length ? 'Your result | Statement IQ' : 'Statement IQ'
  }, [statements.length])

  /** Shows the statements with their score. An answer that a newer request has overtaken is dropped. */
  async function show(next: Statement[]) {
    const request = ++latest.current
    const [scored, known] = await Promise.all([assess(next), categories.length ? categories : getCategories()])
    if (request !== latest.current) return
    setCategories(known)
    setStatements(next)
    setResult(scored)
  }

  async function run(work: () => Promise<void>) {
    setBusy(true)
    setProblems([])
    try {
      await work()
    } catch (error) {
      setProblems((before) => [...before, error instanceof Error ? error.message : 'Something went wrong. Please try again.'])
    } finally {
      setBusy(false)
    }
  }

  /** Sends the files to be read. The sample PDF goes the same way, but is never mixed with someone's own statements. */
  async function read(files: File[], sample = false) {
    if (files.length > MOST_FILES) throw new Error(`Choose up to ${MOST_FILES} files at a time.`)
    if (files.reduce((total, file) => total + file.size, 0) > 4.9 * MB) {
      throw new Error(files.length === 1 ? `${files[0].name} is too large. The limit is 5 MB.` : 'Those files are more than 5 MB together. Add a few at a time.')
    }
    const { statements: found, refused } = await readStatements(files)
    setProblems(refused.map(({ file, reason }) => `${files[file].name}: ${reason}`))
    const all = isSample ? [] : [...statements]
    for (const statement of sample ? found : applyCorrections(found, corrections)) {
      if (all.some((other) => sameStatement(other, statement))) {
        setProblems((before) => [...before, `${statement.bank}, ${statement.from} to ${statement.to}, is already here.`])
      } else all.push(statement)
    }
    if (found.length > 0) {
      await show(all)
      setIsSample(sample)
    }
  }

  const upload = (files: File[]) => {
    if (files.length > 0) void run(() => read(files))
  }

  const readSamplePdf = () => void run(async () => read([await getSamplePdf()], true))

  const trySample = () =>
    void run(async () => {
      await show(await getSample())
      setIsSample(true)
    })

  const recategorize = (line: Line, category: string) => {
    if (!isSample && namesSomeone(line)) {
      const next = { ...corrections, [correctionKey(line)]: category }
      setCorrections(next)
      saveCorrections(next)
    }
    void run(() => show(correct(statements, line, category)))
  }

  const startOver = () => {
    latest.current++
    setStatements([])
    setResult(null)
    setProblems([])
    setIsSample(false)
  }

  const forget = () => {
    setCorrections({})
    saveCorrections({})
  }

  const remembered = Object.keys(corrections).length

  return (
    <div className="mx-auto max-w-5xl px-4 pb-16">
      <header className="flex items-center justify-between py-5">
        <span className="inline-flex items-center gap-2 font-heading text-xl font-semibold">
          <img src="/favicon.svg" alt="" className="size-7" />
          Statement IQ
        </span>
        <ThemeToggle />
      </header>

      <main className="space-y-6">
        {result ? (
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h1 className="text-3xl">{isSample ? 'A sample result' : 'Your result'}</h1>
            <div className="flex flex-wrap gap-2">
              <Upload compact busy={busy} onFiles={upload} />
              <Button variant="outline" onClick={() => downloadCsv(statements, categories, isSample ? 'statement-iq-sample.csv' : 'statement-iq.csv')}>
                Download CSV
              </Button>
              <Button variant="outline" onClick={startOver}>
                Start over
              </Button>
            </div>
          </div>
        ) : (
          <>
            <div className="max-w-2xl pt-6">
              <h1 className="text-4xl sm:text-5xl">See what your bank statements say you can afford</h1>
              <p className="mt-4 text-lg text-muted-foreground">
                Add your PDF statements. Every transaction is sorted by fixed rules, every balance is checked, and every point of the score is explained.
              </p>
            </div>
            <Upload busy={busy} onFiles={upload} />
            <p>
              No statement to hand?{' '}
              <button type="button" className="font-medium text-brand underline underline-offset-4 disabled:opacity-60" disabled={busy} onClick={trySample}>
                Try it with a made-up person
              </button>
            </p>
            <div className="rounded-xl border bg-card p-5">
              <h2 className="text-lg">Or test the PDF reading with our sample</h2>
              <p className="mt-2 text-sm text-muted-foreground">
                A made-up one-page statement. It is read and checked like a real one. Look at it first, or save it and add it yourself.
              </p>
              <div className="mt-4 flex flex-wrap items-center gap-x-5 gap-y-3">
                <Button variant="outline" disabled={busy} onClick={readSamplePdf}>
                  Read the sample PDF
                </Button>
                <a className="font-medium text-brand underline underline-offset-4" href={SAMPLE_PDF} target="_blank" rel="noopener">
                  Preview it<span className="sr-only"> (opens in a new tab)</span>
                </a>
                <a className="font-medium text-brand underline underline-offset-4" href={SAMPLE_PDF} download="sample-statement.pdf">
                  Download it
                </a>
              </div>
            </div>
          </>
        )}

        <div role="alert">
          {problems.length > 0 && (
            <ul className="space-y-1 rounded-lg bg-warning-bg p-4 text-warning-foreground">
              {problems.map((problem, i) => (
                <li key={i} className="break-words">
                  {problem}
                </li>
              ))}
            </ul>
          )}
        </div>

        {result ? (
          <>
            {isSample && <p className="text-muted-foreground">This person and their statements are made up.</p>}
            <Result assessment={result.assessment} band={result.band} />
            <Transactions statements={statements} categories={categories} onCorrect={recategorize} />
          </>
        ) : (
          <div className="grid gap-4 sm:grid-cols-3">
            <Point title="Nothing is stored">Your PDF is read in memory and dropped. There is no account and no database, and closing the page clears the result. Download a CSV if you want to keep it.</Point>
            <Point title="No AI reads it">Fixed rules do the work, so the same statement always gives the same answer.</Point>
            <Point title="Three banks so far">Scotiabank and Tangerine chequing, and CIBC credit cards. Use the original PDF from online banking, not a scan.</Point>
          </div>
        )}

        {remembered > 0 && (
          <p className="text-sm text-muted-foreground">
            This browser remembers {remembered} category {remembered === 1 ? 'correction' : 'corrections'}, with the descriptions they apply to.{' '}
            <button type="button" className="underline underline-offset-4" onClick={forget}>
              Forget them
            </button>
          </p>
        )}
      </main>

      <footer className="mt-10 border-t pt-6 text-sm text-muted-foreground">
        <p>
          Noticed something wrong, or have a suggestion? Email{' '}
          <a className="font-medium text-brand underline underline-offset-4" href={`mailto:${FEEDBACK_EMAIL}?subject=Statement%20IQ%20feedback`}>
            {FEEDBACK_EMAIL}
          </a>
          . Please describe it in words, and don't attach your statement or include account numbers.
        </p>
      </footer>
    </div>
  )
}

function Point({ title, children }: { title: string; children: string }) {
  return (
    <div className="rounded-xl border bg-card p-5">
      <h2 className="text-lg">{title}</h2>
      <p className="mt-2 text-sm text-muted-foreground">{children}</p>
    </div>
  )
}
