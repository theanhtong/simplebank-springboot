import { Navigate, Outlet, Route, Routes } from 'react-router'
import { isBanker } from './api.ts'
import { useAuth } from './auth.ts'
import PublicLayout from './components/PublicLayout.tsx'
import UserLayout from './components/UserLayout.tsx'
import DepositPage from './pages/DepositPage.tsx'
import ForgotPasswordPage from './pages/ForgotPasswordPage.tsx'
import HomePage from './pages/HomePage.tsx'
import LoginPage from './pages/LoginPage.tsx'
import ProfilePage from './pages/ProfilePage.tsx'
import RegisterPage from './pages/RegisterPage.tsx'
import ResendVerificationPage from './pages/ResendVerificationPage.tsx'
import ResetPasswordPage from './pages/ResetPasswordPage.tsx'
import TransferPage from './pages/TransferPage.tsx'
import VerifyEmailPage from './pages/VerifyEmailPage.tsx'

export default function App() {
  const { user, loading } = useAuth()
  if (loading) return null

  return (
    <Routes>
      <Route element={<PublicLayout />}>
        <Route element={user ? <Navigate to="/" replace /> : <Outlet />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/resend-verification" element={<ResendVerificationPage />} />
        </Route>
        {/* The links in the emails use these two paths. */}
        <Route path="/auth/verify-email" element={<VerifyEmailPage />} />
        <Route path="/reset-password.html" element={<ResetPasswordPage />} />
      </Route>
      <Route element={user ? <UserLayout /> : <Navigate to="/login" replace />}>
        <Route path="/" element={<HomePage />} />
        <Route path="/transfer" element={<TransferPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        {isBanker() && <Route path="/deposit" element={<DepositPage />} />}
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
