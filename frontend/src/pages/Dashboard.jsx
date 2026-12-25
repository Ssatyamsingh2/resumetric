import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import client from '../api/client.js'
import { useAuth } from '../context/AuthContext.jsx'

export default function Dashboard() {
  const [history, setHistory] = useState(null)
  const [historyError, setHistoryError] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState('')
  const [dragActive, setDragActive] = useState(false)
  const fileRef = useRef(null)
  const navigate = useNavigate()
  const { user } = useAuth()

  useEffect(() => {
    let active = true
    client.get('/api/resume/history')
      .then(({ data }) => {
        if (!active) return
        if (Array.isArray(data)) setHistory(data)
        else setHistoryError(true)
      })
      .catch(() => {
        if (active) setHistoryError(true)
      })

    return () => { active = false }
  }, [])

  const upload = async (file) => {
    if (!file) return
    setError('')
    setUploading(true)
    const formData = new FormData()
    formData.append('file', file)
    try {
      const res = await client.post('/api/resume/analyze', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      navigate(`/results/${res.data.id}`)
    } catch (err) {
      setError(err.response?.data?.message || 'Analysis failed. Try again.')
    } finally {
      setUploading(false)
    }
  }

  const onDrop = (e) => {
    e.preventDefault()
    setDragActive(false)
    upload(e.dataTransfer.files?.[0])
  }

  return (
    <div className="page">
      <div className="page-head">
        <h1>Hi {user?.fullName?.split(' ')[0]}, let's score a resume</h1>
        <p className="muted">Upload a PDF or DOCX — Gemini reads it and grades structure, impact, and skill relevance.</p>
      </div>

      <div
        className={`dropzone ${dragActive ? 'drag' : ''}`}
        onDragOver={(e) => { e.preventDefault(); setDragActive(true) }}
        onDragLeave={() => setDragActive(false)}
        onDrop={onDrop}
        onClick={() => fileRef.current?.click()}
      >
        <input
          ref={fileRef}
          type="file"
          accept=".pdf,.docx"
          hidden
          onChange={(e) => upload(e.target.files?.[0])}
        />
        {uploading ? (
          <p>Analyzing your resume…</p>
        ) : (
          <>
            <p className="dropzone-title">Drop your resume here, or click to browse</p>
            <p className="muted small">PDF or DOCX, up to 5MB</p>
          </>
        )}
      </div>

      {error && <div className="alert-error">{error}</div>}

      <div className="page-head" style={{ marginTop: '2.5rem' }}>
        <h2>Past analyses</h2>
      </div>

      {historyError ? (
        <p className="alert-error" role="alert">Could not load past analyses. Refresh the page to try again.</p>
      ) : history === null ? (
        <p className="muted" role="status">Loading past analyses…</p>
      ) : history.length === 0 ? (
        <p className="muted">No resumes analyzed yet — upload one above to get started.</p>
      ) : (
        <div className="history-list">
          {history.map((h) => (
            <div key={h.id} className="history-row" onClick={() => navigate(`/results/${h.id}`)}>
              <div>
                <p className="history-file">{h.originalFilename}</p>
                <p className="muted small">{new Date(h.createdAt).toLocaleString()}</p>
              </div>
              <div className={`score-pill score-${scoreTier(h.overallScore)}`}>{h.overallScore}</div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

function scoreTier(score) {
  if (score >= 75) return 'high'
  if (score >= 50) return 'mid'
  return 'low'
}
