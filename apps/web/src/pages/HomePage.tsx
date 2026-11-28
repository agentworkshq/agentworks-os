import { useQuery } from '@tanstack/react-query'
import { Button } from '@/components/ui/button'
import { fetchHealth } from '@/lib/health'

export function HomePage() {
  const { data, isPending, isError, isFetching, refetch } = useQuery({
    queryKey: ['health'],
    queryFn: ({ signal }) => fetchHealth(signal),
    retry: false,
  })

  let status = data?.status
  if (isPending) status = 'Checking…'
  if (isError) status = 'Unreachable'

  return (
    <main className="flex min-h-svh flex-col items-center justify-center gap-4 p-6">
      <h1 className="text-2xl font-semibold">AgentWorks OS</h1>
      <p role="status" className="text-muted-foreground">
        API status: <span className="font-medium text-foreground">{status}</span>
      </p>
      <Button variant="outline" disabled={isFetching} onClick={() => void refetch()}>
        Check again
      </Button>
    </main>
  )
}
