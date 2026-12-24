import React, { useEffect, useRef, useState } from 'react'
import { clock } from '../dates'
import TaskForm from './TaskForm'

const PRIORITY = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High' }

export default function TaskRow({ task, onUpdate, onDelete }) {
  const [editing, setEditing] = useState(false)
  const [busy, setBusy] = useState('')
  const [error, setError] = useState('')
  const [toggled, setToggled] = useState(false)
  const editButton = useRef(null)
  const returnFocus = useRef(false)

  useEffect(() => {
    if (!editing && returnFocus.current) {
      returnFocus.current = false
      editButton.current?.focus()
    }
  }, [editing])

  function closeEditor() {
    returnFocus.current = true
    setEditing(false)
  }

  async function run(action, request) {
    setBusy(action)
    setError('')
    try {
      await request()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy('')
    }
  }

  function toggle() {
    setToggled(true)
    run('toggle', () => onUpdate(task, { completed: !task.completed }, 'Failed to toggle task'))
  }

  function remove() {
    if (confirm('Delete this task?')) run('delete', () => onDelete(task))
  }

  const priority = task.priority || 'MEDIUM'

  if (editing) {
    return (
      <li className="row">
        <TaskForm
          initial={{
            title: task.title,
            start: task.startTime?.slice(0, 16) || '',
            end: task.endTime?.slice(0, 16) || '',
            priority
          }}
          onSubmit={async fields => {
            await onUpdate(task, fields, 'Failed to update task')
            closeEditor()
          }}
          onCancel={closeEditor}
        />
      </li>
    )
  }

  const nextDay = task.startTime && task.endTime && task.endTime.slice(0, 10) > task.startTime.slice(0, 10)

  return (
    <li className={`row${task.completed ? ' done' : ''}`}>
      <span className="time">
        {task.startTime && clock(task.startTime)}
        {task.endTime && `–${clock(task.endTime)}`}
        {nextDay && <small> next day</small>}
      </span>
      <label className={`check${toggled ? ' toggled' : ''}`}>
        <input type="checkbox" checked={task.completed} disabled={busy !== ''} onChange={toggle} />
        <span className="sr-only">Done: {task.title}</span>
      </label>
      <div className="what">
        <span className="title">{task.title}</span>
        <span className={`priority ${priority.toLowerCase()}`}>{PRIORITY[priority]}</span>
      </div>
      <div className="actions">
        <button type="button" ref={editButton} className="btn quiet" aria-label={`Edit ${task.title}`} onClick={() => setEditing(true)}>
          Edit
        </button>
        <button type="button" className="btn quiet danger" aria-label={`Delete ${task.title}`} disabled={busy !== ''} onClick={remove}>
          {busy === 'delete' ? 'Deleting...' : 'Delete'}
        </button>
      </div>
      {error && <p className="error" role="alert">{error}</p>}
    </li>
  )
}
