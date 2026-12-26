import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { toast } from 'sonner'
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest'
import { resetBackend, server } from './fakeBackend.ts'

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
beforeEach(resetBackend)
afterEach(() => {
  cleanup()
  toast.dismiss()
  server.resetHandlers()
  sessionStorage.clear()
})
afterAll(() => server.close())
