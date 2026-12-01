import type { MemberStatus } from '@/lib/types'
import { Button, Sheet } from '@/components/ui'

/**
 * Asked before checking in someone with no membership or one that has ended: add a membership first, or
 * check them in anyway. Closing it does neither.
 */
export function CheckInAskSheet({
  name,
  status,
  busy,
  onAddMembership,
  onCheckIn,
  onClose,
}: {
  name: string
  status: MemberStatus
  busy?: boolean
  onAddMembership: () => void
  onCheckIn: () => void
  onClose: () => void
}) {
  return (
    <Sheet open onClose={onClose} busy={busy}>
      <div className="pt-6 text-center sm:pt-8">
        <h2 className="text-screen-title">{status === 'EXPIRED' ? `${name}’s membership has ended` : `${name} has no membership`}</h2>
        <p className="mx-auto mt-2 max-w-sm text-body text-muted">Check in anyway, or add a membership first.</p>
        <div className="mt-6 flex flex-col gap-2">
          <Button onClick={onAddMembership} disabled={busy}>
            Add membership
          </Button>
          <Button kind="secondary" onClick={onCheckIn} busy={busy}>
            Check in anyway
          </Button>
        </div>
      </div>
    </Sheet>
  )
}
