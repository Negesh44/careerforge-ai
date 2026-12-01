import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import { Bot, Briefcase, Code2, FileText, Loader2, LogOut, Mic, Sparkles } from 'lucide-react'
import { useAuth } from '../context/authContext'

export function Dashboard() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [loggingOut, setLoggingOut] = useState(false)

  async function handleLogout() {
    setLoggingOut(true)
    await logout()
    navigate('/login', { replace: true })
  }

  return (
    <main className="min-h-screen bg-slate-950 text-slate-100 flex items-center justify-center p-6">
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3 }}
        className="w-full max-w-lg rounded-2xl border border-slate-800 bg-slate-900/70 p-8 shadow-xl"
      >
        <div className="flex items-start justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-400">
              <Sparkles className="h-5 w-5" />
            </div>
            <div>
              <p className="text-sm text-slate-400">Welcome, {user?.name || 'User'}</p>
              <h1 className="text-2xl font-semibold tracking-tight">CareerForge AI Dashboard</h1>
            </div>
          </div>

          <button
            type="button"
            onClick={handleLogout}
            disabled={loggingOut}
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-sm font-medium text-slate-200 transition hover:border-slate-600 hover:bg-slate-800 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loggingOut ? <Loader2 className="h-4 w-4 animate-spin" /> : <LogOut className="h-4 w-4" />}
            <span>Logout</span>
          </button>
        </div>

        <p className="mt-4 text-sm text-slate-400">
          Signed in as <span className="text-slate-200">{user?.email}</span>. Dashboard modules
          will be added in upcoming steps.
        </p>

        <div className="mt-6 flex flex-wrap gap-3">
          <Link
            to="/resume-analyzer"
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500"
          >
            <FileText className="h-4 w-4" />
            <span>Open Resume ATS Analyzer</span>
          </Link>
          <Link
            to="/jobs"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
          >
            <Briefcase className="h-4 w-4" />
            <span>AI Job Matcher</span>
          </Link>
          <Link
            to="/dsa"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
          >
            <Code2 className="h-4 w-4" />
            <span>DSA Intelligence</span>
          </Link>
          <Link
            to="/career-assistant"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
          >
            <Bot className="h-4 w-4" />
            <span>Career Assistant</span>
          </Link>
          <Link
            to="/mock-interview"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
          >
            <Mic className="h-4 w-4" />
            <span>AI Mock Interview</span>
          </Link>
        </div>
      </motion.div>
    </main>
  )
}

export default Dashboard
