import { Outlet } from 'react-router'

export default function PublicLayout() {
  return (
    <main className="mx-auto max-w-xl p-8">
      <h1 className="mb-10 text-center text-4xl font-medium text-brand sm:text-[2.6rem]">Welcome to Simple Bank!</h1>
      <Outlet />
    </main>
  )
}
