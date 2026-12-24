import React, { useState } from 'react'
import { plusHour } from '../dates'

const EMPTY = { title: '', start: '', end: '', priority: 'MEDIUM' }

// Used to add a task and, when onCancel is given, to edit one inside its row.
export default function TaskForm({ initial = EMPTY, onSubmit, onCancel }) {
  const [form, setForm] = useState(initial)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const editing = Boolean(onCancel)

  const set = changes => setForm(previous => ({ ...previous, ...changes }))

  function changeStart(start) {
    // Also replace an end we filled in earlier: the picker reports half-typed years while typing.
    const follow = !form.end || form.end === plusHour(form.start)
    set(follow ? { start, end: plusHour(start) } : { start })
  }

  async function handleSubmit(e) {
    e.preventDefault()
    if (!form.title.trim()) return setError('Give the task a title.')
    if (form.start && form.end && new Date(form.end) <= new Date(form.start)) {
      return setError('End time must be after start time')
    }
    setSaving(true)
    setError('')
    try {
      await onSubmit({
        title: form.title,
        startTime: form.start || null,
        endTime: form.end || null,
        priority: form.priority
      })
      if (!editing) setForm(EMPTY)
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <form
      className={`task-form${editing ? ' editing' : ''}`}
      onSubmit={handleSubmit}
      onKeyDown={e => { if (editing && e.key === 'Escape') onCancel() }}
    >
      <label className="title-field">
        Title
        <input value={form.title} maxLength={255} required autoFocus={editing} onChange={e => set({ title: e.target.value })} />
      </label>
      <label>
        Start
        <input type="datetime-local" value={form.start} required={!editing} onChange={e => changeStart(e.target.value)} />
      </label>
      <label>
        End
        <input type="datetime-local" value={form.end} required={!editing} onChange={e => set({ end: e.target.value })} />
      </label>
      <label>
        Priority
        <select value={form.priority} onChange={e => set({ priority: e.target.value })}>
          <option value="LOW">Low</option>
          <option value="MEDIUM">Medium</option>
          <option value="HIGH">High</option>
        </select>
      </label>
      <div className="actions">
        <button type="submit" className="btn primary" disabled={saving}>
          {editing ? (saving ? 'Saving...' : 'Save') : (saving ? 'Adding...' : 'Add task')}
        </button>
        {editing && <button type="button" className="btn" onClick={onCancel}>Cancel</button>}
      </div>
      {error && <p className="error" role="alert">{error}</p>}
    </form>
  )
}
