import React, { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'

export default function TaskList({ user }) {
  const navigate = useNavigate()
  const [tasks, setTasks] = useState([])
  const [newTask, setNewTask] = useState({ title: '', startDate: '', startTime: '', endDate: '', endTime: '' })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [editingId, setEditingId] = useState(null)
  const [editForm, setEditForm] = useState({})
  const [filter, setFilter] = useState('all')

  useEffect(() => {
    fetchTasks()
  }, [])

  async function fetchTasks() {
    try {
      setLoading(true)
      const res = await fetch(`/api/tasks`)
      if (!res.ok) {
        if (res.status === 401) navigate('/login')
        throw new Error('Failed to fetch tasks')
      }
      const data = await res.json()
      setTasks(data)
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  async function handleAddTask(e) {
    e.preventDefault()
    if (!newTask.title.trim() || !newTask.startDate || !newTask.startTime || !newTask.endDate || !newTask.endTime) return

    // Validate date/time range
    const startDateTime = new Date(`${newTask.startDate}T${newTask.startTime}`)
    const endDateTime = new Date(`${newTask.endDate}T${newTask.endTime}`)
    
    if (endDateTime <= startDateTime) {
      setError('End time must be after start time')
      return
    }

    // Combine date and time into ISO datetime format
    const startTime = `${newTask.startDate}T${newTask.startTime}`
    const endTime = `${newTask.endDate}T${newTask.endTime}`
    
    // Get user's timezone
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone

    try {
      const res = await fetch(`/api/tasks`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ title: newTask.title, startTime, endTime, timeZone })
      })
      if (!res.ok) throw new Error((await res.json().catch(() => ({}))).message || 'Failed to create task')
      setNewTask({ title: '', startDate: '', startTime: '', endDate: '', endTime: '' })
      setError('')
      fetchTasks()
    } catch (err) {
      setError(err.message)
    }
  }

  async function handleToggleTask(id, completed) {
    try {
      const task = tasks.find(t => t.id === id)
      if (!task) return
      
      const res = await fetch(`/api/tasks/${id}`, { 
        method: 'PUT', 
        headers: { 'Content-Type': 'application/json' }, 
        body: JSON.stringify({ 
          title: task.title,
          startTime: task.startTime,
          endTime: task.endTime,
          priority: task.priority,
          completed: !completed 
        }) 
      })
      if (!res.ok) throw new Error((await res.json().catch(() => ({}))).message || 'Failed to toggle task')
      fetchTasks()
    } catch (err) {
      setError(err.message)
    }
  }

  async function handleDeleteTask(id) {
    if (!confirm('Delete this task?')) return
    try {
      const res = await fetch(`/api/tasks/${id}`, { method: 'DELETE' })
      if (!res.ok) throw new Error('Failed to delete task')
      fetchTasks()
    } catch (err) {
      setError(err.message)
    }
  }

  async function handleEditTask(id, formData = null) {
    const data = formData || editForm
    try {
      const res = await fetch(`/api/tasks/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data)
      })
      if (!res.ok) throw new Error((await res.json().catch(() => ({}))).message || 'Failed to update task')
      setEditingId(null)
      fetchTasks()
    } catch (err) {
      setError(err.message)
    }
  }

  function startEdit(task) {
    setEditingId(task.id)
    const startDate = task.startTime ? task.startTime.split('T')[0] : ''
    const startTimeStr = task.startTime ? task.startTime.split('T')[1].substring(0, 5) : ''
    const endDate = task.endTime ? task.endTime.split('T')[0] : ''
    const endTimeStr = task.endTime ? task.endTime.split('T')[1].substring(0, 5) : ''
    setEditForm({ title: task.title, startDate, startTime: startTimeStr, endDate, endTime: endTimeStr })
  }

  const filteredTasks = tasks.filter(task => {
    if (filter === 'completed') return task.completed
    if (filter === 'active') return !task.completed
    return true
  })

  if (loading) return <div className="container">Loading tasks...</div>

  return (
    <div className="task-page">
      <h1>My Tasks</h1>
      {error && <div className="error">{error}</div>}

      <form onSubmit={handleAddTask} className="task-form">
        <input
          type="text"
          placeholder="Task title..."
          value={newTask.title}
          onChange={e => setNewTask({...newTask, title: e.target.value})}
          required
          style={{ marginBottom: '10px' }}
        />
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '15px', marginBottom: '10px' }}>
          <div>
            <label style={{ display: 'block', marginBottom: '5px', fontWeight: 'bold' }}>Start Date</label>
            <input
              type="date"
              value={newTask.startDate}
              onChange={e => setNewTask({...newTask, startDate: e.target.value})}
              required
              style={{ width: '100%', padding: '8px' }}
            />
            <label style={{ display: 'block', marginTop: '8px', marginBottom: '5px', fontWeight: 'bold' }}>Start Time</label>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '5px' }}>
              <div>
                <label style={{ fontSize: '12px' }}>Hours</label>
                <select
                  value={newTask.startTime ? newTask.startTime.split(':')[0] : ''}
                  onChange={e => {
                    const minutes = newTask.startTime ? newTask.startTime.split(':')[1] : '00'
                    setNewTask({...newTask, startTime: `${String(e.target.value).padStart(2, '0')}:${minutes}`})
                  }}
                  required
                  style={{ width: '100%', padding: '8px' }}
                >
                  <option value="">Select hour</option>
                  {Array.from({length: 24}, (_, i) => (
                    <option key={i} value={String(i).padStart(2, '0')}>{String(i).padStart(2, '0')}</option>
                  ))}
                </select>
              </div>
              <div>
                <label style={{ fontSize: '12px' }}>Minutes</label>
                <select
                  value={newTask.startTime ? newTask.startTime.split(':')[1] : ''}
                  onChange={e => {
                    const hours = newTask.startTime ? newTask.startTime.split(':')[0] : '00'
                    setNewTask({...newTask, startTime: `${hours}:${String(e.target.value).padStart(2, '0')}`})
                  }}
                  required
                  style={{ width: '100%', padding: '8px' }}
                >
                  <option value="">Select minute</option>
                  {[0, 15, 30, 45].map(i => (
                    <option key={i} value={String(i).padStart(2, '0')}>{String(i).padStart(2, '0')}</option>
                  ))}
                </select>
              </div>
            </div>
          </div>
          
          <div>
            <label style={{ display: 'block', marginBottom: '5px', fontWeight: 'bold' }}>End Date</label>
            <input
              type="date"
              value={newTask.endDate}
              onChange={e => setNewTask({...newTask, endDate: e.target.value})}
              required
              style={{ width: '100%', padding: '8px' }}
            />
            <label style={{ display: 'block', marginTop: '8px', marginBottom: '5px', fontWeight: 'bold' }}>End Time</label>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '5px' }}>
              <div>
                <label style={{ fontSize: '12px' }}>Hours</label>
                <select
                  value={newTask.endTime ? newTask.endTime.split(':')[0] : ''}
                  onChange={e => {
                    const minutes = newTask.endTime ? newTask.endTime.split(':')[1] : '00'
                    setNewTask({...newTask, endTime: `${String(e.target.value).padStart(2, '0')}:${minutes}`})
                  }}
                  required
                  style={{ width: '100%', padding: '8px' }}
                >
                  <option value="">Select hour</option>
                  {Array.from({length: 24}, (_, i) => (
                    <option key={i} value={String(i).padStart(2, '0')}>{String(i).padStart(2, '0')}</option>
                  ))}
                </select>
              </div>
              <div>
                <label style={{ fontSize: '12px' }}>Minutes</label>
                <select
                  value={newTask.endTime ? newTask.endTime.split(':')[1] : ''}
                  onChange={e => {
                    const hours = newTask.endTime ? newTask.endTime.split(':')[0] : '00'
                    setNewTask({...newTask, endTime: `${hours}:${String(e.target.value).padStart(2, '0')}`})
                  }}
                  required
                  style={{ width: '100%', padding: '8px' }}
                >
                  <option value="">Select minute</option>
                  {[0, 15, 30, 45].map(i => (
                    <option key={i} value={String(i).padStart(2, '0')}>{String(i).padStart(2, '0')}</option>
                  ))}
                </select>
              </div>
            </div>
          </div>
        </div>
        <button type="submit" className="btn btn-primary" style={{ width: '100%', padding: '10px' }}>Add Task</button>
      </form>

      <div className="filter-buttons">
        <button
          className={`btn ${filter === 'all' ? 'btn-active' : ''}`}
          onClick={() => setFilter('all')}
        >
          All ({tasks.length})
        </button>
        <button
          className={`btn ${filter === 'active' ? 'btn-active' : ''}`}
          onClick={() => setFilter('active')}
        >
          Active ({tasks.filter(t => !t.completed).length})
        </button>
        <button
          className={`btn ${filter === 'completed' ? 'btn-active' : ''}`}
          onClick={() => setFilter('completed')}
        >
          Completed ({tasks.filter(t => t.completed).length})
        </button>
      </div>

      <div className="task-list">
        {filteredTasks.map(task => (
          <div key={task.id} className={`task-item ${task.completed ? 'completed' : ''}`}>
            {editingId === task.id ? (
              <div className="task-edit">
                <input
                  type="text"
                  value={editForm.title}
                  onChange={e => setEditForm({...editForm, title: e.target.value})}
                  className="edit-input"
                />
                <div style={{ display: 'flex', gap: '10px' }}>
                  <div>
                    <label>Start</label>
                    <input
                      type="date"
                      value={editForm.startDate}
                      onChange={e => setEditForm({...editForm, startDate: e.target.value})}
                      className="edit-input"
                    />
                    <input
                      type="time"
                      value={editForm.startTime}
                      onChange={e => setEditForm({...editForm, startTime: e.target.value})}
                      className="edit-input"
                    />
                  </div>
                  <div>
                    <label>End</label>
                    <input
                      type="date"
                      value={editForm.endDate}
                      onChange={e => setEditForm({...editForm, endDate: e.target.value})}
                      className="edit-input"
                    />
                    <input
                      type="time"
                      value={editForm.endTime}
                      onChange={e => setEditForm({...editForm, endTime: e.target.value})}
                      className="edit-input"
                    />
                  </div>
                </div>
                <div className="edit-buttons">
                  <button className="btn btn-small" onClick={() => {
                    const startTime = `${editForm.startDate}T${editForm.startTime}`
                    const endTime = `${editForm.endDate}T${editForm.endTime}`
                    handleEditTask(task.id, {
                      title: editForm.title,
                      startTime,
                      endTime,
                      completed: task.completed,
                      priority: task.priority
                    })
                  }}>Save</button>
                  <button className="btn btn-small" onClick={() => setEditingId(null)}>Cancel</button>
                </div>
              </div>
            ) : (
              <>
                <div className="task-content">
                  <input
                    type="checkbox"
                    checked={task.completed}
                    onChange={() => handleToggleTask(task.id, task.completed)}
                  />
                  <div className="task-text">
                    <h3>{task.title}</h3>
                    {task.startTime && task.endTime && (
                      <small>
                        {new Date(task.startTime).toLocaleString()} - {new Date(task.endTime).toLocaleTimeString()}
                      </small>
                    )}
                  </div>
                </div>
                <div className="task-actions">
                  <button className="btn btn-small" onClick={() => startEdit(task)}>Edit</button>
                  <button className="btn btn-small btn-danger" onClick={() => handleDeleteTask(task.id)}>Delete</button>
                </div>
              </>
            )}
          </div>
        ))}
      </div>
    </div>
  )
}
