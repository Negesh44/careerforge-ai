import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  Activity,
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  Clock,
  Code2,
  Flame,
  Loader2,
  PlusCircle,
  RefreshCw,
  Sparkles,
  Target,
  TrendingUp,
} from 'lucide-react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { extractApiErrorMessage } from '../services/api'
import {
  addProblem,
  getProblems,
  getRecommendations,
  getSummary,
  getTopics,
  getTrends,
} from '../services/dsaApi'

const DSA_TOPICS = [
  'Arrays',
  'Strings',
  'Two Pointers',
  'Sliding Window',
  'Hashing',
  'Stack',
  'Queue',
  'Linked List',
  'Binary Search',
  'Recursion',
  'Backtracking',
  'Trees',
  'BST',
  'Heap / Priority Queue',
  'Graphs',
  'Greedy',
  'Dynamic Programming',
  'Bit Manipulation',
  'Sorting',
]

const CLASSIFICATION_BADGES = {
  STRONG: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  MODERATE: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  WEAK: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
  INSUFFICIENT_DATA: 'border-slate-600 bg-slate-800/80 text-slate-300',
}

const READINESS_BADGES = {
  STRONG: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  GOOD: 'border-indigo-500/30 bg-indigo-500/10 text-indigo-300',
  DEVELOPING: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  BEGINNER: 'border-slate-600 bg-slate-800/80 text-slate-300',
}

const DIFFICULTY_BADGES = {
  EASY: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  MEDIUM: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  HARD: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
}

function getTopicBarColor(status) {
  if (status === 'STRONG') return '#10b981'
  if (status === 'MODERATE') return '#f59e0b'
  if (status === 'INSUFFICIENT_DATA') return '#64748b'
  return '#f43f5e'
}

