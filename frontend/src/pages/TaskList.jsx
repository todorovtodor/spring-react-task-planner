import React, { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { dayKey, dayLabel, groupByDay } from '../dates'
import DayStrip from '../components/DayStrip'
import TaskForm from '../components/TaskForm'
import TaskRow from '../components/TaskRow'

const FILTERS = [
  { id: 'all', label: 'All', test: () => true },
  { id: 'active', label: 'Active', test: task => !task.completed },
  { id: 'completed', label: 'Completed', test: task => task.completed }
]

async function call(url, options, fallback) {
  const res = await fetch(url, options)
  if (!res.ok) throw new Error((await res.json().catch(() => ({}))).message || fallback)
  return res
}

const json = (method, body) => ({ method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })

export default function TaskList() {
  const navigate = useNavigate()
  const [tasks, setTasks] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [filter, setFilter] = useState('all')
  const [newId, setNewId] = useState(null)
  const [now, setNow] = useState(() => new Date())

  useEffect(() => {
    fetchTasks()
    const clockTimer = setInterval(() => setNow(new Date()), 60_000)
    return () => clearInterval(clockTimer)
  }, [])

  async function fetchTasks() {
    try {
      const res = await fetch('/api/tasks')
      if (!res.ok) {
        if (res.status === 401) navigate('/login')
        throw new Error('Failed to fetch tasks')
      }
      setTasks(await res.json())
      setError('')
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  async function createTask(fields) {
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone
    const res = await call('/api/tasks', json('POST', { ...fields, timeZone }), 'Failed to create task')
    setNewId((await res.json().catch(() => null))?.id)
    await fetchTasks()
  }

  async function updateTask(task, changes, fallback) {
    const { title, startTime, endTime, priority, completed, timeZone } = task
    const body = { title, startTime, endTime, priority, completed, timeZone, ...changes }
    await call(`/api/tasks/${task.id}`, json('PUT', body), fallback)
    await fetchTasks()
  }

  async function deleteTask(task) {
    await call(`/api/tasks/${task.id}`, { method: 'DELETE' }, 'Failed to delete task')
    await fetchTasks()
  }

  const today = dayKey(now)
  const shown = tasks.filter(FILTERS.find(f => f.id === filter).test)
  const { upcoming, undated, earlier } = groupByDay(shown, today)

  const rows = dayTasks => (
    <ul className="rows">
      {dayTasks.map(task => <TaskRow key={task.id} task={task} onUpdate={updateTask} onDelete={deleteTask} />)}
    </ul>
  )

  const day = ([key, dayTasks]) => (
    <section className="day" key={key}>
      <h2>{dayLabel(key, now)}</h2>
      <DayStrip
        tasks={dayTasks}
        now={key === today ? now.getHours() * 60 + now.getMinutes() : null}
        newId={newId}
      />
      {rows(dayTasks)}
    </section>
  )

  return (
    <>
      <h1 className="sr-only">Tasks</h1>
      <TaskForm onSubmit={createTask} />

      {loading ? <p className="note" role="status">Loading tasks...</p> : (
        <>
          {error && <p className="error" role="alert">{error}</p>}

          {tasks.length > 0 && (
            <div className="filters" role="group" aria-label="Show">
              {FILTERS.map(f => (
                <button key={f.id} type="button" aria-pressed={filter === f.id} onClick={() => setFilter(f.id)}>
                  {f.label} ({tasks.filter(f.test).length})
                </button>
              ))}
            </div>
          )}

          {tasks.length === 0 && !error && <p className="note">Nothing planned yet. Add your first task above.</p>}
          {tasks.length > 0 && shown.length === 0 && (
            <p className="note">{filter === 'completed' ? 'Nothing completed yet.' : 'Everything is done.'}</p>
          )}

          {upcoming.map(day)}
          {undated.length > 0 && (
            <section className="day">
              <h2>No date</h2>
              {rows(undated)}
            </section>
          )}
          {earlier.length > 0 && (
            <details className="earlier">
              <summary>Earlier ({earlier.reduce((sum, [, dayTasks]) => sum + dayTasks.length, 0)})</summary>
              {earlier.map(day)}
            </details>
          )}
        </>
      )}
    </>
  )
}
