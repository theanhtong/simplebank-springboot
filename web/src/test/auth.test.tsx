import { screen, waitFor } from '@testing-library/react'
import { delay, http } from 'msw'
import { expect, test } from 'vitest'
import { backend, endSession, expireAccessToken, problem, server, startSession } from './fakeBackend.ts'
import { renderApp } from './renderApp.tsx'

test('logs in and shows the balance and history', async () => {
  const user = renderApp()

  await user.type(await screen.findByLabelText('Username'), 'alice')
  await user.type(screen.getByLabelText('Password'), 'password123')
  await user.click(screen.getByRole('button', { name: 'Login' }))

  expect(await screen.findByText(/^1\.750\.000/)).toBeInTheDocument()
  expect(await screen.findByText('To Bob Tran')).toBeInTheDocument()
  expect(screen.getByText(/^-50\.000/)).toBeInTheDocument()
  // Needed to stay logged in after a page reload
  expect(sessionStorage.getItem('refreshToken')).toBe(backend.refreshToken)
})

test('a wrong password shows the reason and stays on the login page', async () => {
  const user = renderApp('/login')

  await user.type(screen.getByLabelText('Username'), 'alice')
  await user.type(screen.getByLabelText('Password'), 'wrong')
  await user.click(screen.getByRole('button', { name: 'Login' }))

  expect(await screen.findByText('Invalid username or password')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Login' })).toBeEnabled()
})

test.each(['/', '/transfer', '/profile', '/deposit'])('%s needs a login', async (path) => {
  renderApp(path)
  expect(await screen.findByRole('button', { name: 'Login' })).toBeInTheDocument()
})

test('reloading the page keeps the user on the same page', async () => {
  startSession()
  renderApp('/profile')
  expect(await screen.findByText('alice@example.com')).toBeInTheDocument()
})

// The home page sends two requests at the same time.
async function openHomeWithExpiredToken() {
  startSession()
  const user = renderApp('/profile')
  await screen.findByText('alice@example.com')
  backend.refreshCalls = 0
  expireAccessToken()
  await user.click(screen.getByRole('link', { name: 'Home' }))
  expect(await screen.findByText(/^1\.750\.000/)).toBeInTheDocument()
  expect(await screen.findByText('To Bob Tran')).toBeInTheDocument()
}

test('requests that fail together share one token refresh', async () => {
  await openHomeWithExpiredToken()
  expect(backend.refreshCalls).toBe(1)
})

test('a request that fails after the refresh uses the new token', async () => {
  server.use(
    http.get(
      '/api/accounts/me/entries',
      async () => {
        await delay(150)
        return problem(401, 'Missing, invalid or expired token')
      },
      { once: true },
    ),
  )
  await openHomeWithExpiredToken()
  expect(backend.refreshCalls).toBe(1)
})

test('a session that was ended elsewhere goes back to the login page', async () => {
  startSession()
  const user = renderApp('/profile')
  await screen.findByText('alice@example.com')
  endSession()

  await user.click(screen.getByRole('link', { name: 'Home' }))

  expect(await screen.findByRole('button', { name: 'Login' })).toBeInTheDocument()
  expect(await screen.findByText('Your session has ended')).toBeInTheDocument()
  expect(sessionStorage).toHaveLength(0)
})

test('logout ends the session', async () => {
  startSession()
  const user = renderApp()

  await user.click(await screen.findByRole('button', { name: 'Logout' }))

  expect(await screen.findByRole('button', { name: 'Login' })).toBeInTheDocument()
  expect(backend.refreshToken).toBe('ended')
  expect(sessionStorage).toHaveLength(0)
})

test('register shows each error under its field', async () => {
  server.use(
    http.post('/api/auth/register', () =>
      problem(400, 'Some fields are invalid', { password: ['size must be between 8 and 72'] }),
    ),
  )
  const user = renderApp('/register')

  await user.type(screen.getByLabelText('Username'), 'alice')
  await user.type(screen.getByLabelText('Full name'), 'Alice')
  await user.type(screen.getByLabelText('Email'), 'alice@example.com')
  await user.type(screen.getByLabelText('Password'), 'short')
  await user.click(screen.getByRole('button', { name: 'Create account' }))

  await waitFor(() =>
    expect(screen.getByLabelText('Password')).toHaveAccessibleDescription('size must be between 8 and 72'),
  )
  expect(screen.getByLabelText('Username')).toBeValid()
})
