export interface User {
  id: number
  username: string
  fullName: string
  email: string
}

export interface Account {
  id: number
  balance: number
  currency: string
}

export interface Entry {
  id: number
  type: 'DEPOSIT' | 'TRANSFER'
  amount: number
  createdAt: string
  counterparty: { accountId: number; fullName: string } | null
}

export interface Page<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

interface LoginResponse {
  accessToken: string
  refreshToken: string
  user: User
}

export type FieldErrors = Record<string, string[]>

export class ApiError extends Error {
  status: number
  fields: FieldErrors

  constructor(status: number, message: string, fields: FieldErrors = {}) {
    super(message)
    this.status = status
    this.fields = fields
  }
}

const DEFAULT_ERROR = 'An error occurred. Please try again later'
const REFRESH_TOKEN_KEY = 'refreshToken'

// The access token stays in memory. The refresh token is kept until the tab is closed,
// so reloading the page does not log the user out.
let accessToken: string | null = null
let refreshing: Promise<void> | null = null
let onSessionExpired = () => {}

export function setSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler
}

export function hasSession(): boolean {
  return sessionStorage.getItem(REFRESH_TOKEN_KEY) !== null
}

// Only decides what to show. The backend checks the role on every request.
export function isBanker(): boolean {
  if (!accessToken) return false
  const payload = accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
  return JSON.parse(atob(payload)).role === 'BANKER'
}

function saveSession(response: LoginResponse): User {
  accessToken = response.accessToken
  sessionStorage.setItem(REFRESH_TOKEN_KEY, response.refreshToken)
  return response.user
}

function clearSession() {
  accessToken = null
  sessionStorage.removeItem(REFRESH_TOKEN_KEY)
}

interface Options {
  method?: string
  body?: unknown
  headers?: Record<string, string>
}

async function send(path: string, { method = 'GET', body, headers }: Options = {}): Promise<Response> {
  let response: Response
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers: { ...(body !== undefined && { 'Content-Type': 'application/json' }), ...headers },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, DEFAULT_ERROR)
  }
  if (!response.ok) {
    // There is no JSON when the backend is down.
    const problem = await response.json().catch(() => null)
    throw new ApiError(response.status, problem?.detail ?? DEFAULT_ERROR, problem?.errors)
  }
  return response
}

function sendWithToken(path: string, options: Options = {}): Promise<Response> {
  return send(path, {
    ...options,
    headers: { ...options.headers, Authorization: `Bearer ${accessToken}` },
  })
}

async function refreshAccessToken() {
  try {
    const refreshToken = sessionStorage.getItem(REFRESH_TOKEN_KEY)
    const response = await send('/auth/refresh', { method: 'POST', body: { refreshToken } })
    accessToken = (await response.json()).accessToken
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      clearSession()
      onSessionExpired()
    }
    throw error
  }
}

// Requests that fail at the same time share one refresh.
function refresh(): Promise<void> {
  refreshing ??= refreshAccessToken().finally(() => {
    refreshing = null
  })
  return refreshing
}

async function sendAsUser(path: string, options: Options = {}): Promise<Response> {
  if (!accessToken) await refresh()
  const usedToken = accessToken
  try {
    return await sendWithToken(path, options)
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error
    // Another request may have refreshed the token while this one was waiting.
    if (accessToken === usedToken) await refresh()
    return sendWithToken(path, options)
  }
}

export async function register(body: {
  username: string
  password: string
  fullName: string
  email: string
}): Promise<void> {
  await send('/auth/register', { method: 'POST', body })
}

export async function login(username: string, password: string): Promise<User> {
  const response = await send('/auth/login', { method: 'POST', body: { username, password } })
  return saveSession(await response.json())
}

export async function logout(): Promise<void> {
  const refreshToken = sessionStorage.getItem(REFRESH_TOKEN_KEY)
  await send('/auth/logout', { method: 'POST', body: { refreshToken } })
  clearSession()
}

export async function verifyEmail(token: string): Promise<void> {
  await send(`/auth/verify-email?token=${encodeURIComponent(token)}`)
}

export async function resendVerification(email: string): Promise<void> {
  await send('/auth/resend-verification', { method: 'POST', body: { email } })
}

export async function forgotPassword(email: string): Promise<void> {
  await send('/auth/forgot-password', { method: 'POST', body: { email } })
}

export async function resetPassword(token: string, newPassword: string): Promise<void> {
  await send('/auth/reset-password', { method: 'POST', body: { token, newPassword } })
}

// The backend ends every session and starts a new one for this device.
export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  const response = await sendAsUser('/auth/change-password', {
    method: 'POST',
    body: { currentPassword, newPassword },
  })
  saveSession(await response.json())
}

export async function getProfile(): Promise<User> {
  return (await sendAsUser('/users/me')).json()
}

export async function updateProfile(fullName: string): Promise<User> {
  return (await sendAsUser('/users/me', { method: 'PUT', body: { fullName } })).json()
}

export async function getAccount(): Promise<Account> {
  return (await sendAsUser('/accounts/me')).json()
}

export async function getEntries(page: number, size: number): Promise<Page<Entry>> {
  return (await sendAsUser(`/accounts/me/entries?page=${page}&size=${size}`)).json()
}

export async function transfer(idempotencyKey: string, toAccountId: number, amount: number): Promise<void> {
  await sendAsUser('/transfers', {
    method: 'POST',
    headers: { 'Idempotency-Key': idempotencyKey },
    body: { toAccountId, amount },
  })
}

export async function deposit(accountId: number, amount: number): Promise<Account> {
  return (await sendAsUser(`/accounts/${accountId}/deposit`, { method: 'POST', body: { amount } })).json()
}
