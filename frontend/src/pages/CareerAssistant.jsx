import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertCircle,
  ArrowLeft,
  BookOpen,
  Bot,
  Loader2,
  Send,
  Sparkles,
  Trash2,
  User as UserIcon,
} from 'lucide-react'
import { extractApiErrorMessage } from '../services/api'
import { sendCareerChatMessage } from '../services/careerAssistantApi'

const STARTER_QUESTIONS = [
  'How can I improve my placement readiness?',
  'How should I prepare DSA in 30 days?',
  'What makes a resume ATS friendly?',
  'How should I prepare for an AI/ML interview?',
  'What should I improve before applying for software jobs?',
]

export function CareerAssistant() {
  const [messages, setMessages] = useState([])
  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')
  const endOfChatRef = useRef(null)

  useEffect(() => {
    endOfChatRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, sending])

  const submitQuestion = async (rawQuestion) => {
    const trimmed = rawQuestion.trim()
    if (!trimmed || sending) {
      return
    }

    const userTurn = {
      id: `${Date.now()}-user`,
      role: 'user',
      content: trimmed,
    }
    const historyPayload = messages
      .slice(-8)
      .map((item) => ({ role: item.role, content: item.content }))

    setMessages((prev) => [...prev, userTurn])
    setInput('')
    setError('')
    setSending(true)

    try {
      const data = await sendCareerChatMessage({
        message: trimmed,
        history: historyPayload,
        topK: 5,
      })

      const assistantTurn = {
        id: `${Date.now()}-assistant`,
        role: 'assistant',
        content: data.answer,
        sources: Array.isArray(data.sources) ? data.sources : [],
        userContextUsed: Array.isArray(data.userContextUsed) ? data.userContextUsed : [],
      }
      setMessages((prev) => [...prev, assistantTurn])
    } catch (err) {
      setError(
        extractApiErrorMessage(
          err,
          'Career Assistant is currently unavailable. Verify that the RAG service and LLM provider are configured.',
        ),
      )
    } finally {
      setSending(false)
    }
  }

  const handleFormSubmit = (event) => {
    event.preventDefault()
    submitQuestion(input)
  }

  const handleKeyDown = (event) => {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      submitQuestion(input)
    }
  }

  const handleClear = () => {
    if (sending) return
    setMessages([])
    setError('')
  }

  return (
    <div className="min-h-screen bg-slate-950 px-6 py-8 text-slate-100">
      <div className="mx-auto flex max-w-4xl flex-col gap-5">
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
                <Bot className="h-5 w-5 text-indigo-400" />
              </div>
              <div>
                <h1 className="text-xl font-semibold text-white">Career Assistant</h1>
                <p className="text-xs text-slate-400">
                  Your AI-powered placement and career mentor.
                </p>
              </div>
            </div>
          </div>

          {messages.length > 0 && (
            <button
              type="button"
              onClick={handleClear}
              disabled={sending}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs font-medium text-slate-300 transition hover:bg-slate-800 disabled:opacity-50"
            >
              <Trash2 className="h-3.5 w-3.5" />
              <span>Clear Chat</span>
            </button>
          )}
        </div>

        <div className="rounded-xl border border-indigo-500/20 bg-indigo-500/5 px-4 py-2.5 text-xs text-indigo-200">
          Answers are grounded in CareerForge knowledge documents and your personal CareerForge analytics when available—never guarantees of placement or invented hiring policies.
        </div>

        <div className="flex min-h-[460px] flex-col justify-between rounded-2xl border border-slate-800 bg-slate-900/70 shadow-xl">
          <div className="max-h-[560px] flex-1 space-y-4 overflow-y-auto p-5">
            {messages.length === 0 ? (
              <div className="flex h-full flex-col items-center justify-center py-8 text-center">
                <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-indigo-500/10 ring-1 ring-indigo-500/30">
                  <Sparkles className="h-6 w-6 text-indigo-400" />
                </div>
                <h2 className="text-base font-semibold text-white">
                  Ask for Grounded Placement & Career Advice
                </h2>
                <p className="mt-1 max-w-md text-xs text-slate-400">
                  Start with one of the suggested questions below or ask your own question about DSA, resumes, interviews, or target roles.
                </p>

                <div className="mt-6 flex flex-wrap justify-center gap-2.5">
                  {STARTER_QUESTIONS.map((question) => (
                    <button
                      key={question}
                      type="button"
                      onClick={() => submitQuestion(question)}
                      disabled={sending}
                      className="rounded-xl border border-slate-700 bg-slate-950/70 px-3.5 py-2 text-left text-xs text-slate-200 transition hover:border-indigo-500/50 hover:bg-slate-800 disabled:opacity-50"
                    >
                      {question}
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              messages.map((msg) => {
                const isUser = msg.role === 'user'
                return (
                  <div
                    key={msg.id}
                    className={`flex gap-3 ${isUser ? 'justify-end' : 'justify-start'}`}
                  >
                    {!isUser && (
                      <div className="mt-1 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-indigo-500/15 ring-1 ring-indigo-500/30">
                        <Bot className="h-4 w-4 text-indigo-400" />
                      </div>
                    )}

                    <div
                      className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm leading-relaxed ${
                        isUser
                          ? 'bg-indigo-600 text-white'
                          : 'border border-slate-800 bg-slate-950/80 text-slate-100'
                      }`}
                    >
                      <div className="whitespace-pre-wrap">{msg.content}</div>

                      {!isUser && msg.userContextUsed && msg.userContextUsed.length > 0 && (
                        <div className="mt-3 flex flex-wrap items-center gap-1.5 border-t border-slate-800/80 pt-2.5 text-[11px] text-slate-400">
                          <span>Personalized with:</span>
                          {msg.userContextUsed.map((label) => (
                            <span
                              key={label}
                              className="rounded-md border border-emerald-500/30 bg-emerald-500/10 px-2 py-0.5 text-emerald-300"
                            >
                              {label}
                            </span>
                          ))}
                        </div>
                      )}

                      {!isUser && msg.sources && msg.sources.length > 0 && (
                        <div className="mt-3 border-t border-slate-800/80 pt-2.5">
                          <div className="mb-1.5 flex items-center gap-1.5 text-[11px] font-medium uppercase tracking-wide text-slate-400">
                            <BookOpen className="h-3.5 w-3.5 text-indigo-400" />
                            <span>Sources</span>
                          </div>
                          <div className="flex flex-wrap gap-1.5">
                            {msg.sources.map((src, idx) => (
                              <span
                                key={`${src.document || src.source}-${idx}`}
                                className="rounded-lg border border-slate-700 bg-slate-900 px-2.5 py-1 text-[11px] text-slate-300"
                              >
                                {src.source || `${src.category} / ${src.topic}`}
                              </span>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>

                    {isUser && (
                      <div className="mt-1 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-slate-800 text-slate-300">
                        <UserIcon className="h-4 w-4" />
                      </div>
                    )}
                  </div>
                )
              })
            )}

            {sending && (
              <div className="flex items-center gap-3">
                <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-indigo-500/15 ring-1 ring-indigo-500/30">
                  <Bot className="h-4 w-4 text-indigo-400" />
                </div>
                <div className="inline-flex items-center gap-2 rounded-2xl border border-slate-800 bg-slate-950/80 px-4 py-3 text-xs text-slate-300">
                  <Loader2 className="h-4 w-4 animate-spin text-indigo-400" />
                  <span>Retrieving CareerForge guidance and generating answer...</span>
                </div>
              </div>
            )}

            <div ref={endOfChatRef} />
          </div>

          <div className="border-t border-slate-800 p-4">
            {error && (
              <div className="mb-3 flex items-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 px-3.5 py-2.5 text-xs text-rose-200">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}

            <form onSubmit={handleFormSubmit} className="flex items-end gap-3">
              <textarea
                rows={2}
                value={input}
                onChange={(e) => setInput(e.target.value)}
                onKeyDown={handleKeyDown}
                placeholder="Ask me anything about placements, DSA, resumes, interviews, or careers..."
                disabled={sending}
                className="flex-1 resize-none rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none disabled:opacity-50"
              />
              <button
                type="submit"
                disabled={sending || !input.trim()}
                className="inline-flex h-11 items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:opacity-50"
              >
                {sending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
                <span>Send</span>
              </button>
            </form>
            <p className="mt-2 text-[11px] text-slate-500">
              Press Enter to send, Shift + Enter for a new line.
            </p>
          </div>
        </div>
      </div>
    </div>
  )
}
