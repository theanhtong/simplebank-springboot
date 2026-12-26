import { render } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { Toaster } from 'sonner'
import App from '../App.tsx'
import AuthProvider from '../AuthProvider.tsx'

export function renderApp(path = '/') {
  render(
    <>
      <MemoryRouter initialEntries={[path]}>
        <AuthProvider>
          <App />
        </AuthProvider>
      </MemoryRouter>
      <Toaster />
    </>,
  )
  return userEvent.setup()
}