export function DsaIntelligence() {
  const [summary, setSummary] = useState(null)
  const [topics, setTopics] = useState([])
  const [recommendations, setRecommendations] = useState([])
  const [trends, setTrends] = useState([])
  const [problems, setProblems] = useState([])

  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [refreshTick, setRefreshTick] = useState(0)

  const [filterTopic, setFilterTopic] = useState('')
  const [filterDifficulty, setFilterDifficulty] = useState('')
  const [filterSolved, setFilterSolved] = useState('')

  const [form, setForm] = useState({
    problemName: '',
    topic: 'Arrays',
    difficulty: 'MEDIUM',
    solved: true,
    attempts: 1,
    timeTakenMinutes: 25,
  })

  useEffect(() => {
    let active = true

    Promise.all([
      getSummary(),
      getTopics(),
      getRecommendations(),
      getTrends(),
      getProblems(),
    ])
      .then(([summaryData, topicsData, recsData, trendsData, problemsData]) => {
        if (!active) return
        setSummary(summaryData)
        setTopics(Array.isArray(topicsData) ? topicsData : [])
        setRecommendations(Array.isArray(recsData) ? recsData : [])
        setTrends(Array.isArray(trendsData) ? trendsData : [])
        setProblems(Array.isArray(problemsData) ? problemsData : [])
        setError('')
      })
      .catch((err) => {
        if (!active) return
        setError(extractApiErrorMessage(err, 'Failed to load DSA intelligence analytics.'))
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })

    return () => {
      active = false
    }
  }, [refreshTick])

  const filteredProblems = useMemo(() => {
    return problems.filter((problem) => {
      if (filterTopic && problem.topic !== filterTopic) return false
      if (filterDifficulty && problem.difficulty !== filterDifficulty) return false
      if (filterSolved === 'true' && !problem.solved) return false
      if (filterSolved === 'false' && problem.solved) return false
      return true
    })
  }, [problems, filterTopic, filterDifficulty, filterSolved])

  const weakTopicCards = useMemo(
    () => topics.filter((item) => (item.status || item.classification) === 'WEAK').slice(0, 5),
    [topics],
  )

  const triggerReload = () => {
    setLoading(true)
    setError('')
    setRefreshTick((prev) => prev + 1)
  }

  const handleSubmitProblem = async (event) => {
    event.preventDefault()
    if (!form.problemName.trim()) {
      setError('Please enter a problem name.')
      return
    }

    setSubmitting(true)
    setError('')
    setSuccessMessage('')

    try {
      await addProblem({
        problemName: form.problemName.trim(),
        topic: form.topic,
        difficulty: form.difficulty,
        solved: form.solved,
        attempts: Number(form.attempts),
        timeTakenMinutes: Number(form.timeTakenMinutes),
      })

      const [summaryData, topicsData, recsData, trendsData, problemsData] = await Promise.all([
        getSummary(),
        getTopics(),
        getRecommendations(),
        getTrends(),
        getProblems(),
      ])

      setSummary(summaryData)
      setTopics(Array.isArray(topicsData) ? topicsData : [])
      setRecommendations(Array.isArray(recsData) ? recsData : [])
      setTrends(Array.isArray(trendsData) ? trendsData : [])
      setProblems(Array.isArray(problemsData) ? problemsData : [])

      setSuccessMessage(`Saved "${form.problemName.trim()}" and refreshed your DSA analytics.`)
      setForm((prev) => ({ ...prev, problemName: '' }))
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Unable to record problem attempt.'))
    } finally {
      setSubmitting(false)
    }
  }

  const hasHistory = Boolean(summary && summary.totalProblems > 0)

  return (
    <div className="min-h-screen bg-slate-950 px-6 py-8 text-slate-100">
      <div className="mx-auto max-w-6xl space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <Link
              to="/dashboard"
              className="inline-flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-900/70 px-3 py-2 text-sm text-slate-300 transition hover:bg-slate-800"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Dashboard</span>
            </Link>
            <div className="flex items-center gap-2">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500/15 ring-1 ring-indigo-500/30">
                <Code2 className="h-5 w-5 text-indigo-400" />
              </div>
              <div>
                <h1 className="text-xl font-semibold text-white">DSA Intelligence</h1>
                <p className="text-xs text-slate-400">
                  Track your problem-solving progress and identify where to improve.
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

        <div className="rounded-xl border border-indigo-500/20 bg-indigo-500/5 px-4 py-3 text-xs text-indigo-200">
          DSA weakness and readiness scores use a deterministic CareerForge analytical formula, not an LLM prediction or scientifically validated assessment.
        </div>

        {error && (
          <div className="flex items-center justify-between gap-3 rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-200">
            <div className="flex items-center gap-2">
              <AlertCircle className="h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
            <button
              type="button"
              onClick={triggerReload}
              className="rounded-lg border border-rose-400/30 px-2.5 py-1 text-xs font-medium text-rose-100 hover:bg-rose-500/20"
            >
              Retry
            </button>
          </div>
        )}

        {successMessage && (
          <div className="flex items-center gap-2 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-sm text-emerald-200">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{successMessage}</span>
          </div>
        )}

        <div className="grid gap-6 lg:grid-cols-3">
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl lg:col-span-1">
            <div className="mb-4 flex items-center gap-2">
              <PlusCircle className="h-5 w-5 text-indigo-400" />
              <h2 className="text-base font-semibold text-white">Log DSA Problem</h2>
            </div>

            <form onSubmit={handleSubmitProblem} className="space-y-4">
              <div>
                <label className="mb-1.5 block text-xs font-medium text-slate-300">
                  Problem Name
                </label>
                <input
                  type="text"
                  required
                  value={form.problemName}
                  onChange={(e) => setForm((prev) => ({ ...prev, problemName: e.target.value }))}
                  placeholder="e.g. Two Sum or Edit Distance"
                  className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">Topic</label>
                  <select
                    value={form.topic}
                    onChange={(e) => setForm((prev) => ({ ...prev, topic: e.target.value }))}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  >
                    {DSA_TOPICS.map((topic) => (
                      <option key={topic} value={topic}>
                        {topic}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">
                    Difficulty
                  </label>
                  <select
                    value={form.difficulty}
                    onChange={(e) => setForm((prev) => ({ ...prev, difficulty: e.target.value }))}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="EASY">EASY</option>
                    <option value="MEDIUM">MEDIUM</option>
                    <option value="HARD">HARD</option>
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">
                    Attempts
                  </label>
                  <input
                    type="number"
                    min="1"
                    required
                    value={form.attempts}
                    onChange={(e) => setForm((prev) => ({ ...prev, attempts: e.target.value }))}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  />
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">
                    Time (min)
                  </label>
                  <input
                    type="number"
                    min="0"
                    required
                    value={form.timeTakenMinutes}
                    onChange={(e) =>
                      setForm((prev) => ({ ...prev, timeTakenMinutes: e.target.value }))
                    }
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  />
                </div>
              </div>

              <label className="flex cursor-pointer items-center justify-between rounded-xl border border-slate-800 bg-slate-950/60 px-3.5 py-2.5">
                <span className="text-sm text-slate-200">Marked as Solved</span>
                <input
                  type="checkbox"
                  checked={form.solved}
                  onChange={(e) => setForm((prev) => ({ ...prev, solved: e.target.checked }))}
                  className="h-4 w-4 accent-indigo-500"
                />
              </label>

              <button
                type="submit"
                disabled={submitting}
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:opacity-50"
              >
                {submitting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Saving...</span>
                  </>
                ) : (
                  <>
                    <PlusCircle className="h-4 w-4" />
                    <span>Save Problem Attempt</span>
                  </>
                )}
              </button>
            </form>
          </div>

          <div className="space-y-6 lg:col-span-2">
            {loading && !summary ? (
              <div className="flex min-h-[280px] flex-col items-center justify-center gap-3 rounded-2xl border border-slate-800 bg-slate-900/70 p-8">
                <Loader2 className="h-7 w-7 animate-spin text-indigo-400" />
                <p className="text-sm text-slate-400">Loading DSA intelligence analytics...</p>
              </div>
            ) : !hasHistory ? (
              <div className="flex min-h-[280px] flex-col items-center justify-center rounded-2xl border border-slate-800 bg-slate-900/70 p-8 text-center">
                <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-indigo-500/10 ring-1 ring-indigo-500/30">
                  <Sparkles className="h-6 w-6 text-indigo-400" />
                </div>
                <h2 className="text-lg font-semibold text-white">No DSA Activity Yet</h2>
                <p className="mt-2 max-w-md text-sm text-slate-400">
                  Start solving problems to unlock your DSA intelligence.
                </p>
              </div>
            ) : (
              <>
                <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-xs text-slate-400">
                      <span>Problems Solved</span>
                      <CheckCircle2 className="h-4 w-4 text-emerald-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">
                      {summary.solvedProblems}
                      <span className="ml-1.5 text-xs font-normal text-slate-400">
                        / {summary.totalProblems}
                      </span>
                    </p>
                    <p className="mt-1 text-xs text-slate-400">
                      E {summary.easySolved} · M {summary.mediumSolved} · H {summary.hardSolved}
                    </p>
                  </div>

                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-xs text-slate-400">
                      <span>Solve Rate</span>
                      <Activity className="h-4 w-4 text-indigo-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{summary.solveRate}%</p>
                    <p className="mt-1 flex items-center gap-1 text-xs text-slate-400">
                      <Clock className="h-3.5 w-3.5" />
                      <span>Avg {summary.averageTimeMinutes} min</span>
                    </p>
                  </div>

                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-xs text-slate-400">
                      <span>DSA Readiness</span>
                      <Target className="h-4 w-4 text-indigo-400" />
                    </div>
                    <div className="mt-2 flex items-baseline gap-2">
                      <p className="text-2xl font-bold text-white">{summary.dsaReadinessScore}</p>
                      <span
                        className={`rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                          READINESS_BADGES[summary.readinessLevel] || READINESS_BADGES.BEGINNER
                        }`}
                      >
                        {summary.readinessLevel}
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-slate-400">Analytical score out of 100</p>
                  </div>

                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-xs text-slate-400">
                      <span>Current Streak</span>
                      <Flame className="h-4 w-4 text-amber-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">
                      {summary.currentStreakDays}
                      <span className="ml-1 text-sm font-normal text-slate-400">days</span>
                    </p>
                    <p className="mt-1 text-xs text-slate-400">
                      {summary.weakTopics?.length || 0} weak topic(s) detected
                    </p>
                  </div>
                </div>

                <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <h3 className="text-sm font-semibold text-white">DSA Readiness Overview</h3>
                      <p className="mt-0.5 text-xs text-slate-400">
                        {summary.readinessExplanation ||
                          'Calculated deterministically from solve rate, topic coverage, difficulty distribution, speed, and recent consistency.'}
                      </p>
                    </div>
                    <div className="flex items-center gap-2.5">
                      <span className="text-lg font-bold text-white">
                        {summary.dsaReadinessScore} / 100
                      </span>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                          READINESS_BADGES[summary.readinessLevel] || READINESS_BADGES.BEGINNER
                        }`}
                      >
                        {summary.readinessLevel}
                      </span>
                    </div>
                  </div>
                  <div className="mt-3 h-2.5 w-full overflow-hidden rounded-full bg-slate-800">
                    <div
                      className="h-full rounded-full bg-gradient-to-r from-indigo-500 to-emerald-400 transition-all duration-300"
                      style={{ width: `${Math.min(100, Math.max(0, summary.dsaReadinessScore || 0))}%` }}
                    />
                  </div>
                </div>

                <div className="grid gap-6 xl:grid-cols-2">
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
                    <div className="mb-4 flex items-center justify-between">
                      <h3 className="text-sm font-semibold text-white">Topic Performance (Solve Rate %)</h3>
                      <span className="text-xs text-slate-400">{topics.length} active topics</span>
                    </div>
                    <div className="h-64 w-full">
                      <ResponsiveContainer width="100%" height="100%">
                        <BarChart data={topics} margin={{ top: 8, right: 8, left: -16, bottom: 24 }}>
                          <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                          <XAxis
                            dataKey="topic"
                            tick={{ fill: '#94a3b8', fontSize: 11 }}
                            angle={-25}
                            textAnchor="end"
                            interval={0}
                            height={52}
                          />
                          <YAxis domain={[0, 100]} tick={{ fill: '#94a3b8', fontSize: 11 }} />
                          <Tooltip
                            contentStyle={{
                              backgroundColor: '#0f172a',
                              borderColor: '#334155',
                              borderRadius: '0.75rem',
                              color: '#f8fafc',
                              fontSize: '12px',
                            }}
                          />
                          <Bar dataKey="solveRate" name="Solve Rate %" radius={[6, 6, 0, 0]}>
                            {topics.map((entry) => (
                              <Cell
                                key={entry.topic}
                                fill={getTopicBarColor(entry.classification)}
                              />
                            ))}
                          </Bar>
                        </BarChart>
                      </ResponsiveContainer>
                    </div>
                  </div>

                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
                    <div className="mb-4 flex items-center justify-between">
                      <div className="flex items-center gap-2">
                        <TrendingUp className="h-4 w-4 text-indigo-400" />
                        <h3 className="text-sm font-semibold text-white">Weekly Progress Trend</h3>
                      </div>
                      <span className="text-xs text-slate-400">Attempted vs solved</span>
                    </div>
                    {trends.length === 0 ? (
                      <div className="flex h-64 items-center justify-center text-sm text-slate-400">
                        Log timestamped problems to track weekly trends.
                      </div>
                    ) : (
                      <div className="h-64 w-full">
                        <ResponsiveContainer width="100%" height="100%">
                          <LineChart data={trends} margin={{ top: 8, right: 12, left: -16, bottom: 8 }}>
                            <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                            <XAxis dataKey="week" tick={{ fill: '#94a3b8', fontSize: 11 }} />
                            <YAxis allowDecimals={false} tick={{ fill: '#94a3b8', fontSize: 11 }} />
                            <Tooltip
                              contentStyle={{
                                backgroundColor: '#0f172a',
                                borderColor: '#334155',
                                borderRadius: '0.75rem',
                                color: '#f8fafc',
                                fontSize: '12px',
                              }}
                            />
                            <Line
                              type="monotone"
                              dataKey="problemsAttempted"
                              name="Problems Attempted"
                              stroke="#94a3b8"
                              strokeWidth={2}
                              strokeDasharray="4 4"
                              dot={{ r: 3, fill: '#94a3b8' }}
                            />
                            <Line
                              type="monotone"
                              dataKey="problemsSolved"
                              name="Problems Solved"
                              stroke="#6366f1"
                              strokeWidth={2.5}
                              dot={{ r: 4, fill: '#6366f1' }}
                            />
                          </LineChart>
                        </ResponsiveContainer>
                      </div>
                    )}
                  </div>
                </div>
              </>
            )}
          </div>
        </div>

        {hasHistory && (
          <>
            {weakTopicCards.length > 0 && (
              <div className="rounded-2xl border border-rose-500/25 bg-slate-900/70 p-6">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h2 className="text-base font-semibold text-white">Weak Topics Highlight</h2>
                    <p className="mt-1 text-xs text-slate-400">
                      Up to your top 5 weakest topics (only topics with at least 2 attempts are flagged).
                    </p>
                  </div>
                </div>
                <div className="mt-4 grid gap-3 md:grid-cols-2 lg:grid-cols-3">
                  {weakTopicCards.map((item) => (
                    <div
                      key={item.topic}
                      className="rounded-xl border border-rose-500/30 bg-rose-500/5 p-4"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <h3 className="text-sm font-semibold text-white">{item.topic}</h3>
                        <span className="rounded-full border border-rose-500/30 bg-rose-500/15 px-2 py-0.5 text-[11px] font-medium text-rose-200">
                          Weakness {item.weaknessScore}
                        </span>
                      </div>
                      <p className="mt-2 text-xs text-slate-300">
                        {item.weaknessReason || 'Low solve rate or efficiency relative to target mastery.'}
                      </p>
                      <p className="mt-2 text-[11px] text-slate-400">
                        Recommended next difficulty:{' '}
                        <span className="font-semibold text-indigo-300">
                          {item.recommendedDifficulty || 'EASY'}
                        </span>
                      </p>
                    </div>
                  ))}
                </div>
              </div>
            )}

            <div className="grid gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
                <h2 className="text-base font-semibold text-white">Topic Performance</h2>
                <p className="mt-1 text-xs text-slate-400">
                  Weakness score combines solve rate, time spent, attempts, recency, and difficulty depth.
                </p>

                <div className="mt-4 space-y-3">
                  {topics.map((item) => {
                    const statusLabel = item.status || item.classification || 'MODERATE'
                    return (
                      <div
                        key={item.topic}
                        className="flex items-center justify-between rounded-xl border border-slate-800 bg-slate-950/60 px-4 py-3"
                      >
                        <div>
                          <p className="text-sm font-medium text-white">{item.topic}</p>
                          <p className="text-xs text-slate-400">
                            {item.solved}/{item.totalProblems ?? item.attempted} solved · {item.solveRate}% · Avg{' '}
                            {item.averageTimeMinutes} min · {item.averageAttempts ?? 1} attempts
                          </p>
                        </div>
                        <div className="flex items-center gap-2">
                          <span className="text-xs text-slate-400">Weakness {item.weaknessScore}</span>
                          <span
                            className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                              CLASSIFICATION_BADGES[statusLabel] || CLASSIFICATION_BADGES.MODERATE
                            }`}
                          >
                            {statusLabel}
                          </span>
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
                <h2 className="text-base font-semibold text-white">What to Practice Next</h2>
                <p className="mt-1 text-xs text-slate-400">
                  Deterministic recommendations ranked from your weakness, difficulty, and consistency signals.
                </p>

                <div className="mt-4 space-y-3">
                  {recommendations.map((rec, index) => (
                    <div
                      key={`${rec.topic}-${index}`}
                      className="rounded-xl border border-slate-800 bg-slate-950/60 p-4"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="flex items-center gap-2">
                          <span className="rounded-lg bg-indigo-500/15 px-2 py-0.5 text-xs font-semibold text-indigo-300">
                            {rec.priority}
                          </span>
                          <h3 className="text-sm font-semibold text-white">{rec.topic}</h3>
                        </div>
                        <div className="flex items-center gap-2">
                          <span
                            className={`rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                              DIFFICULTY_BADGES[rec.difficulty] || DIFFICULTY_BADGES.MEDIUM
                            }`}
                          >
                            {rec.difficulty}
                          </span>
                          <span className="text-xs text-slate-300">
                            {rec.recommendedCount} problems
                          </span>
                        </div>
                      </div>
                      <p className="mt-2 text-xs text-slate-300">{rec.reason}</p>
                      <p className="mt-1 text-xs text-slate-400">{rec.advice}</p>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div>
                  <h2 className="text-base font-semibold text-white">Problem History</h2>
                  <p className="text-xs text-slate-400">
                    Filter recorded attempts by topic, difficulty, or solved status.
                  </p>
                </div>

                <div className="flex flex-wrap gap-2">
                  <select
                    value={filterTopic}
                    onChange={(e) => setFilterTopic(e.target.value)}
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200 focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="">All Topics</option>
                    {DSA_TOPICS.map((topic) => (
                      <option key={topic} value={topic}>
                        {topic}
                      </option>
                    ))}
                  </select>

                  <select
                    value={filterDifficulty}
                    onChange={(e) => setFilterDifficulty(e.target.value)}
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200 focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="">All Difficulties</option>
                    <option value="EASY">EASY</option>
                    <option value="MEDIUM">MEDIUM</option>
                    <option value="HARD">HARD</option>
                  </select>

                  <select
                    value={filterSolved}
                    onChange={(e) => setFilterSolved(e.target.value)}
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200 focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="">All Status</option>
                    <option value="true">Solved</option>
                    <option value="false">Unsolved</option>
                  </select>
                </div>
              </div>

              {filteredProblems.length === 0 ? (
                <div className="mt-4 rounded-xl border border-slate-800 bg-slate-950/50 p-6 text-center text-sm text-slate-400">
                  No problem records match your selected filters.
                </div>
              ) : (
                <div className="mt-4 overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-slate-800 text-xs uppercase text-slate-400">
                        <th className="py-2.5 pr-4">Problem</th>
                        <th className="py-2.5 pr-4">Topic</th>
                        <th className="py-2.5 pr-4">Difficulty</th>
                        <th className="py-2.5 pr-4">Status</th>
                        <th className="py-2.5 pr-4">Attempts</th>
                        <th className="py-2.5 pr-4">Time</th>
                        <th className="py-2.5">Date</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/70 text-xs">
                      {filteredProblems.map((problem) => (
                        <tr key={problem.id} className="text-slate-200">
                          <td className="py-3 pr-4 font-medium text-white">{problem.problemName}</td>
                          <td className="py-3 pr-4">{problem.topic}</td>
                          <td className="py-3 pr-4">
                            <span
                              className={`rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                                DIFFICULTY_BADGES[problem.difficulty] || DIFFICULTY_BADGES.MEDIUM
                              }`}
                            >
                              {problem.difficulty}
                            </span>
                          </td>
                          <td className="py-3 pr-4">
                            <span
                              className={
                                problem.solved ? 'font-medium text-emerald-300' : 'font-medium text-rose-300'
                              }
                            >
                              {problem.solved ? 'Solved' : 'Attempted'}
                            </span>
                          </td>
                          <td className="py-3 pr-4">{problem.attempts}</td>
                          <td className="py-3 pr-4">{problem.timeTakenMinutes} min</td>
                          <td className="py-3 text-slate-400">
                            {problem.solvedAt ? new Date(problem.solvedAt).toLocaleDateString() : '-'}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  )
}
