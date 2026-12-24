import React from 'react'
import { clock, layoutStrip } from '../dates'

const HOURS = [0, 3, 6, 9, 12, 15, 18, 21]
const percent = minutes => `${(minutes / (24 * 60)) * 100}%`

function describe(tasks) {
  const from = tasks.map(t => t.startTime).sort()[0]
  const to = tasks.map(t => t.endTime || t.startTime).sort().at(-1)
  const end = to.slice(0, 10) > from.slice(0, 10) ? '24:00' : clock(to)
  return `${tasks.length} ${tasks.length === 1 ? 'task' : 'tasks'} between ${clock(from)} and ${end}`
}

export default function DayStrip({ tasks, now = null, newId }) {
  const timed = tasks.filter(task => task.startTime)
  if (timed.length === 0) return null

  return (
    <div className="strip" role="img" aria-label={describe(timed)}>
      <div className="strip-ruler">
        {HOURS.map(hour => <span key={hour}>{hour}</span>)}
        <b>24</b>
      </div>
      <div className="strip-lanes">
        {layoutStrip(timed).map((lane, index) => (
          <div className="strip-lane" key={index}>
            {lane.map(({ task, start, end }) => (
              <i
                key={task.id}
                className={`block ${(task.priority || 'MEDIUM').toLowerCase()}${task.completed ? ' done' : ''}${task.id === newId ? ' grow' : ''}`}
                style={{ left: percent(start), width: percent(end - start) }}
                title={task.title}
              >
                <span>{task.title}</span>
              </i>
            ))}
          </div>
        ))}
        {now !== null && <span className="now" style={{ left: percent(now) }} />}
      </div>
    </div>
  )
}
