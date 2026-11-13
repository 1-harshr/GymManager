import { lazy, Suspense, useState, type ReactNode } from 'react'
import { createBrowserRouter, Navigate, useNavigate } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import { FileUp, Clock } from 'lucide-react'
import { supabase } from '@/lib/supabase'
import { BASE } from '@/lib/location'
import { durationLabel } from '@/lib/domain'
import { parseRupees, plural } from '@/lib/format'
import type { DurationUnit } from '@/lib/types'
import { useGym } from '@/data/session'
import { usePlans, useWrite } from '@/data/queries'
import { explain } from '@/data/errors'
import { MoneyInput } from '@/components/bits'
import { Button, LinkButton, Spinner, Tick, cx } from '@/components/ui'
import { Choice } from '@/screens/Onboarding'

const ImportMembers = lazy(() => import('@/screens/ImportMembers'))

/**
 * A new gym's first steps, for its owner: the plans it sells, then its members, then Home. Shown until
 * the owner finishes or skips them; staff never see it.
 */
export const setupRouter = createBrowserRouter(
  [
    { path: '/setup/plans', element: <Frame><SetupPlans /></Frame> },
    { path: '/setup/members', element: <Frame><SetupMembers /></Frame> },
    {
      path: '/setup/import',
      element: (
        <div className="mx-auto w-full max-w-4xl px-4 pb-8 sm:px-6">
          <Suspense fallback={<Spinner />}>
            <ImportMembers fromSetup />
          </Suspense>
        </div>
      ),
    },
    { path: '*', element: <SetupStart /> },
  ],
  { basename: BASE },
)

function Frame({ children }: { children: ReactNode }) {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-lg flex-col px-4 pb-[max(1rem,env(safe-area-inset-bottom))] pt-[max(2rem,env(safe-area-inset-top))] sm:px-6 lg:justify-center">
      {children}
    </main>
  )
}

/** Plans first, unless the gym already has some. */
function SetupStart() {
  const plans = usePlans()
  if (plans.isPending) return <Frame><Spinner /></Frame>
  const hasPlans = (plans.data ?? []).some((p) => !p.is_archived)
  return <Navigate to={hasPlans ? '/setup/members' : '/setup/plans'} replace />
}

/** Marks the gym set up and opens Home. */
export function useFinishSetup() {
  const client = useQueryClient()
  return useWrite(async () => {
    const { error } = await supabase.rpc('finish_gym_setup')
    if (error) throw error
    // The app's own router takes over from here and should start on Home.
    window.history.replaceState(null, '', BASE)
    await client.invalidateQueries({ queryKey: ['membership'] })
  })
}

const PRESETS: { name: string; value: number; unit: DurationUnit; on: boolean }[] = [
  { name: 'Monthly', value: 1, unit: 'MONTHS', on: true },
  { name: '3 months', value: 3, unit: 'MONTHS', on: true },
  { name: '6 months', value: 6, unit: 'MONTHS', on: true },
  { name: 'Yearly', value: 12, unit: 'MONTHS', on: true },
  { name: '1-day trial', value: 1, unit: 'DAYS', on: false },
]

function SetupPlans() {
  const navigate = useNavigate()
  const { membership } = useGym()
  const [rows, setRows] = useState(PRESETS.map((p) => ({ ...p, price: '' })))
  const [tried, setTried] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const chosen = rows.filter((r) => r.on)

  const save = useWrite(async () => {
    const { error } = await supabase.from('plans').insert(
      chosen.map((r) => ({
        gym_id: membership.gym.id,
        name: r.name,
        duration_value: r.value,
        duration_unit: r.unit,
        default_price: parseRupees(r.price)!,
        is_archived: false,
      })),
    )
    if (error) throw error
  })

  function submit() {
    setTried(true)
    if (chosen.some((r) => parseRupees(r.price) === null)) return
    save.mutate(undefined, { onSuccess: () => navigate('/setup/members'), onError: (e) => setError(explain(e)) })
  }

  return (
    <div className="flex flex-1 flex-col animate-rise lg:flex-none">
      <div className="flex justify-end">
        <LinkButton onClick={() => navigate('/setup/members')}>Skip</LinkButton>
      </div>
      <h1 className="mt-4 text-headline">Your plans</h1>
      <p className="mt-2 text-body text-muted">Tick what your gym sells and enter each price.</p>
      <div className="mt-8 space-y-3">
        {rows.map((r, i) => {
          const missing = tried && r.on && parseRupees(r.price) === null
          const set = (change: Partial<typeof r>) => setRows((all) => all.map((x, j) => (j === i ? { ...x, ...change } : x)))
          return (
            <div key={r.name} className={cx('flex items-center gap-3 rounded-card bg-surface p-4 transition', !r.on && 'opacity-60')}>
              <Tick checked={r.on} label={r.name} onChange={() => set({ on: !r.on })} />
              <button type="button" className="min-w-0 flex-1 text-left" onClick={() => set({ on: !r.on })}>
                <span className="block text-title">{r.name}</span>
                <span className="block text-caption text-muted">{durationLabel(r.value, r.unit)}</span>
              </button>
              <div className="w-36 shrink-0">
                <MoneyInput value={r.price} onChange={(price) => set({ price, on: true })} placeholder="Price" invalid={missing} />
              </div>
            </div>
          )
        })}
      </div>
      {tried && chosen.some((r) => parseRupees(r.price) === null) ? <p className="mt-3 text-caption text-due">Enter a price for each ticked plan. 0 is fine for a free one.</p> : null}
      <p className="mt-4 text-caption text-muted">You can change these or add more later in Plans.</p>
      {error ? <p className="mt-3 text-caption text-due">{error}</p> : null}
      <div className="mt-auto pt-8">
        <Button className="w-full" disabled={chosen.length === 0} busy={save.isPending} onClick={submit}>
          {save.isPending ? 'Adding…' : `Add ${plural(chosen.length, 'plan', 'plans')}`}
        </Button>
      </div>
    </div>
  )
}

function SetupMembers() {
  const navigate = useNavigate()
  const finish = useFinishSetup()
  const [error, setError] = useState<string | null>(null)
  return (
    <div className="flex flex-1 flex-col animate-rise lg:flex-none">
      <h1 className="mt-12 text-headline">Bring in your members</h1>
      <p className="mt-2 text-body text-muted">Bring them in with their plans and dues, and Home shows who’s active, expiring or owing from day one.</p>
      <div className="mt-8 space-y-3">
        <Choice icon={FileUp} title="Import from a file" body="A spreadsheet saved as CSV, one member per row." onClick={() => navigate('/setup/import')} />
        <Choice
          icon={Clock}
          title="I’ll add them later"
          body="Start with an empty gym and add members as they come in."
          onClick={() => finish.isPending || finish.mutate(undefined, { onError: (e) => setError(explain(e)) })}
        />
      </div>
      {finish.isPending ? <Spinner className="mt-6" /> : null}
      {error ? <p className="mt-3 text-caption text-due">{error}</p> : null}
    </div>
  )
}
