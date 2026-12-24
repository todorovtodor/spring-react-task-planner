import React from 'react'
import { clock } from '../dates'
import DayStrip from './DayStrip'

const sample = (id, title, from, to, priority, completed = false) =>
  ({ id, title, startTime: `2000-01-01T${from}`, endTime: `2000-01-01T${to}`, priority, completed })

const SAMPLE = [
  sample(1, 'Gym', '07:00', '08:15', 'LOW', true),
  sample(2, 'Dentist', '09:30', '10:30', 'HIGH'),
  sample(3, 'Team review', '13:00', '15:00', 'MEDIUM'),
  sample(4, 'Call with Maria', '14:30', '15:30', 'LOW'),
  sample(5, 'Dinner', '19:00', '21:00', 'MEDIUM')
]

export default function AuthLayout({ title, children }) {
  return (
    <div className="auth">
      <div className="auth-form">
        <p className="brand">Task Planner</p>
        <h1>{title}</h1>
        {children}
      </div>
      <div className="sample" aria-hidden="true">
        <p>Plan your day by the hour. Tasks sync to Google Calendar.</p>
        <DayStrip tasks={SAMPLE} now={11 * 60 + 40} />
        <ul className="rows">
          {SAMPLE.map(task => (
            <li className={`row${task.completed ? ' done' : ''}`} key={task.id}>
              <span className="time">{clock(task.startTime)}–{clock(task.endTime)}</span>
              <span className="title">{task.title}</span>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
