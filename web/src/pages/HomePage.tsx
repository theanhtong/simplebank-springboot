import { ArrowDownLeft, ArrowUpRight } from 'lucide-react'
import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { getAccount, getEntries, type Account, type ApiError, type Entry, type Page } from '../api.ts'
import { useUser } from '../auth.ts'
import Button from '../components/Button.tsx'
import Card from '../components/Card.tsx'
import { formatDate, formatMoney } from '../format.ts'

const PAGE_SIZE = 10

export default function HomePage() {
  const user = useUser()
  const [account, setAccount] = useState<Account | null>(null)
  const [entries, setEntries] = useState<Page<Entry> | null>(null)
  const [page, setPage] = useState(0)

  useEffect(() => {
    getAccount().then(setAccount).catch(showError)
  }, [])

  useEffect(() => {
    // Ignore a slow answer for a page the user already left.
    let ignore = false
    getEntries(page, PAGE_SIZE)
      .then((result) => {
        if (!ignore) setEntries(result)
      })
      .catch(showError)
    return () => {
      ignore = true
    }
  }, [page])

  return (
    <>
      <Card title={`Hello, ${user.fullName}!`}>
        {account && (
          <>
            <p className="mb-3">
              Account number: <strong>{account.id}</strong>
            </p>
            <p className="text-sm text-slate-500">Balance</p>
            <p className="text-3xl font-semibold text-brand">{formatMoney(account.balance)}</p>
          </>
        )}
      </Card>
      <Card title="History">
        {entries?.items.length === 0 && <p className="text-slate-500">No transactions yet.</p>}
        <ul className="divide-y divide-slate-200">
          {entries?.items.map((entry) => (
            <EntryRow key={entry.id} entry={entry} />
          ))}
        </ul>
        {entries && entries.totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between">
            <Button disabled={page === 0} onClick={() => setPage(page - 1)}>
              Newer
            </Button>
            <span className="text-sm text-slate-500">
              Page {page + 1} of {entries.totalPages}
            </span>
            <Button disabled={page + 1 >= entries.totalPages} onClick={() => setPage(page + 1)}>
              Older
            </Button>
          </div>
        )}
      </Card>
    </>
  )
}

function EntryRow({ entry }: { entry: Entry }) {
  const moneyIn = entry.amount > 0
  const Icon = moneyIn ? ArrowDownLeft : ArrowUpRight
  return (
    <li className="flex items-center gap-3 py-3">
      <Icon size={20} className={`shrink-0 ${moneyIn ? 'text-emerald-600' : 'text-red-600'}`} />
      <div className="min-w-0 flex-1">
        <p className="truncate">
          {entry.counterparty ? `${moneyIn ? 'From' : 'To'} ${entry.counterparty.fullName}` : 'Deposit'}
        </p>
        <p className="text-sm text-slate-500">
          {formatDate(entry.createdAt)}
          {entry.counterparty && ` · Account ${entry.counterparty.accountId}`}
        </p>
      </div>
      <span className={`font-medium whitespace-nowrap ${moneyIn ? 'text-emerald-600' : 'text-red-600'}`}>
        {moneyIn && '+'}
        {formatMoney(entry.amount)}
      </span>
    </li>
  )
}

function showError(error: ApiError) {
  // A 401 already shows that the session has ended.
  if (error.status !== 401) toast.error(error.message, { id: 'home' })
}
