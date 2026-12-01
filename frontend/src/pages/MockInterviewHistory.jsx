import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertCircle,
  ArrowLeft,
  History,
  Loader2,
  Mic,
  RefreshCw,
} from 'lucide-react'
import { extractApiErrorMessage } from '../services/api'
import { getInterviews } from '../services/interviewApi'

const PERFORMANCE_BADGES = {
  EXCELLENT: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  VERY_GOOD: 'border-indigo-500/30 bg-indigo-500/10 text-indigo-300',
  GOOD: 'border-cyan-500/30 bg-cyan-500/10 text-cyan-300',
  DEVELOPING: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  NEEDS_MAJOR_IMPROVEMENT: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
}

export function MockInterviewHistory() {
  const navigate = useNavigate()
  const [interviews, setInterviews] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [reloadTick, setReloadTick] = useState(0)

  useEffect(() => {
    let active = true
    getInterviews()
      .then((data) => {
        if (!active) return
        setInterviews(Array.isArray(data) ? data : [])
        setError('')
      })
      .catch((err) => {
        if (!active) return
        setError(extractApiErrorMessage(err, 'Failed to load interview history.'))
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })

    return () => {
      active = false
    }
  }, [reloadTick])

  const triggerReload = () => {
    setLoading(true)
    setError('')
    setReloadTick((prev) => prev + 1)
  }

  return (
    <div className="min-h-screen bg-slate-950 px-6 py-8 text-slate-100">
      <div className="mx-auto max-w-5xl space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <Link
              to="/mock-interview"
              className="inline-flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-900/70 px-3 py-2 text-sm text-slate-300 transition hover:bg-slate-800"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Mock Interview</span>
            </Link>
            <div className="flex items-center gap-2.5">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500/15 ring-1 ring-indigo-500/30">
                <History className="h-5 w-5 text-indigo-400" />
              </div>
              <div>
                <h1 className="text-xl font-semibold text-white">Interview History</h1>
                <p className="text-xs text-slate-400">
                  Review your past mock interview scores, strengths, and recommendations.
                </p>
              </div>
            </div>
          </div>

          <button
            type="button"
            onClick={triggerReload}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3.5 py-2 text-sm font-medium text-slate-200 transition hover:bg-slate-800 disabled:opacity-50"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>

        {error && (
          <div className="flex items-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-200">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl">
          {loading ? (
            <div className="flex min-h-[220px] flex-col items-center justify-center gap-3">
              <Loader2 className="h-7 w-7 animate-spin text-indigo-400" />
              <p className="text-sm text-slate-400">Loading your past mock interviews...</p>
            </div>
          ) : interviews.length === 0 ? (
            <div className="flex min-h-[220px] flex-col items-center justify-center text-center">
              <Mic className="mb-3 h-8 w-8 text-indigo-400" />
              <h2 className="text-base font-semibold text-white">No Mock Interviews Yet</h2>
              <p className="mt-1 max-w-md text-xs text-slate-400">
                Complete your first AI Mock Interview session to see your score history and improvement report here.
              </p>
              <Link
                to="/mock-interview"
                className="mt-4 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-indigo-500"
              >
                <span>Start First Interview</span>
              </Link>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-800 text-xs uppercase text-slate-400">
                    <th className="py-2.5 pr-4">Date</th>
                    <th className="py-2.5 pr-4">Role</th>
                    <th className="py-2.5 pr-4">Type</th>
                    <th className="py-2.5 pr-4">Questions</th>
                    <th className="py-2.5 pr-4">Score</th>
                    <th className="py-2.5 pr-4">Level</th>
                    <th className="py-2.5">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/70 text-xs">
                  {interviews.map((item) => (
                    <tr
                      key={item.interviewId}
                      onClick={() => navigate(`/mock-interview?id=${item.interviewId}`)}
                      className="cursor-pointer text-slate-200 transition hover:bg-slate-800/40"
                    >
                      <td className="py-3 pr-4 text-slate-400">
                        {item.createdAt ? new Date(item.createdAt).toLocaleString() : '-'}
                      </td>
                      <td className="py-3 pr-4 font-medium text-white">{item.targetRole}</td>
                      <td className="py-3 pr-4">{item.type}</td>
                      <td className="py-3 pr-4">{item.questionCount || '-'}</td>
                      <td className="py-3 pr-4 font-semibold text-white">
                        {item.overallScore !== null && item.overallScore !== undefined
                          ? `${item.overallScore} / 100`
                          : '-'}
                      </td>
                      <td className="py-3 pr-4">
                        {item.performanceLevel ? (
                          <span
                            className={`rounded-full border px-2.5 py-0.5 text-[11px] font-medium ${
                              PERFORMANCE_BADGES[item.performanceLevel] || PERFORMANCE_BADGES.DEVELOPING
                            }`}
                          >
                            {item.performanceLevel}
                          </span>
                        ) : (
                          '-'
                        )}
                      </td>
                      <td className="py-3">
                        <span
                          className={
                            item.status === 'COMPLETED'
                              ? 'font-medium text-emerald-300'
                              : 'font-medium text-amber-300'
                          }
                        >
                          {item.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
