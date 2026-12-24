// API times are local wall-clock strings ("2026-12-24T10:00:00"), so they are read
// by position or as local time and never converted to or from UTC.
const DAY = 24 * 60
const pad = (n, width = 2) => String(n).padStart(width, '0')

export const dayKey = date => `${pad(date.getFullYear(), 4)}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
export const clock = value => value.slice(11, 16)
export const minutesOf = value => Number(value.slice(11, 13)) * 60 + Number(value.slice(14, 16))

export function plusHour(value) {
  if (!value) return ''
  const date = new Date(new Date(value).getTime() + 60 * 60 * 1000)
  return `${dayKey(date)}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function dayLabel(key, now) {
  if (key === dayKey(now)) return 'Today'
  if (key === dayKey(new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1))) return 'Tomorrow'
  const date = new Date(`${key}T00:00`)
  const weekday = date.toLocaleDateString('en-GB', { weekday: 'long' })
  const month = date.toLocaleDateString('en-GB', { month: 'long' })
  const year = date.getFullYear() === now.getFullYear() ? '' : ` ${date.getFullYear()}`
  return `${weekday} ${date.getDate()} ${month}${year}`
}

export function groupByDay(tasks, today) {
  const days = new Map()
  const undated = []
  const timed = tasks.filter(task => {
    if (!task.startTime) undated.push(task)
    return task.startTime
  })
  for (const task of timed.sort((a, b) => a.startTime.localeCompare(b.startTime))) {
    const key = task.startTime.slice(0, 10)
    if (!days.has(key)) days.set(key, [])
    days.get(key).push(task)
  }
  const all = [...days]
  return {
    upcoming: all.filter(([key]) => key >= today),
    undated,
    earlier: all.filter(([key]) => key < today).reverse()
  }
}

// Positions one day's tasks on a 24-hour ruler, in minutes. Overlapping tasks go to the
// first free lane; a task crossing midnight is cut at the end of the day it starts on.
export function layoutStrip(tasks, minLength = 20) {
  const spans = tasks.filter(task => task.startTime).map(task => {
    const start = Math.min(minutesOf(task.startTime), DAY - minLength)
    let end = start
    if (task.endTime) {
      end = task.endTime.slice(0, 10) > task.startTime.slice(0, 10) ? DAY : minutesOf(task.endTime)
    }
    return { task, start, end: Math.max(end, start + minLength) }
  }).sort((a, b) => a.start - b.start)

  const lanes = []
  for (const span of spans) {
    const free = lanes.find(lane => lane[lane.length - 1].end <= span.start)
    if (free) free.push(span)
    else lanes.push([span])
  }
  return lanes
}
