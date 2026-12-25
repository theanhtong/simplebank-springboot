import { Banknote, Landmark } from 'lucide-react'
import { formatMoney, onlyDigits } from '../format.ts'
import { useSubmit } from '../useSubmit.ts'
import Button from './Button.tsx'
import Field from './Field.tsx'

interface Props {
  accountId: string
  amount: string
  submitLabel: string
  onAccountIdChange: (value: string) => void
  onAmountChange: (value: string) => void
  onSubmit: () => Promise<void>
}

export default function MoneyForm({
  accountId,
  amount,
  submitLabel,
  onAccountIdChange,
  onAmountChange,
  onSubmit,
}: Props) {
  const { loading, errors, handleSubmit } = useSubmit(onSubmit)

  return (
    <form className="mt-8 flex flex-col gap-8" onSubmit={handleSubmit}>
      <Field
        id="accountId"
        label="To account number"
        icon={Landmark}
        inputMode="numeric"
        maxLength={15}
        value={accountId}
        onChange={(value) => onAccountIdChange(onlyDigits(value))}
        errors={errors.toAccountId}
      />
      <Field
        id="amount"
        label="Amount"
        icon={Banknote}
        inputMode="numeric"
        maxLength={10}
        hint={amount ? formatMoney(Number(amount)) : undefined}
        value={amount}
        onChange={(value) => onAmountChange(onlyDigits(value))}
        errors={errors.amount}
      />
      <Button loading={loading}>{submitLabel}</Button>
    </form>
  )
}
