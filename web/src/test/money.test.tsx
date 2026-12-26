import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { expect, test } from 'vitest'
import { backend, problem, server, startSession } from './fakeBackend.ts'
import { renderApp } from './renderApp.tsx'

async function openTransfer(accountId: string, amount: string) {
  startSession()
  const user = renderApp('/transfer')
  await user.type(await screen.findByLabelText('To account number'), accountId)
  await user.type(screen.getByLabelText('Amount'), amount)
  return user
}

const transferButton = () => screen.getByRole('button', { name: 'Transfer' })

test('a transfer sends the numbers and goes back home', async () => {
  const user = await openTransfer('2', '50.000')

  await user.click(transferButton())

  expect(await screen.findByText('History')).toBeInTheDocument()
  expect(backend.transfers).toEqual([{ key: expect.any(String), body: { toAccountId: 2, amount: 50000 } }])
})

test('trying again after a lost answer keeps the key, so the money moves only once', async () => {
  const keys: (string | null)[] = []
  server.use(
    http.post(
      '/api/transfers',
      ({ request }) => {
        keys.push(request.headers.get('Idempotency-Key'))
        return HttpResponse.error()
      },
      { once: true },
    ),
  )
  const user = await openTransfer('2', '50000')

  await user.click(transferButton())
  await screen.findByText('An error occurred. Please try again later')
  await user.click(transferButton())

  await screen.findByText('History')
  expect(keys[0]).toBeTruthy()
  expect(backend.transfers.map((call) => call.key)).toEqual(keys)
})

test('a changed amount is a new transfer with a new key', async () => {
  const keys: (string | null)[] = []
  server.use(
    http.post('/api/transfers', ({ request }) => {
      keys.push(request.headers.get('Idempotency-Key'))
      return problem(409, 'Insufficient balance')
    }),
  )
  const user = await openTransfer('2', '50000')

  await user.click(transferButton())
  await screen.findByText('Insufficient balance')
  await user.type(screen.getByLabelText('Amount'), '0')
  await user.click(transferButton())

  await waitFor(() => expect(keys).toHaveLength(2))
  expect(keys[1]).not.toBe(keys[0])
})

test('only bankers can open the deposit page', async () => {
  startSession()
  renderApp('/deposit')

  expect(await screen.findByText('History')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Deposit' })).not.toBeInTheDocument()
})

test('a banker can deposit money', async () => {
  backend.role = 'BANKER'
  startSession()
  server.use(
    http.post('/api/accounts/:id/deposit', async ({ params, request }) => {
      const { amount } = (await request.json()) as { amount: number }
      return HttpResponse.json({ id: Number(params.id), balance: amount, currency: 'VND' })
    }),
  )
  const user = renderApp()

  await user.click(await screen.findByRole('link', { name: 'Deposit' }))
  await user.type(screen.getByLabelText('To account number'), '2')
  await user.type(screen.getByLabelText('Amount'), '70000')
  await user.click(screen.getByRole('button', { name: 'Deposit' }))

  expect(await screen.findByText(/Account 2 now has 70\.000/)).toBeInTheDocument()
  expect(screen.getByLabelText('Amount')).toHaveValue('')
})
