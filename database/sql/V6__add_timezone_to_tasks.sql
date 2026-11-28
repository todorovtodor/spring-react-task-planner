-- Add timeZone column to tasks table
ALTER TABLE tasks ADD COLUMN time_zone VARCHAR(50) DEFAULT 'UTC';
