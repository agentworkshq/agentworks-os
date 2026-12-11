import { Check, Copy, LoaderCircle, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { aiErrorMessage, type SummaryResult } from '../aiApi'

type TaskSummaryCardProps = {
  /** The last summary, or none while the first one is being written or after a refusal. */
  result: SummaryResult | undefined
  pending: boolean
  error: Error | null
  onRegenerate: () => void
}

/** The summary is plain text, written as lines and lists. It is shown to the reader and kept nowhere. */
function plainText(result: SummaryResult) {
  const parts = [result.summary]
  if (result.openQuestions.length > 0) parts.push(`Open questions:\n${result.openQuestions.map((line) => `- ${line}`).join('\n')}`)
  if (result.nextSteps.length > 0) parts.push(`Next steps:\n${result.nextSteps.map((line) => `- ${line}`).join('\n')}`)
  return parts.join('\n\n')
}

/** What the AI wrote about a task, with a label that says so. */
export function TaskSummaryCard({ result, pending, error, onRegenerate }: TaskSummaryCardProps) {
  const [copied, setCopied] = useState(false)

  async function copy() {
    if (!result) return
    try {
      await navigator.clipboard.writeText(plainText(result))
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    } catch {
      toast.error('The summary could not be copied.')
    }
  }

  return (
    <section aria-labelledby="summary-heading" className="space-y-3 rounded-card border bg-card p-4 shadow-card">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 id="summary-heading" className="flex items-center gap-1.5 text-headline-sm">
          <Sparkles aria-hidden className="size-4" />
          Summary
        </h3>
        <span className="rounded-sm bg-info-surface px-2 py-0.5 text-label-sm text-info-surface-foreground">
          AI-generated, check before using
        </span>
      </div>

      {/* Announced politely: that the summary is being written, and that it is ready. */}
      <p role="status" aria-live="polite" className="sr-only">
        {pending ? 'Summarizing the task…' : result ? 'The summary is ready.' : ''}
      </p>

      {error && (
        <p role="alert" className="rounded-lg bg-destructive-surface px-3 py-2 text-body-sm text-destructive-surface-foreground">
          {aiErrorMessage(error)}
        </p>
      )}

      {pending && !result && (
        <p className="flex items-center gap-2 text-body-md text-muted-foreground">
          <LoaderCircle aria-hidden className="size-4 motion-safe:animate-spin" />
          Summarizing…
        </p>
      )}

      {result && (
        <div className="space-y-3">
          <p className="text-body-md whitespace-pre-wrap wrap-anywhere">{result.summary}</p>
          <SummaryList title="Open questions" lines={result.openQuestions} />
          <SummaryList title="Next steps" lines={result.nextSteps} />
          {result.inputTruncated && (
            <p className="text-body-sm text-muted-foreground">
              The task was long, so only part of it was read.
            </p>
          )}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {result && (
          <Button type="button" variant="outline" size="sm" onClick={() => void copy()}>
            {copied ? <Check aria-hidden /> : <Copy aria-hidden />}
            {copied ? 'Copied' : 'Copy'}
          </Button>
        )}
        <Button type="button" variant="outline" size="sm" disabled={pending} onClick={onRegenerate}>
          {pending ? <LoaderCircle aria-hidden className="motion-safe:animate-spin" /> : <Sparkles aria-hidden />}
          Regenerate
        </Button>
      </div>
    </section>
  )
}

function SummaryList({ title, lines }: { title: string; lines: string[] }) {
  if (lines.length === 0) return null
  return (
    <div className="space-y-1">
      <h4 className="text-label-md text-muted-foreground">{title}</h4>
      <ul className="list-disc space-y-1 pl-5 text-body-md">
        {lines.map((line, index) => (
          <li key={index} className="wrap-anywhere">
            {line}
          </li>
        ))}
      </ul>
    </div>
  )
}
