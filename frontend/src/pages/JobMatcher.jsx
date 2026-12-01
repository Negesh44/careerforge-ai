import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import {
  AlertCircle,
  ArrowLeft,
  Briefcase,
  CheckCircle2,
  FileText,
  Filter,
  Lightbulb,
  Loader2,
  LogOut,
  MapPin,
  RefreshCw,
  Sparkles,
  XCircle,
} from 'lucide-react'
import { useAuth } from '../context/authContext'
import { extractApiErrorMessage } from '../services/api'
import { getJobMatches } from '../services/jobApi'

function ScoreBar({ label, value, colorClass }) {
  const clamped = Math.max(0, Math.min(100, Number(value) || 0))
  return (
    <div>
      <div className="flex items-center justify-between text-xs mb-1">
        <span className="text-slate-400">{label}</span>
        <span className="font-medium text-slate-200">{clamped.toFixed(1)}%</span>
      </div>
      <div className="h-2 w-full overflow-hidden rounded-full bg-slate-800">
        <div
          className={`h-full rounded-full transition-all duration-300 ${colorClass}`}
          style={{ width: `${clamped}%` }}
        />
      </div>
    </div>
  )
}

export function JobMatcher() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  const [limit, setLimit] = useState(10)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [missingResume, setMissingResume] = useState(false)
  const [matchData, setMatchData] = useState(null)

  const [roleFilter, setRoleFilter] = useState('')
  const [locationFilter, setLocationFilter] = useState('ALL')
  const [employmentFilter, setEmploymentFilter] = useState('ALL')
  const [minScoreFilter, setMinScoreFilter] = useState(0)

  const applyMatchError = useCallback((err) => {
    const status = err?.response?.status
    const message = err?.response?.data?.message || ''
    if (status === 400 && message.toLowerCase().includes('resume')) {
      setMissingResume(true)
      setError('Upload a resume to generate personalized job matches.')
    } else if (status === 503 || status === 502) {
      setError('Job matching service is currently unavailable.')
    } else {
      setError(extractApiErrorMessage(err, 'Job matching service is currently unavailable.'))
    }
    setMatchData(null)
  }, [])

  useEffect(() => {
    let active = true
    getJobMatches(limit)
      .then((data) => {
        if (active) {
          setMatchData(data)
          setError('')
          setMissingResume(false)
        }
      })
      .catch((err) => {
        if (active) {
          applyMatchError(err)
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })
    return () => {
      active = false
    }
  }, [limit, applyMatchError])

  async function handleRetry() {
    setLoading(true)
    setError('')
    setMissingResume(false)
    try {
      const data = await getJobMatches(limit)
      setMatchData(data)
    } catch (err) {
      applyMatchError(err)
    } finally {
      setLoading(false)
    }
  }

  function handleLimitChange(newLimit) {
    setLoading(true)
    setError('')
    setMissingResume(false)
    setLimit(newLimit)
  }

  async function handleLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  const allMatches = useMemo(() => matchData?.matches || [], [matchData])

  const availableLocations = useMemo(() => {
    const unique = new Set(allMatches.map((job) => job.location).filter(Boolean))
    return ['ALL', ...Array.from(unique).sort()]
  }, [allMatches])

  const availableEmploymentTypes = useMemo(() => {
    const unique = new Set(allMatches.map((job) => job.employmentType).filter(Boolean))
    return ['ALL', ...Array.from(unique).sort()]
  }, [allMatches])

  const filteredMatches = useMemo(() => {
    const query = roleFilter.trim().toLowerCase()
    return allMatches.filter((job) => {
      if (query) {
        const matchesTitle = job.title?.toLowerCase().includes(query)
        const matchesDesc = job.description?.toLowerCase().includes(query)
        if (!matchesTitle && !matchesDesc) {
          return false
        }
      }
      if (locationFilter !== 'ALL' && job.location !== locationFilter) {
        return false
      }
      if (employmentFilter !== 'ALL' && job.employmentType !== employmentFilter) {
        return false
      }
      if ((job.matchScore ?? 0) < minScoreFilter) {
        return false
      }
      return true
    })
  }, [allMatches, roleFilter, locationFilter, employmentFilter, minScoreFilter])

  return (
    <main className="min-h-screen bg-slate-950 text-slate-100 p-6">
      <div className="mx-auto max-w-6xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-900/70 px-6 py-4 shadow-lg">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-400">
              <Sparkles className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl font-semibold tracking-tight">AI Job Matcher</h1>
              <p className="text-xs text-slate-400">
                Semantic + normalized skill matching for {user?.name || user?.email}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <Link
              to="/dashboard"
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-sm text-slate-200 transition hover:bg-slate-800"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Dashboard</span>
            </Link>
            <Link
              to="/resume-analyzer"
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-sm text-slate-200 transition hover:bg-slate-800"
            >
              <FileText className="h-4 w-4" />
              <span>Resume Analyzer</span>
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-sm text-slate-200 transition hover:bg-slate-800"
            >
              <LogOut className="h-4 w-4" />
              <span>Logout</span>
            </button>
          </div>
        </header>

        {loading && (
          <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-10 text-center shadow-lg">
            <Loader2 className="mx-auto h-8 w-8 animate-spin text-indigo-400" />
            <p className="mt-3 text-sm text-slate-300">
              Computing semantic similarity and skill matches across sample job postings...
            </p>
          </section>
        )}

        {!loading && error && (
          <section
            role="alert"
            className="rounded-2xl border border-rose-500/30 bg-rose-500/10 p-6 text-rose-200 shadow-lg"
          >
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <AlertCircle className="h-5 w-5 shrink-0 text-rose-300" />
                <div>
                  <p className="text-sm font-medium">{error}</p>
                  <p className="mt-1 text-xs text-rose-300/80">
                    {missingResume
                      ? 'Analyze a text-based PDF resume first so the matcher can build your semantic profile.'
                      : 'Ensure the Spring Boot backend and FastAPI Sentence Transformer service are running.'}
                  </p>
                </div>
              </div>

              {missingResume ? (
                <Link
                  to="/resume-analyzer"
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-indigo-500"
                >
                  <FileText className="h-4 w-4" />
                  <span>Go to Resume Analyzer</span>
                </Link>
              ) : (
                <button
                  type="button"
                  onClick={handleRetry}
                  className="inline-flex items-center gap-2 rounded-xl border border-rose-400/40 bg-rose-500/20 px-4 py-2 text-sm font-medium text-rose-100 transition hover:bg-rose-500/30"
                >
                  <RefreshCw className="h-4 w-4" />
                  <span>Retry</span>
                </button>
              )}
            </div>
          </section>
        )}

        {!loading && matchData && (
          <>
            <section className="grid gap-4 sm:grid-cols-3">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5 shadow-lg">
                <p className="text-xs uppercase tracking-wider text-slate-400">Jobs Analyzed</p>
                <p className="mt-2 text-3xl font-bold text-slate-100">{matchData.jobsAnalyzed}</p>
                <p className="mt-1 text-xs text-slate-400">Sample development job catalog</p>
              </div>
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5 shadow-lg">
                <p className="text-xs uppercase tracking-wider text-slate-400">Best Match</p>
                <p className="mt-2 text-3xl font-bold text-emerald-400">
                  {Number(matchData.bestMatchScore || 0).toFixed(1)}%
                </p>
                <p className="mt-1 text-xs text-slate-400">Top ranked CareerForge match</p>
              </div>
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5 shadow-lg">
                <p className="text-xs uppercase tracking-wider text-slate-400">Average Match Score</p>
                <p className="mt-2 text-3xl font-bold text-indigo-400">
                  {Number(matchData.averageMatchScore || 0).toFixed(1)}%
                </p>
                <p className="mt-1 text-xs text-slate-400">{matchData.formula}</p>
              </div>
            </section>

            <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5 shadow-lg">
              <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
                <div className="flex items-center gap-2 text-sm font-semibold text-slate-200">
                  <Filter className="h-4 w-4 text-indigo-400" />
                  <span>Filter Matches</span>
                </div>
                <div className="flex items-center gap-2 text-xs text-slate-400">
                  <span>Show top:</span>
                  <select
                    aria-label="Result limit"
                    value={limit}
                    onChange={(e) => handleLimitChange(Number(e.target.value))}
                    className="rounded-lg border border-slate-700 bg-slate-950 px-2.5 py-1 text-xs text-slate-200"
                  >
                    <option value={10}>10 jobs</option>
                    <option value={20}>20 jobs</option>
                  </select>
                </div>
              </div>

              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                <div>
                  <label htmlFor="filter-role" className="block text-xs text-slate-400 mb-1">
                    Role / Keyword
                  </label>
                  <input
                    id="filter-role"
                    type="text"
                    value={roleFilter}
                    onChange={(e) => setRoleFilter(e.target.value)}
                    placeholder="e.g. Java, ML, React"
                    className="w-full rounded-xl border border-slate-700 bg-slate-950/80 px-3 py-2 text-sm text-slate-100 placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
                  />
                </div>

                <div>
                  <label htmlFor="filter-location" className="block text-xs text-slate-400 mb-1">
                    Location
                  </label>
                  <select
                    id="filter-location"
                    value={locationFilter}
                    onChange={(e) => setLocationFilter(e.target.value)}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950/80 px-3 py-2 text-sm text-slate-100 focus:border-indigo-500 focus:outline-none"
                  >
                    {availableLocations.map((loc) => (
                      <option key={loc} value={loc}>
                        {loc === 'ALL' ? 'All locations' : loc}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="filter-employment" className="block text-xs text-slate-400 mb-1">
                    Employment Type
                  </label>
                  <select
                    id="filter-employment"
                    value={employmentFilter}
                    onChange={(e) => setEmploymentFilter(e.target.value)}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950/80 px-3 py-2 text-sm text-slate-100 focus:border-indigo-500 focus:outline-none"
                  >
                    {availableEmploymentTypes.map((type) => (
                      <option key={type} value={type}>
                        {type === 'ALL' ? 'All types' : type}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="filter-score" className="block text-xs text-slate-400 mb-1">
                    Min Match Score: {minScoreFilter}%
                  </label>
                  <input
                    id="filter-score"
                    type="range"
                    min={0}
                    max={90}
                    step={5}
                    value={minScoreFilter}
                    onChange={(e) => setMinScoreFilter(Number(e.target.value))}
                    className="mt-2 w-full accent-indigo-500"
                  />
                </div>
              </div>
            </section>

            {filteredMatches.length === 0 ? (
              <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-8 text-center text-sm text-slate-400 shadow-lg">
                No suitable jobs found. Try lowering the minimum match score or clearing filters.
              </section>
            ) : (
              <section className="space-y-4">
                {filteredMatches.map((job, idx) => (
                  <motion.article
                    key={job.jobId}
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ duration: 0.2, delay: Math.min(idx * 0.03, 0.25) }}
                    className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg"
                  >
                    <div className="flex flex-wrap items-start justify-between gap-4">
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <h2 className="text-lg font-semibold text-slate-100">{job.title}</h2>
                          {job.sampleData && (
                            <span className="rounded-md border border-slate-700 bg-slate-800 px-2 py-0.5 text-[11px] text-slate-400">
                              Sample Posting
                            </span>
                          )}
                        </div>
                        <div className="mt-1.5 flex flex-wrap items-center gap-4 text-xs text-slate-400">
                          <span className="inline-flex items-center gap-1 text-slate-300">
                            <Briefcase className="h-3.5 w-3.5 text-indigo-400" />
                            {job.company}
                          </span>
                          <span className="inline-flex items-center gap-1">
                            <MapPin className="h-3.5 w-3.5" />
                            {job.location}
                          </span>
                          <span>{job.employmentType}</span>
                          <span>{job.experienceRequired}</span>
                        </div>
                      </div>

                      <div className="rounded-xl border border-indigo-500/30 bg-indigo-500/15 px-4 py-2 text-right">
                        <p className="text-[11px] uppercase tracking-wider text-indigo-300">
                          Match Score
                        </p>
                        <p className="text-2xl font-bold text-indigo-200">
                          {Number(job.matchScore).toFixed(1)}%
                        </p>
                      </div>
                    </div>

                    <p className="mt-3 text-sm text-slate-300">{job.description}</p>

                    <div className="mt-4 grid gap-4 sm:grid-cols-3">
                      <ScoreBar
                        label="Overall Match"
                        value={job.matchScore}
                        colorClass="bg-indigo-500"
                      />
                      <ScoreBar
                        label="Semantic Similarity"
                        value={job.semanticScore}
                        colorClass="bg-cyan-500"
                      />
                      <ScoreBar
                        label="Skill Match"
                        value={job.skillScore}
                        colorClass="bg-emerald-500"
                      />
                    </div>

                    <div className="mt-5 grid gap-4 md:grid-cols-2">
                      <div>
                        <p className="text-xs font-medium text-slate-300 mb-2">Matching Skills</p>
                        {job.matchingSkills?.length ? (
                          <div className="flex flex-wrap gap-1.5">
                            {job.matchingSkills.map((skill) => (
                              <span
                                key={skill}
                                className="inline-flex items-center gap-1 rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-2.5 py-1 text-xs text-emerald-300"
                              >
                                <CheckCircle2 className="h-3 w-3" />
                                {skill}
                              </span>
                            ))}
                          </div>
                        ) : (
                          <p className="text-xs text-slate-500">No direct required-skill overlap yet.</p>
                        )}
                      </div>

                      <div>
                        <p className="text-xs font-medium text-slate-300 mb-2">Missing Skills</p>
                        {job.missingSkills?.length ? (
                          <div className="flex flex-wrap gap-1.5">
                            {job.missingSkills.map((skill) => (
                              <span
                                key={skill}
                                className="inline-flex items-center gap-1 rounded-lg border border-amber-500/30 bg-amber-500/10 px-2.5 py-1 text-xs text-amber-300"
                              >
                                <XCircle className="h-3 w-3" />
                                {skill}
                              </span>
                            ))}
                          </div>
                        ) : (
                          <p className="text-xs text-emerald-300">All required skills matched.</p>
                        )}
                      </div>
                    </div>

                    <div className="mt-4 rounded-xl border border-slate-800 bg-slate-950/60 p-3.5 text-xs text-slate-300 space-y-1.5">
                      <p className="font-medium text-slate-200">{job.whyItMatches}</p>
                      {job.recommendations?.length > 0 && (
                        <div className="flex items-start gap-2 text-slate-400">
                          <Lightbulb className="h-3.5 w-3.5 mt-0.5 shrink-0 text-indigo-400" />
                          <span>{job.recommendations.join(' ')}</span>
                        </div>
                      )}
                    </div>
                  </motion.article>
                ))}
              </section>
            )}

            <p className="text-center text-xs text-slate-500">
              Job postings shown above are sample development records (not live openings). Match scores
              are CareerForge ranking metrics combining Sentence Transformer similarity and normalized
              skill coverage, not official recruiter or ATS scores.
            </p>
          </>
        )}
      </div>
    </main>
  )
}

export default JobMatcher
