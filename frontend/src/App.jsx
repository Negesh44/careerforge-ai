import { BrowserRouter, Link, Route, Routes } from 'react-router-dom'
import { motion } from 'framer-motion'
import { Sparkles } from 'lucide-react'
import { ProtectedRoute } from './components/ProtectedRoute'
import { useAuth } from './context/authContext'
import { CareerAssistant } from './pages/CareerAssistant'
import { Dashboard } from './pages/Dashboard'
import { DsaIntelligence } from './pages/DsaIntelligence'
import { JobMatcher } from './pages/JobMatcher'
import { Login } from './pages/Login'
import { MockInterview } from './pages/MockInterview'
import { MockInterviewHistory } from './pages/MockInterviewHistory'
import { Register } from './pages/Register'
import { ResumeAnalyzer } from './pages/ResumeAnalyzer'

function HomePlaceholder() {
  const { isAuthenticated } = useAuth()

  return (
    <main className="min-h-screen bg-slate-950 text-slate-100 flex items-center justify-center p-6">
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.35 }}
        className="max-w-lg w-full rounded-2xl border border-slate-800 bg-slate-900/70 p-8 text-center shadow-xl"
      >
        <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-400">
          <Sparkles className="h-6 w-6" />
        </div>
        <h1 className="text-2xl font-semibold tracking-tight">CareerForge AI</h1>
        <p className="mt-2 text-sm text-slate-400">
          Frontend application shell initialized with React, Vite, Tailwind CSS, React Router,
          Axios, Recharts, Lucide React, and Framer Motion.
        </p>
        <div className="mt-6 flex items-center justify-center gap-3">
          {isAuthenticated ? (
            <Link
              to="/dashboard"
              className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-indigo-500"
            >
              Go to Dashboard
            </Link>
          ) : (
            <>
              <Link
                to="/login"
                className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-indigo-500"
              >
                Sign in
              </Link>
              <Link
                to="/register"
                className="rounded-xl border border-slate-700 bg-slate-800/80 px-4 py-2 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
              >
                Create account
              </Link>
            </>
          )}
        </div>
      </motion.div>
    </main>
  )
}

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<HomePlaceholder />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <Dashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="/resume-analyzer"
          element={
            <ProtectedRoute>
              <ResumeAnalyzer />
            </ProtectedRoute>
          }
        />
        <Route
          path="/jobs"
          element={
            <ProtectedRoute>
              <JobMatcher />
            </ProtectedRoute>
          }
        />
        <Route
          path="/dsa"
          element={
            <ProtectedRoute>
              <DsaIntelligence />
            </ProtectedRoute>
          }
        />
        <Route
          path="/career-assistant"
          element={
            <ProtectedRoute>
              <CareerAssistant />
            </ProtectedRoute>
          }
        />
        <Route
          path="/mock-interview"
          element={
            <ProtectedRoute>
              <MockInterview />
            </ProtectedRoute>
          }
        />
        <Route
          path="/mock-interview/history"
          element={
            <ProtectedRoute>
              <MockInterviewHistory />
            </ProtectedRoute>
          }
        />
      </Routes>
    </BrowserRouter>
  )
}

export default App
