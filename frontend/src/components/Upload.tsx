import { useRef, useState } from 'react'
import { FileUp } from 'lucide-react'
import { Button } from './ui/button'

export function Upload({ busy, onFiles, compact = false }: { busy: boolean; onFiles: (files: File[]) => void; compact?: boolean }) {
  const input = useRef<HTMLInputElement>(null)
  const [over, setOver] = useState(false)

  return (
    <div
      onDragOver={(e) => {
        e.preventDefault()
        setOver(true)
      }}
      onDragLeave={() => setOver(false)}
      onDrop={(e) => {
        e.preventDefault()
        setOver(false)
        if (!busy) onFiles([...e.dataTransfer.files])
      }}
      className={compact ? '' : `rounded-xl border-2 border-dashed p-8 text-center ${over ? 'border-brand bg-muted' : 'border-input bg-card'}`}
    >
      {!compact && (
        <>
          <FileUp aria-hidden="true" className="mx-auto size-8 text-brand" />
          <p className="mt-3 text-muted-foreground">Drop your PDF statements here, or</p>
        </>
      )}
      <Button className={compact ? '' : 'mt-3'} variant={compact ? 'outline' : undefined} disabled={busy} onClick={() => input.current?.click()}>
        {busy ? 'Reading…' : compact ? 'Add statements' : 'Choose statements'}
      </Button>
      <input
        ref={input}
        type="file"
        accept="application/pdf,.pdf"
        multiple
        hidden
        data-testid="files"
        onChange={(e) => {
          onFiles([...(e.target.files ?? [])])
          e.target.value = '' // so the same file can be chosen again
        }}
      />
    </div>
  )
}
