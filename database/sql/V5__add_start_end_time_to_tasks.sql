-- Add start_time and end_time columns to tasks table
ALTER TABLE task
ADD COLUMN IF NOT EXISTS start_time TIMESTAMP,
ADD COLUMN IF NOT EXISTS end_time TIMESTAMP;

-- For existing tasks, set start_time to due_date at midnight (if due_date exists)
UPDATE task
SET start_time = CAST(due_date AS TIMESTAMP)
WHERE due_date IS NOT NULL AND start_time IS NULL;

-- For existing tasks, set end_time to due_date at 1:00 AM (1 hour duration)
UPDATE task
SET end_time = CAST(due_date AS TIMESTAMP) + INTERVAL '1 hour'
WHERE due_date IS NOT NULL AND end_time IS NULL;

-- Drop the old due_date column
ALTER TABLE task
DROP COLUMN IF EXISTS due_date;
