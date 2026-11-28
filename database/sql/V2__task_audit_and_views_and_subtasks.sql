CREATE TABLE IF NOT EXISTS task_audit (
                                          audit_id   SERIAL PRIMARY KEY,
                                          task_id    BIGINT    NOT NULL,
                                          operation  VARCHAR(10) NOT NULL,           -- INSERT, UPDATE, DELETE
    changed_by BIGINT,                          -- може да се попълва от приложение
    old_title  TEXT,
    new_title  TEXT,
    old_due_date DATE,
    new_due_date DATE,
    changed_at TIMESTAMP WITHOUT TIME ZONE DEFAULT now()
    );

-- 2. Функция за тригера, която добавя записи в task_audit
CREATE OR REPLACE FUNCTION log_task_changes() RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'INSERT' THEN
    INSERT INTO task_audit(task_id, operation, changed_by, new_title, new_due_date)
    VALUES (NEW.id, TG_OP, NULL, NEW.title, NEW.due_date);
RETURN NEW;
ELSIF TG_OP = 'UPDATE' THEN
    INSERT INTO task_audit(task_id, operation, changed_by, old_title, new_title, old_due_date, new_due_date)
    VALUES (OLD.id, TG_OP, NULL, OLD.title, NEW.title, OLD.due_date, NEW.due_date);
RETURN NEW;
ELSIF TG_OP = 'DELETE' THEN
    INSERT INTO task_audit(task_id, operation, changed_by, old_title, old_due_date)
    VALUES (OLD.id, TG_OP, NULL, OLD.title, OLD.due_date);
RETURN OLD;
END IF;
END;
$$ LANGUAGE plpgsql;

-- 3. Тригер, който вика log_task_changes() при INSERT/UPDATE/DELETE на task
CREATE TRIGGER trg_task_audit
    AFTER INSERT OR UPDATE OR DELETE ON task
    FOR EACH ROW EXECUTE FUNCTION log_task_changes();

-- 4. View: Предстоящи задачи в рамките на следващите 7 дни
CREATE OR REPLACE VIEW upcoming_tasks AS
SELECT id, title, due_date, priority, user_id
FROM task
WHERE due_date BETWEEN CURRENT_DATE AND CURRENT_DATE + INTERVAL '7 days';

-- 5. Функция за обобщение по месец (completed vs pending)
CREATE OR REPLACE FUNCTION tasks_summary(month_start DATE)
RETURNS TABLE(status TEXT, count INTEGER) AS $$
BEGIN
RETURN QUERY
SELECT CASE WHEN completed THEN 'completed' ELSE 'pending' END,
       COUNT(*)
FROM task
WHERE date_trunc('month', due_date) = date_trunc('month', month_start)
GROUP BY completed;
END;
$$ LANGUAGE plpgsql;

-- 6. Materialized view: Резюме за предишния месец
CREATE MATERIALIZED VIEW IF NOT EXISTS monthly_tasks_summary AS
SELECT *
FROM tasks_summary(date_trunc('month', CURRENT_DATE) - INTERVAL '1 month');

-- 7. Subtasks: 1:N отношение на задачи към подзадачи
CREATE TABLE IF NOT EXISTS subtask (
                                       id         SERIAL PRIMARY KEY,
                                       task_id    BIGINT NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    title      TEXT NOT NULL,
    completed  BOOLEAN NOT NULL DEFAULT false
    );

-- 8. View: Задачи с брой подзадачи и завършени подзадачи
CREATE OR REPLACE VIEW task_subtask_counts AS
SELECT t.id AS task_id,
       COUNT(s.id)                                        AS total_subtasks,
       SUM(CASE WHEN s.completed THEN 1 ELSE 0 END)       AS completed_subtasks
FROM task t
         LEFT JOIN subtask s ON s.task_id = t.id
GROUP BY t.id;
