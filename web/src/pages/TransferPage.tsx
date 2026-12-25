import { useState } from 'react'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { transfer } from '../api.ts'
import Card from '../components/Card.tsx'
import MoneyForm from '../components/MoneyForm.tsx'
import { formatMoney } from '../format.ts'

export default function TransferPage() {
  const navigate = useNavigate()
  const [accountId, setAccountId] = useState('')
  const [amount, setAmount] = useState('')
  // Sending the same form again after an error keeps the key, so the money never moves twice.
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID())

  async function handleSubmit() {
    await transfer(idempotencyKey, Number(accountId), Number(amount))
    toast.success('Transfer complete', {
      description: `You sent ${formatMoney(Number(amount))} to account ${accountId}.`,
    })
    navigate('/')
  }

  return (
    <Card title="Transfer money">
      <MoneyForm
        accountId={accountId}
        amount={amount}
        submitLabel="Transfer"
        onAccountIdChange={(value) => {
          setAccountId(value)
          setIdempotencyKey(crypto.randomUUID())
        }}
        onAmountChange={(value) => {
          setAmount(value)
          setIdempotencyKey(crypto.randomUUID())
        }}
        onSubmit={handleSubmit}
      />
    </Card>
  )
}
