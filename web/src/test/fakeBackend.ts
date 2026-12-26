import { delay, http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import type { Account, Entry, User } from '../api.ts'

interface TransferCall {
  key: string | null
  body: unknown
}

export const alice: User = { id: 1, username: 'alice', fullName: 'Alice Nguyen', email: 'alice@example.com' }
const account: Account = { id: 1, balance: 1_750_000, currency: 'VND' }
const entries: Entry[] = [
  {
    id: 2,
    type: 'TRANSFER',
    amount: -50_000,
    createdAt: '2026-01-02T03:04:05Z',
    counterparty: { accountId: 2, fullName: 'Bob Tran' },
  },
  { id: 1, type: 'DEPOSIT', amount: 1_800_000, createdAt: '2026-01-01T03:04:05Z', counterparty: null },
]

let tokenCount = 0

export const backend = {
  role: 'DEPOSITOR',
  accessToken: '',
  refreshToken: '',
  refreshCalls: 0,
  transfers: [] as TransferCall[],
}

export function resetBackend() {
  Object.assign(backend, { role: 'DEPOSITOR', accessToken: '', refreshToken: '', refreshCalls: 0, transfers: [] })
}

function newAccessToken(): string {
  backend.accessToken = `header.${btoa(JSON.stringify({ role: backend.role, id: ++tokenCount }))}.signature`
  return backend.accessToken
}

// What the browser has after a login and a page reload.
export function startSession() {
  backend.refreshToken = 'refresh-token'
  sessionStorage.setItem('refreshToken', backend.refreshToken)
}

export function expireAccessToken() {
  backend.accessToken = 'expired'
}

export function endSession() {
  backend.accessToken = 'ended'
  backend.refreshToken = 'ended'
}

export function problem(status: number, detail: string, errors?: Record<string, string[]>) {
  return HttpResponse.json({ status, detail, errors }, { status })
}

function forUser(request: Request, answer: () => Response): Response {
  const valid = request.headers.get('Authorization') === `Bearer ${backend.accessToken}`
  return valid ? answer() : problem(401, 'Missing, invalid or expired token')
}

export const server = setupServer(
  http.post('/api/auth/login', async ({ request }) => {
    const { password } = (await request.json()) as { password: string }
    if (password !== 'password123') return problem(401, 'Invalid username or password')
    backend.refreshToken = 'refresh-token'
    return HttpResponse.json({ accessToken: newAccessToken(), refreshToken: backend.refreshToken, user: alice })
  }),
  http.post('/api/auth/refresh', async ({ request }) => {
    backend.refreshCalls++
    await delay(50)
    const { refreshToken } = (await request.json()) as { refreshToken: string }
    if (refreshToken !== backend.refreshToken) return problem(401, 'Invalid refresh token')
    return HttpResponse.json({ accessToken: newAccessToken() })
  }),
  http.post('/api/auth/logout', () => {
    endSession()
    return new HttpResponse(null, { status: 204 })
  }),
  http.get('/api/users/me', ({ request }) => forUser(request, () => HttpResponse.json(alice))),
  http.get('/api/accounts/me', ({ request }) => forUser(request, () => HttpResponse.json(account))),
  http.get('/api/accounts/me/entries', ({ request }) =>
    forUser(request, () => HttpResponse.json({ items: entries, page: 0, size: 10, totalItems: 2, totalPages: 1 })),
  ),
  http.post('/api/transfers', async ({ request }) => {
    const body = await request.json()
    return forUser(request, () => {
      backend.transfers.push({ key: request.headers.get('Idempotency-Key'), body })
      return HttpResponse.json({}, { status: 201 })
    })
  }),
)
