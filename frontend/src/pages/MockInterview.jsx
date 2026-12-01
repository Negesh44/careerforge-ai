import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Award,
  CheckCircle2,
  ClipboardList,
  History,
  Loader2,
  Mic,
  Play,
  RotateCcw,
  Sparkles,
} from 'lucide-react'
import { extractApiErrorMessage } from '../services/api'
import {
  finishInterview,
  getInterview,
  startInterview,
  submitAnswer,
} from '../services/interviewApi'

const INTERVIEW_TYPES = [
  { value: 'TECHNICAL', label: 'Technical' },
  { value: 'HR', label: 'HR' },
  { value: 'BEHAVIORAL', label: 'Behavioral' },
  { value: 'MIXED', label: 'Mixed' },
]

const TARGET_ROLES = [
  'Software Engineer',
  'Full Stack Developer',
  'Java Developer',
  'Python Developer',
  'AI/ML Engineer',
  'Data Analyst',
  'Data Scientist',
  'Backend Developer',
  'Frontend Developer',
]

const PERFORMANCE_BADGES = {
  EXCELLENT: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300',
  VERY_GOOD: 'border-indigo-500/30 bg-indigo-500/10 text-indigo-300',
  GOOD: 'border-cyan-500/30 bg-cyan-500/10 text-cyan-300',
  DEVELOPING: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  NEEDS_MAJOR_IMPROVEMENT: 'border-rose-500/30 bg-rose-500/10 text-rose-300',
}

