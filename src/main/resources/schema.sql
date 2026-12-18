CREATE TABLE IF NOT EXISTS users (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 80),
  email TEXT NOT NULL COLLATE NOCASE UNIQUE,
  password_hash TEXT NOT NULL,
  created_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS tasks (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  title TEXT NOT NULL CHECK(length(trim(title)) BETWEEN 1 AND 120),
  subject TEXT NOT NULL CHECK(length(trim(subject)) BETWEEN 1 AND 60),
  due_date TEXT NOT NULL,
  estimated_minutes INTEGER NOT NULL CHECK(estimated_minutes BETWEEN 1 AND 600),
  priority TEXT NOT NULL CHECK(priority IN ('LOW','MEDIUM','HIGH')),
  status TEXT NOT NULL CHECK(status IN ('TODO','IN_PROGRESS','DONE')),
  notes TEXT NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS study_sessions (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  task_id INTEGER REFERENCES tasks(id) ON DELETE SET NULL,
  title TEXT NOT NULL,
  minutes INTEGER NOT NULL CHECK(minutes BETWEEN 1 AND 120),
  ended_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS weekly_goals (
  user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  week_start TEXT NOT NULL,
  target_minutes INTEGER NOT NULL CHECK(target_minutes BETWEEN 1 AND 10080),
  PRIMARY KEY(user_id, week_start)
);
CREATE INDEX IF NOT EXISTS idx_tasks_due ON tasks(due_date, status);
CREATE INDEX IF NOT EXISTS idx_sessions_ended ON study_sessions(ended_at);
