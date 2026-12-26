import { useEffect, useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import client from '../api/client.js'

export default function Results() {
  const { id } = useParams()

  const [analysis, setAnalysis] = useState(null)
  const [jobs, setJobs] = useState([])
  const [jobsLoading, setJobsLoading] = useState(false)
  const [error, setError] = useState('')

  const [country, setCountry] = useState('in')
  const [location, setLocation] = useState('')

  useEffect(() => {
    client.get('/api/resume/history')
      .then((res) => {
        const found = res.data.find((a) => String(a.id) === id)

        if (found) {
          setAnalysis(found)
        } else {
          setError('Analysis not found')
        }
      })
      .catch(() => {
        setError('Could not load analysis')
      })
  }, [id])

  const loadJobs = () => {
    const trimmedLocation = location.trim()

    if (!trimmedLocation) {
      setError('Please enter a location before searching for jobs.')
      return
    }

    setError('')
    setJobs([])
    setJobsLoading(true)

    client.get(`/api/resume/${id}/jobs`, {
      params: {
        country,
        location: trimmedLocation,
      },
    })
      .then((res) => {
        const results = Array.isArray(res.data) ? res.data : []

        setJobs(results)

        if (results.length === 0) {
          setError(
            'No recent matching jobs were found for this location.'
          )
        }
      })
      .catch((err) => {
        setError(
          err.response?.data?.message ||
          'Could not load matching jobs.'
        )
      })
      .finally(() => {
        setJobsLoading(false)
      })
  }

  if (error && !analysis) {
    return (
      <div className="page">
        <p className="alert-error">{error}</p>
      </div>
    )
  }

  if (!analysis) {
    return (
      <div className="page">
        <p className="muted">Loading...</p>
      </div>
    )
  }

  return (
    <div className="page">
      <Link to="/dashboard" className="muted small">
        &larr; Back to dashboard
      </Link>

      <div
        className="page-head"
        style={{ marginTop: '0.75rem' }}
      >
        <h1>{analysis.originalFilename}</h1>

        <p className="muted">
          Analyzed {formatAnalysisDate(analysis.createdAt)}
        </p>
      </div>

      {/* Resume score */}
      <div className="score-hero">
        <div
          className={`score-ring score-${scoreTier(
            analysis.overallScore
          )}`}
        >
          <span>{analysis.overallScore}</span>
          <small>/ 100</small>
        </div>

        <div>
          <h2>Overall score</h2>

          <p className="muted">
            Based on resume structure, quantified impact,
            and skill relevance for software roles.
          </p>
        </div>
      </div>

      {/* Resume feedback */}
      <div className="feedback-grid">
        <div className="feedback-card feedback-good">
          <h3>Strengths</h3>
          <p>{analysis.strengths}</p>
        </div>

        <div className="feedback-card feedback-bad">
          <h3>Weaknesses</h3>
          <p>{analysis.weaknesses}</p>
        </div>

        <div className="feedback-card feedback-suggest">
          <h3>Suggestions</h3>
          <p>{analysis.suggestions}</p>
        </div>
      </div>

      {/* Detected skills */}
      {analysis.detectedSkills && (
        <div className="skills-block">
          <h3>Detected skills</h3>

          <div className="skill-tags">
            {analysis.detectedSkills
              .split(',')
              .map((skill) => skill.trim())
              .filter(Boolean)
              .map((skill) => (
                <span
                  key={skill}
                  className="skill-tag"
                >
                  {skill}
                </span>
              ))}
          </div>
        </div>
      )}

      {/* Matching jobs heading */}
      <div
        className="page-head"
        style={{ marginTop: '2.5rem' }}
      >
        <div>
          <h2>Matching jobs</h2>

          <p className="muted">
            Search recent job listings based on your
            resume and selected location.
          </p>
        </div>
      </div>

      {/* Job search controls */}
      <div className="job-search-panel">
        <div>
          <label htmlFor="country">
            Country
          </label>

          <select
            id="country"
            value={country}
            disabled={jobsLoading}
            onChange={(event) => {
              setCountry(event.target.value)
              setJobs([])
              setError('')
            }}
          >
            <option value="in">India</option>
            <option value="gb">
              United Kingdom
            </option>
            <option value="us">
              United States
            </option>
            <option value="ca">
              Canada
            </option>
            <option value="au">
              Australia
            </option>
            <option value="de">
              Germany
            </option>
            <option value="fr">
              France
            </option>
            <option value="nl">
              Netherlands
            </option>
            <option value="sg">
              Singapore
            </option>
            <option value="ae">
              United Arab Emirates
            </option>
          </select>
        </div>

        <div>
          <label htmlFor="location">
            City / Location
          </label>

          <input
            id="location"
            type="text"
            value={location}
            disabled={jobsLoading}
            onChange={(event) => {
              setLocation(event.target.value)
              setJobs([])
              setError('')
            }}
            onKeyDown={(event) => {
              if (
                event.key === 'Enter' &&
                !jobsLoading
              ) {
                loadJobs()
              }
            }}
            placeholder="e.g. Bengaluru"
          />
        </div>

        <button
          type="button"
          className="btn-primary"
          onClick={loadJobs}
          disabled={jobsLoading}
        >
          {jobsLoading
            ? 'Finding jobs...'
            : 'Find matching jobs'}
        </button>
      </div>

      {/* Job error */}
      {error && (
        <p
          className="alert-error"
          style={{ marginTop: '1rem' }}
        >
          {error}
        </p>
      )}

      {/* Loading */}
      {jobsLoading && (
        <p
          className="muted"
          style={{ marginBottom: '1rem' }}
        >
          Searching recent jobs for{' '}
          <strong>{location.trim()}</strong>...
        </p>
      )}

      {/* Jobs */}
      {!jobsLoading && jobs.length > 0 && (
        <div className="job-list">
          {jobs.map((job, index) => {
            const hasMatchedSkills =
              Array.isArray(job.matchedSkills) &&
              job.matchedSkills.length > 0

            return (
              <a
                key={`${job.redirectUrl || 'job'}-${index}`}
                href={job.redirectUrl}
                target="_blank"
                rel="noreferrer"
                className="job-row"
              >
                <div>
                  {/* Title + score */}
                  <div className="job-title-row">
                    <p className="job-title">
                      {job.title}
                    </p>

                    <span className="job-match-score">
                      {Number.isFinite(job.matchScore)
                        ? `${job.matchScore}% Match`
                        : 'Match unavailable'}
                    </span>
                  </div>

                  {/* Company + location */}
                  <p className="muted small">
                    {job.company || 'Unknown company'}
                    {' · '}
                    {job.location || 'Location not specified'}
                  </p>

                  {/* Matched skills */}
                  {hasMatchedSkills ? (
                    <div className="matched-skills">
                      {job.matchedSkills.map(
                        (skill) => (
                          <span
                            key={skill}
                            className="matched-skill"
                          >
                            ✓ {skill}
                          </span>
                        )
                      )}
                    </div>
                  ) : (
                    <p className="muted small">
                      Limited skill evidence from job
                      listing
                    </p>
                  )}

                  {/* Posted time */}
                  {job.postedAt && (
                    <p className="muted small">
                      Posted{' '}
                      {formatPostedDate(
                        job.postedAt
                      )}
                    </p>
                  )}
                </div>

                {/* Right-side metadata */}
                <div className="job-meta">
                  <span className="muted small">
                    {job.salaryRange ||
                      'Salary not disclosed'}
                  </span>

                  <span className="job-open-label">
                    View job →
                  </span>
                </div>
              </a>
            )
          })}
        </div>
      )}

      {/* No results after successful search */}
      {!jobsLoading &&
        !error &&
        jobs.length === 0 &&
        location.trim() && (
          <div
            className="feedback-card"
            style={{ marginTop: '1rem' }}
          >
            <h3>No jobs loaded</h3>

            <p>
              Run the search to find recent jobs for{' '}
              <strong>{location.trim()}</strong>.
            </p>
          </div>
        )}
    </div>
  )
}

function scoreTier(score) {
  if (score >= 75) {
    return 'high'
  }

  if (score >= 50) {
    return 'mid'
  }

  return 'low'
}

function formatAnalysisDate(value) {
  if (!value) {
    return 'Unknown'
  }

  const date = new Date(value)

  if (Number.isNaN(date.getTime())) {
    return 'Unknown'
  }

  return date.toLocaleString()
}

function formatPostedDate(value) {
  if (!value) {
    return 'recently'
  }

  const date = new Date(value)

  if (Number.isNaN(date.getTime())) {
    return 'recently'
  }

  const now = new Date()
  const diffMs = now.getTime() - date.getTime()

  if (diffMs < 0) {
    return 'recently'
  }

  const diffHours = Math.floor(
    diffMs / (1000 * 60 * 60)
  )

  if (diffHours < 1) {
    return 'just now'
  }

  if (diffHours < 24) {
    return `${diffHours}h ago`
  }

  const diffDays = Math.floor(
    diffHours / 24
  )

  if (diffDays === 1) {
    return '1 day ago'
  }

  if (diffDays < 30) {
    return `${diffDays} days ago`
  }

  return date.toLocaleDateString()
}