export function MockInterview() {
  const [searchParams, setSearchParams] = useSearchParams()
  const reportIdParam = searchParams.get('id')

  const [type, setType] = useState('TECHNICAL')
  const [targetRole, setTargetRole] = useState('Software Engineer')
  const [questionCount, setQuestionCount] = useState(5)

  const [session, setSession] = useState(null)
  const [currentQuestion, setCurrentQuestion] = useState(null)
  const [answerText, setAnswerText] = useState('')
  const [latestEvaluation, setLatestEvaluation] = useState(null)
  const [pendingNextQuestion, setPendingNextQuestion] = useState(null)
  const [hasMoreQuestions, setHasMoreQuestions] = useState(false)
  const [report, setReport] = useState(null)

  const [loadingReport, setLoadingReport] = useState(Boolean(reportIdParam))
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!reportIdParam) {
      return undefined
    }
    let active = true
    getInterview(reportIdParam)
      .then((data) => {
        if (!active) return
        setReport(data)
        setSession(null)
        setCurrentQuestion(null)
        setLatestEvaluation(null)
        setError('')
      })
      .catch((err) => {
        if (!active) return
        setError(extractApiErrorMessage(err, 'Failed to load interview report.'))
      })
      .finally(() => {
        if (active) {
          setLoadingReport(false)
        }
      })

    return () => {
      active = false
    }
  }, [reportIdParam])

  const handleStart = async (event) => {
    event.preventDefault()
    if (busy) return

    setBusy(true)
    setError('')
    setReport(null)
    setLatestEvaluation(null)
    setPendingNextQuestion(null)
    if (reportIdParam) {
      setSearchParams({})
    }

    try {
      const data = await startInterview({
        type,
        targetRole,
        questionCount: Number(questionCount),
      })
      setSession(data)
      setCurrentQuestion(data.currentQuestion)
      setAnswerText('')
      setHasMoreQuestions(data.totalQuestions > 1)
    } catch (err) {
      setError(
        extractApiErrorMessage(
          err,
          'Unable to start mock interview. Ensure the AI service and LLM provider are configured.',
        ),
      )
    } finally {
      setBusy(false)
    }
  }

  const handleSubmitAnswer = async (event) => {
    event.preventDefault()
    const trimmed = answerText.trim()
    if (!trimmed || busy || !session?.interviewId) {
      return
    }

    setBusy(true)
    setError('')

    try {
      const data = await submitAnswer(session.interviewId, trimmed)
      setLatestEvaluation({
        ...data.evaluation,
        questionText: currentQuestion?.question || '',
        questionNumber: data.answeredQuestionNumber,
      })
      setPendingNextQuestion(data.nextQuestion || null)
      setHasMoreQuestions(Boolean(data.hasMoreQuestions))
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Unable to evaluate answer right now.'))
    } finally {
      setBusy(false)
    }
  }

  const handleNextQuestion = () => {
    if (pendingNextQuestion) {
      setCurrentQuestion(pendingNextQuestion)
      setPendingNextQuestion(null)
      setLatestEvaluation(null)
      setAnswerText('')
    }
  }

  const handleFinish = async () => {
    if (busy || !session?.interviewId) return
    setBusy(true)
    setError('')

    try {
      const finalData = await finishInterview(session.interviewId)
      setReport(finalData)
      setSession(null)
      setCurrentQuestion(null)
      setLatestEvaluation(null)
      setPendingNextQuestion(null)
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Unable to finish interview and generate final report.'))
    } finally {
      setBusy(false)
    }
  }

  const handleReset = () => {
    setSession(null)
    setCurrentQuestion(null)
    setLatestEvaluation(null)
    setPendingNextQuestion(null)
    setReport(null)
    setAnswerText('')
    setError('')
    if (reportIdParam) {
      setSearchParams({})
    }
  }

  return (
    <div className="min-h-screen bg-slate-950 px-6 py-8 text-slate-100">
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <Link
              to="/dashboard"
              className="inline-flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-900/70 px-3 py-2 text-sm text-slate-300 transition hover:bg-slate-800"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Dashboard</span>
            </Link>
            <div className="flex items-center gap-2.5">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500/15 ring-1 ring-indigo-500/30">
                <Mic className="h-5 w-5 text-indigo-400" />
              </div>
              <div>
                <h1 className="text-xl font-semibold text-white">AI Mock Interview</h1>
                <p className="text-xs text-slate-400">
                  Practice realistic interviews and get instant AI feedback.
                </p>
              </div>
            </div>
          </div>

          <Link
            to="/mock-interview/history"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3.5 py-2 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
          >
            <History className="h-4 w-4" />
            <span>Interview History</span>
          </Link>
        </div>

        {error && (
          <div className="flex items-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-200">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {loadingReport ? (
          <div className="flex min-h-[260px] flex-col items-center justify-center gap-3 rounded-2xl border border-slate-800 bg-slate-900/70 p-8">
            <Loader2 className="h-7 w-7 animate-spin text-indigo-400" />
            <p className="text-sm text-slate-400">Loading interview report...</p>
          </div>
        ) : report ? (
          <div className="space-y-6">
            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl">
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <Award className="h-5 w-5 text-indigo-400" />
                    <h2 className="text-lg font-semibold text-white">Interview Complete</h2>
                  </div>
                  <p className="mt-1 text-xs text-slate-400">
                    {report.targetRole} · {report.type} · {report.questionCount} questions
                  </p>
                </div>

                <div className="flex items-center gap-3">
                  <div className="text-right">
                    <p className="text-2xl font-bold text-white">{report.overallScore} / 100</p>
                  </div>
                  <span
                    className={`rounded-full border px-3 py-1 text-xs font-medium ${
                      PERFORMANCE_BADGES[report.performanceLevel] || PERFORMANCE_BADGES.DEVELOPING
                    }`}
                  >
                    {report.performanceLevel}
                  </span>
                </div>
              </div>

              <div className="mt-6 grid gap-4 md:grid-cols-2">
                <div className="rounded-xl border border-emerald-500/25 bg-emerald-500/5 p-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-emerald-300">
                    Strengths
                  </h3>
                  <ul className="mt-2 space-y-1.5 text-sm text-slate-200">
                    {(report.strengths || []).map((item, idx) => (
                      <li key={idx}>• {item}</li>
                    ))}
                  </ul>
                </div>

                <div className="rounded-xl border border-amber-500/25 bg-amber-500/5 p-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-amber-300">
                    Weak Areas
                  </h3>
                  <ul className="mt-2 space-y-1.5 text-sm text-slate-200">
                    {(report.weaknesses || []).map((item, idx) => (
                      <li key={idx}>• {item}</li>
                    ))}
                  </ul>
                </div>
              </div>

              <div className="mt-4 rounded-xl border border-indigo-500/25 bg-indigo-500/5 p-4">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-indigo-300">
                  Recommendations
                </h3>
                <ul className="mt-2 space-y-1.5 text-sm text-slate-200">
                  {(report.recommendations || []).map((item, idx) => (
                    <li key={idx}>• {item}</li>
                  ))}
                </ul>
              </div>

              <div className="mt-6 flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={handleReset}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500"
                >
                  <RotateCcw className="h-4 w-4" />
                  <span>Start New Interview</span>
                </button>
                <Link
                  to="/mock-interview/history"
                  className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:bg-slate-800"
                >
                  <History className="h-4 w-4" />
                  <span>View History</span>
                </Link>
              </div>
            </div>

            {report.questions && report.questions.length > 0 && (
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
                <div className="mb-4 flex items-center gap-2">
                  <ClipboardList className="h-5 w-5 text-indigo-400" />
                  <h3 className="text-base font-semibold text-white">Question-by-Question Breakdown</h3>
                </div>
                <div className="space-y-4">
                  {report.questions.map((qa) => (
                    <div
                      key={qa.questionNumber}
                      className="rounded-xl border border-slate-800 bg-slate-950/70 p-4"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="text-xs font-medium text-indigo-300">
                          Question {qa.questionNumber} · {qa.topic} ({qa.difficulty})
                        </span>
                        {qa.evaluation && (
                          <span className="rounded-full border border-slate-700 bg-slate-900 px-2.5 py-0.5 text-xs font-semibold text-white">
                            {qa.evaluation.score} / 100
                          </span>
                        )}
                      </div>
                      <p className="mt-2 text-sm font-medium text-white">{qa.question}</p>
                      {qa.answer && (
                        <p className="mt-2 text-xs text-slate-300">
                          <span className="font-semibold text-slate-400">Your Answer:</span> {qa.answer}
                        </p>
                      )}
                      {qa.evaluation && (
                        <p className="mt-2 text-xs text-slate-300">
                          <span className="font-semibold text-slate-400">Feedback:</span>{' '}
                          {qa.evaluation.feedback}
                        </p>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        ) : !session ? (
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl">
            <div className="mb-5 flex items-center gap-2">
              <Sparkles className="h-5 w-5 text-indigo-400" />
              <h2 className="text-base font-semibold text-white">Configure Your Mock Session</h2>
            </div>

            <form onSubmit={handleStart} className="space-y-5">
              <div className="grid gap-4 sm:grid-cols-3">
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">
                    Interview Type
                  </label>
                  <select
                    value={type}
                    onChange={(e) => setType(e.target.value)}
                    disabled={busy}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  >
                    {INTERVIEW_TYPES.map((item) => (
                      <option key={item.value} value={item.value}>
                        {item.label}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">
                    Target Role
                  </label>
                  <select
                    value={targetRole}
                    onChange={(e) => setTargetRole(e.target.value)}
                    disabled={busy}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  >
                    {TARGET_ROLES.map((role) => (
                      <option key={role} value={role}>
                        {role}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-medium text-slate-300">
                    Number of Questions (3–10)
                  </label>
                  <input
                    type="number"
                    min="3"
                    max="10"
                    value={questionCount}
                    onChange={(e) => setQuestionCount(e.target.value)}
                    disabled={busy}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white focus:border-indigo-500 focus:outline-none"
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={busy}
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:opacity-50"
              >
                {busy ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Starting Interview...</span>
                  </>
                ) : (
                  <>
                    <Play className="h-4 w-4" />
                    <span>Start Interview</span>
                  </>
                )}
              </button>
            </form>
          </div>
        ) : latestEvaluation ? (
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="text-xs font-medium uppercase tracking-wide text-indigo-300">
                  Evaluation · Question {latestEvaluation.questionNumber} of {session.totalQuestions}
                </p>
                <h2 className="mt-1 text-base font-semibold text-white">
                  {latestEvaluation.questionText}
                </h2>
              </div>
              <div className="rounded-xl border border-indigo-500/30 bg-indigo-500/10 px-4 py-2 text-center">
                <p className="text-xl font-bold text-white">{latestEvaluation.score} / 100</p>
              </div>
            </div>

            <p className="mt-4 text-sm text-slate-200">{latestEvaluation.feedback}</p>

            <div className="mt-5 grid gap-4 md:grid-cols-2">
              <div className="rounded-xl border border-emerald-500/25 bg-emerald-500/5 p-4">
                <h3 className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-emerald-300">
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  <span>Strengths</span>
                </h3>
                <ul className="mt-2 space-y-1 text-sm text-slate-200">
                  {(latestEvaluation.strengths || []).map((item, idx) => (
                    <li key={idx}>• {item}</li>
                  ))}
                </ul>
              </div>

              <div className="rounded-xl border border-amber-500/25 bg-amber-500/5 p-4">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-amber-300">
                  Improvements
                </h3>
                <ul className="mt-2 space-y-1 text-sm text-slate-200">
                  {(latestEvaluation.weaknesses || []).map((item, idx) => (
                    <li key={idx}>• {item}</li>
                  ))}
                </ul>
                {latestEvaluation.improvement && (
                  <p className="mt-2 text-xs text-amber-200">
                    Tip: {latestEvaluation.improvement}
                  </p>
                )}
              </div>
            </div>

            <div className="mt-6 flex flex-wrap gap-3">
              {hasMoreQuestions && pendingNextQuestion ? (
                <>
                  <button
                    type="button"
                    onClick={handleNextQuestion}
                    disabled={busy}
                    className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500"
                  >
                    <span>Next Question</span>
                    <ArrowRight className="h-4 w-4" />
                  </button>
                  <button
                    type="button"
                    onClick={handleFinish}
                    disabled={busy}
                    className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800 px-4 py-2.5 text-sm font-medium text-slate-200 transition hover:bg-slate-700"
                  >
                    <span>Finish Early</span>
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={handleFinish}
                  disabled={busy}
                  className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-5 py-2.5 text-sm font-medium text-white transition hover:bg-emerald-500 disabled:opacity-50"
                >
                  {busy ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      <span>Generating Final Report...</span>
                    </>
                  ) : (
                    <>
                      <Award className="h-4 w-4" />
                      <span>Finish & View Report</span>
                    </>
                  )}
                </button>
              )}
            </div>
          </div>
        ) : (
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-800 pb-4">
              <div>
                <p className="text-xs font-medium uppercase tracking-wide text-indigo-300">
                  Question {currentQuestion?.questionNumber} of {session.totalQuestions}
                </p>
                <p className="mt-0.5 text-xs text-slate-400">
                  {session.targetRole} · {session.type}
                </p>
              </div>
              <div className="flex items-center gap-2">
                {currentQuestion?.topic && (
                  <span className="rounded-lg border border-slate-700 bg-slate-950 px-2.5 py-1 text-xs text-slate-300">
                    {currentQuestion.topic}
                  </span>
                )}
                {currentQuestion?.difficulty && (
                  <span className="rounded-lg border border-indigo-500/30 bg-indigo-500/10 px-2.5 py-1 text-xs text-indigo-300">
                    {currentQuestion.difficulty}
                  </span>
                )}
              </div>
            </div>

            <div className="mt-5">
              <p className="text-lg font-medium leading-relaxed text-white">
                {currentQuestion?.question}
              </p>
            </div>

            <form onSubmit={handleSubmitAnswer} className="mt-5 space-y-4">
              <textarea
                rows={6}
                required
                value={answerText}
                onChange={(e) => setAnswerText(e.target.value)}
                disabled={busy}
                placeholder="Write a clear, structured answer with concrete technical details or STAR examples..."
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-4 py-3 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none disabled:opacity-50"
              />

              <div className="flex flex-wrap items-center justify-between gap-3">
                <button
                  type="submit"
                  disabled={busy || !answerText.trim()}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:opacity-50"
                >
                  {busy ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      <span>Evaluating Answer...</span>
                    </>
                  ) : (
                    <span>Submit Answer</span>
                  )}
                </button>

                {currentQuestion?.questionNumber > 1 && (
                  <button
                    type="button"
                    onClick={handleFinish}
                    disabled={busy}
                    className="rounded-xl border border-slate-700 bg-slate-900 px-4 py-2 text-xs font-medium text-slate-300 transition hover:bg-slate-800 disabled:opacity-50"
                  >
                    Finish Interview Now
                  </button>
                )}
              </div>
            </form>
          </div>
        )}
      </div>
    </div>
  )
}
