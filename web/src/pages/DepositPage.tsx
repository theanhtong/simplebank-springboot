import { useState } from 'react'
import { toast } from 'sonner'
import { deposit } from '../api.ts'
import Card from '../components/Card.tsx'
import MoneyForm from '../components/MoneyForm.tsx'
import { formatMoney } from '../format.ts'

export default function DepositPage() {
  const [accountId, setAccountId] = useState('')
  const [amount, setAmount] = useState('')

  async function handleSubmit() {
    const account = await deposit(Number(accountId), Number(amount))
    toast.success('Deposit complete', {
      description: `Account ${account.id} now has ${formatMoney(account.balance)}.`,
    })
    setAccountId('')
    setAmount('')
  }

  return (
    <Card title="Deposit money">
      <MoneyForm
        accountId={accountId}
        amount={amount}
        submitLabel="Deposit"
        onAccountIdChange={setAccountId}
        onAmountChange={setAmount}
        onSubmit={handleSubmit}
      />
    </Card>
  )
}
