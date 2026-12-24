import test from 'node:test'
import assert from 'node:assert/strict'
import { groupByDay, layoutStrip, plusHour } from './dates.js'

const task = (title, startTime, endTime) => ({ title, startTime, endTime })
const lanes = (...tasks) => layoutStrip(tasks).map(lane => lane.map(s => [s.task.title, s.start, s.end]))

test('overlapping tasks get their own lanes and a free lane is used again', () => {
  assert.deepEqual(lanes(
    task('b', '2026-12-24T10:30:00', '2026-12-24T12:00:00'),
    task('a', '2026-12-24T10:00:00', '2026-12-24T11:00:00'),
    task('c', '2026-12-24T11:00:00', '2026-12-24T11:30:00')
  ), [[['a', 600, 660], ['c', 660, 690]], [['b', 630, 720]]])
})

test('a task that crosses midnight ends with its day', () => {
  assert.deepEqual(lanes(task('night train', '2026-12-24T22:00:00', '2026-12-25T06:00:00')), [[['night train', 1320, 1440]]])
})

test('short tasks and tasks without an end stay visible inside the day', () => {
  assert.deepEqual(lanes(task('call', '2026-12-24T09:00:00', '2026-12-24T09:05:00')), [[['call', 540, 560]]])
  assert.deepEqual(lanes(task('late', '2026-12-24T23:59:00', null)), [[['late', 1420, 1440]]])
})

test('past days come last, newest first, and undated tasks are kept', () => {
  const { upcoming, undated, earlier } = groupByDay([
    task('tomorrow', '2026-12-25T08:00:00'), task('someday', null), task('today', '2026-12-24T08:00:00'),
    task('old', '2026-12-01T08:00:00'), task('yesterday', '2026-12-23T08:00:00')
  ], '2026-12-24')
  assert.deepEqual(upcoming.map(([key]) => key), ['2026-12-24', '2026-12-25'])
  assert.deepEqual(earlier.map(([key]) => key), ['2026-12-23', '2026-12-01'])
  assert.deepEqual(undated.map(t => t.title), ['someday'])
})

test('one hour later can be the next day', () => {
  assert.equal(plusHour('2026-12-31T23:30'), '2027-01-01T00:30')
})
