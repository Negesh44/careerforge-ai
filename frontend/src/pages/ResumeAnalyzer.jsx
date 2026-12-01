import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  FileText,
  Lightbulb,
  Loader2,
  LogOut,
  Sparkles,
  Trash2,
  Upload,
  XCircle,
} from 'lucide-react'
import { useAuth } from '../context/authContext'
import { extractApiErrorMessage } from '../services/api'
import { deleteResume, listResumes, uploadResume } from '../services/resumeApi'

const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024

const SECTION_LABELS = [
  ['contact', 'Contact'],
  ['summary', 'Summary / Objective'],
  ['education', 'Education'],
  ['skills', 'Skills'],
  ['experience', 'Experience'],
  ['internship', 'Internship'],
  ['projects', 'Projects'],
  ['certifications', 'Certifications'],
  ['achievements', 'Achievements'],
  ['languages', 'Languages'],
  ['links', 'Links'],
]

const CONTACT_LABELS = [
  ['emailPresent', 'Email'],
  ['phonePresent', 'Phone'],
  ['linkedinPresent', 'LinkedIn'],
  ['githubPresent', 'GitHub'],
  ['portfolioPresent', 'Portfolio'],
]

export function ResumeAnalyzer() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const fileInputRef = useRef(null)

  const [selectedFile, setSelectedFile] = useState(null)
  const [dragging, setDragging] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [uploadProgress, setUploadProgress] = useState(0)
  const [error, setError] = useState('')
  const [analysis, setAnalysis] = useState(null)
  const [history, setHistory] = useState([])
  const [historyLoading, setHistoryLoading] = useState(true)

  useEffect(() => {
    let active = true
    async function loadResumes() {
      try {
        const items = await listResumes()
        if (active) {
          setHistory(Array.isArray(items) ? items : [])
        }
      } catch {
        if (active) {
          setHistory([])
        }
      } finally {
        if (active) {
          setHistoryLoading(false)
        }
      }
    }
    loadResumes()
    return () => {
      active = false
    }
  }, [])

  function validatePdfFile(file) {
    if (!file) {
      return 'Please select a PDF resume file.'
    }
    const isPdfMime = file.type === 'application/pdf'
    const isPdfExt = file.name.toLowerCase().endsWith('.pdf')
    if (!isPdfMime && !isPdfExt) {
      return 'Only PDF resume files are supported.'
    }
    if (file.size === 0) {
      return 'Resume file must not be empty.'
    }
    if (file.size > MAX_FILE_SIZE_BYTES) {
      return 'Resume file size must not exceed 10 MB.'
    }
    return ''
  }

  function handleFileSelected(file) {
    setError('')
    const validationError = validatePdfFile(file)
    if (validationError) {
      setSelectedFile(null)
      setError(validationError)
      return
    }
    setSelectedFile(file)
  }

  async function handleAnalyzeUpload() {
    const validationError = validatePdfFile(selectedFile)
    if (validationError) {
      setError(validationError)
      return
    }

    setError('')
    setUploading(true)
    setUploadProgress(0)
    try {
      const result = await uploadResume(selectedFile, setUploadProgress)
      setAnalysis(result)
      setSelectedFile(null)
      if (fileInputRef.current) {
        fileInputRef.current.value = ''
      }
      const items = await listResumes().catch(() => null)
      if (Array.isArray(items)) {
        setHistory(items)
      }
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Failed to analyze resume. Please try again.'))
    } finally {
      setUploading(false)
    }
  }

  async function handleDelete(resumeId) {
    setError('')
    try {
      await deleteResume(resumeId)
      setHistory((prev) => prev.filter((item) => item.id !== resumeId))
      if (analysis?.resumeId === resumeId) {
        setAnalysis(null)
      }
    } catch (err) {
      setError(extractApiErrorMessage(err, 'Unable to delete resume.'))
    }
  }

  async function handleLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  const scoreColor =
    (analysis?.atsScore ?? 0) >= 75
      ? 'text-emerald-400'
      : (analysis?.atsScore ?? 0) >= 50
        ? 'text-amber-400'
        : 'text-rose-400'

  return (
    <main className="min-h-screen bg-slate-950 text-slate-100 p-6">
      <div className="mx-auto max-w-5xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-900/70 px-6 py-4 shadow-lg">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-400">
              <Sparkles className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl font-semibold tracking-tight">Resume ATS &amp; NLP Analyzer</h1>
              <p className="text-xs text-slate-400">Signed in as {user?.name || user?.email}</p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <Link
              to="/dashboard"
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-sm text-slate-200 transition hover:bg-slate-800"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>Dashboard</span>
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

        <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-xl">
          <div
            onDragOver={(e) => {
              e.preventDefault()
              setDragging(true)
            }}
            onDragLeave={() => setDragging(false)}
            onDrop={(e) => {
              e.preventDefault()
              setDragging(false)
              handleFileSelected(e.dataTransfer.files?.[0])
            }}
            className={`rounded-2xl border-2 border-dashed p-8 text-center transition ${
              dragging
                ? 'border-indigo-400 bg-indigo-500/10'
                : 'border-slate-700 bg-slate-950/60 hover:border-slate-600'
            }`}
          >
            <Upload className="mx-auto h-10 w-10 text-indigo-400" />
            <p className="mt-3 text-base font-medium text-slate-100">
              Drag and drop your PDF resume here
            </p>
            <p className="mt-1 text-xs text-slate-400">
              Text-based PDF only &bull; Maximum file size: 10 MB
            </p>

            <input
              ref={fileInputRef}
              type="file"
              accept="application/pdf,.pdf"
              className="hidden"
              onChange={(e) => handleFileSelected(e.target.files?.[0])}
            />

            <div className="mt-5 flex flex-wrap items-center justify-center gap-3">
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                disabled={uploading}
                className="rounded-xl border border-slate-700 bg-slate-800 px-4 py-2 text-sm font-medium text-slate-200 transition hover:bg-slate-700 disabled:opacity-60"
              >
                Browse PDF
              </button>
              <button
                type="button"
                onClick={handleAnalyzeUpload}
                disabled={!selectedFile || uploading}
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {uploading && <Loader2 className="h-4 w-4 animate-spin" />}
                <span>{uploading ? `Analyzing (${uploadProgress}%)...` : 'Upload & Analyze'}</span>
              </button>
            </div>

            {selectedFile && (
              <div className="mt-4 inline-flex items-center gap-2 rounded-lg border border-slate-800 bg-slate-900 px-3 py-1.5 text-xs text-slate-300">
                <FileText className="h-4 w-4 text-indigo-400" />
                <span>{selectedFile.name}</span>
                <span className="text-slate-500">
                  ({(selectedFile.size / (1024 * 1024)).toFixed(2)} MB)
                </span>
              </div>
            )}

            {uploading && (
              <div className="mx-auto mt-4 max-w-sm">
                <div className="h-2 w-full overflow-hidden rounded-full bg-slate-800">
                  <div
                    className="h-full bg-indigo-500 transition-all duration-200"
                    style={{ width: `${uploadProgress}%` }}
                  />
                </div>
              </div>
            )}
          </div>

          {error && (
            <div
              role="alert"
              className="mt-4 flex items-center gap-2.5 rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-300"
            >
              <AlertCircle className="h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}
        </section>

        {analysis && (
          <motion.section
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            className="space-y-6"
          >
            <div className="grid gap-6 md:grid-cols-3">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
                <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                  {analysis.scoreLabel || 'CareerForge ATS Compatibility Score'}
                </p>
                <div className="mt-3 flex items-baseline gap-2">
                  <span className={`text-5xl font-bold ${scoreColor}`}>{analysis.atsScore}</span>
                  <span className="text-sm text-slate-400">/ 100</span>
                </div>
                <p className="mt-3 text-xs text-slate-400">
                  Internal CareerForge heuristic score for {analysis.fileName} ({analysis.pageCount}{' '}
                  {analysis.pageCount === 1 ? 'page' : 'pages'}). Not an official score from a
                  commercial ATS provider.
                </p>
              </div>

              <div className="md:col-span-2 rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
                <h2 className="text-sm font-semibold text-slate-200">Resume Metrics</h2>
                <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
                  <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                    <p className="text-xs text-slate-400">Word Count</p>
                    <p className="mt-1 text-xl font-semibold">{analysis.metrics?.wordCount ?? 0}</p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                    <p className="text-xs text-slate-400">Technical Skills</p>
                    <p className="mt-1 text-xl font-semibold">
                      {analysis.metrics?.technicalSkillCount ?? 0}
                    </p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                    <p className="text-xs text-slate-400">Quantified Bullets</p>
                    <p className="mt-1 text-xl font-semibold">
                      {analysis.metrics?.quantifiedBulletCount ?? 0}
                    </p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                    <p className="text-xs text-slate-400">Strong Action Verbs</p>
                    <p className="mt-1 text-xl font-semibold">
                      {analysis.metrics?.strongActionVerbCount ?? 0}
                    </p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                    <p className="text-xs text-slate-400">Soft Skills</p>
                    <p className="mt-1 text-xl font-semibold">
                      {analysis.metrics?.softSkillCount ?? 0}
                    </p>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                    <p className="text-xs text-slate-400">Keyword Density</p>
                    <p className="mt-1 text-xl font-semibold">
                      {analysis.metrics?.keywordDensity ?? 0}%
                    </p>
                  </div>
                </div>
              </div>
            </div>

            <div className="grid gap-6 md:grid-cols-2">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
                <h2 className="text-sm font-semibold text-slate-200">Detected Technical Skills</h2>
                {analysis.skills?.length ? (
                  <div className="mt-3 flex flex-wrap gap-2">
                    {analysis.skills.map((skill) => (
                      <span
                        key={skill}
                        className="rounded-lg border border-indigo-500/30 bg-indigo-500/15 px-2.5 py-1 text-xs font-medium text-indigo-300"
                      >
                        {skill}
                      </span>
                    ))}
                  </div>
                ) : (
                  <p className="mt-3 text-sm text-slate-400">No dictionary skills detected.</p>
                )}

                <h3 className="mt-6 text-sm font-semibold text-slate-200">Contact Completeness</h3>
                <div className="mt-3 flex flex-wrap gap-2">
                  {CONTACT_LABELS.map(([key, label]) => {
                    const present = Boolean(analysis.contact?.[key])
                    return (
                      <span
                        key={key}
                        className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs font-medium ${
                          present
                            ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                            : 'border-slate-700 bg-slate-950 text-slate-400'
                        }`}
                      >
                        {present ? (
                          <CheckCircle2 className="h-3.5 w-3.5" />
                        ) : (
                          <XCircle className="h-3.5 w-3.5" />
                        )}
                        {label}
                      </span>
                    )
                  })}
                </div>
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
                <h2 className="text-sm font-semibold text-slate-200">Detected Sections</h2>
                <div className="mt-3 grid grid-cols-2 gap-2">
                  {SECTION_LABELS.map(([key, label]) => {
                    const present = Boolean(analysis.sections?.[key])
                    return (
                      <div
                        key={key}
                        className={`flex items-center gap-2 rounded-lg border px-3 py-2 text-xs ${
                          present
                            ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                            : 'border-slate-800 bg-slate-950/60 text-slate-500'
                        }`}
                      >
                        {present ? (
                          <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />
                        ) : (
                          <XCircle className="h-3.5 w-3.5 shrink-0" />
                        )}
                        <span>{label}</span>
                      </div>
                    )
                  })}
                </div>
              </div>
            </div>

            <div className="grid gap-6 md:grid-cols-2">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
                <h2 className="flex items-center gap-2 text-sm font-semibold text-slate-200">
                  <AlertCircle className="h-4 w-4 text-amber-400" />
                  <span>Detected Issues</span>
                </h2>
                {analysis.issues?.length ? (
                  <ul className="mt-3 space-y-2 text-sm text-slate-300">
                    {analysis.issues.map((issue) => (
                      <li key={issue} className="rounded-lg bg-slate-950/60 px-3 py-2">
                        {issue}
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-3 text-sm text-emerald-300">No major issues detected.</p>
                )}
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
                <h2 className="flex items-center gap-2 text-sm font-semibold text-slate-200">
                  <Lightbulb className="h-4 w-4 text-indigo-400" />
                  <span>Recommendations</span>
                </h2>
                {analysis.recommendations?.length ? (
                  <ul className="mt-3 space-y-2 text-sm text-slate-300">
                    {analysis.recommendations.map((rec) => (
                      <li key={rec} className="rounded-lg bg-slate-950/60 px-3 py-2">
                        {rec}
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-3 text-sm text-emerald-300">
                    Your resume looks well structured across all key criteria.
                  </p>
                )}
              </div>
            </div>
          </motion.section>
        )}

        <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6 shadow-lg">
          <h2 className="text-sm font-semibold text-slate-200">Your Uploaded Resumes</h2>
          {historyLoading ? (
            <p className="mt-3 text-sm text-slate-400">Loading saved resumes...</p>
          ) : history.length === 0 ? (
            <p className="mt-3 text-sm text-slate-400">No analyzed resumes saved yet.</p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-800">
              {history.map((item) => (
                <li key={item.id} className="flex items-center justify-between gap-4 py-3">
                  <div>
                    <p className="text-sm font-medium text-slate-200">{item.fileName}</p>
                    <p className="text-xs text-slate-400">
                      CareerForge ATS Score: {item.atsScore ?? 'N/A'} / 100
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleDelete(item.id)}
                    aria-label={`Delete ${item.fileName}`}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800/80 px-2.5 py-1.5 text-xs text-slate-300 transition hover:border-rose-500/50 hover:text-rose-300"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    <span>Delete</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </main>
  )
}

export default ResumeAnalyzer
