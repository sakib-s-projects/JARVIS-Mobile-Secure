package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Private, on-device store for the user's to-do tasks. */
public final class TodoStore {
    private static final String PREFS = "orbit_todo_v1";
    private static final String KEY_ITEMS = "items";
    public static final int MAX_TASKS = 500;
    public static final int MAX_TITLE_CHARS = 500;

    public static final class Task {
        public final String id;
        public final String title;
        public final long dueAt;
        public final long createdAt;
        public final boolean completed;

        Task(String id, String title, long dueAt, long createdAt, boolean completed) {
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title.trim();
            this.dueAt = Math.max(0L, dueAt);
            this.createdAt = Math.max(0L, createdAt);
            this.completed = completed;
        }

        JSONObject toJson() throws Exception {
            return new JSONObject().put("id", id).put("title", title)
                    .put("dueAt", dueAt).put("createdAt", createdAt)
                    .put("completed", completed);
        }

        static Task fromJson(JSONObject value) {
            if (value == null) return null;
            String id = value.optString("id", "").trim();
            String title = value.optString("title", "").trim();
            long createdAt = value.optLong("createdAt", 0L);
            if (id.isEmpty() || title.isEmpty() || createdAt <= 0L) return null;
            return new Task(id, title, value.optLong("dueAt", 0L), createdAt,
                    value.optBoolean("completed", false));
        }
    }

    private TodoStore() {}

    public static synchronized Task add(Context context, String title, long dueAt) {
        if (context == null || title == null || title.trim().isEmpty()
                || title.trim().length() > MAX_TITLE_CHARS) return null;
        List<Task> tasks = list(context);
        if (tasks.size() >= MAX_TASKS) return null;
        Task task = new Task(UUID.randomUUID().toString(), title.trim(), dueAt,
                System.currentTimeMillis(), false);
        tasks.add(task);
        write(context, tasks);
        return task;
    }

    public static synchronized List<Task> list(Context context) {
        ArrayList<Task> tasks = new ArrayList<>();
        if (context == null) return tasks;
        try {
            JSONArray values = new JSONArray(prefs(context).getString(KEY_ITEMS, "[]"));
            for (int i = 0; i < values.length(); i++) {
                Task task = Task.fromJson(values.optJSONObject(i));
                if (task != null) tasks.add(task);
            }
        } catch (Exception ignored) {}
        Collections.sort(tasks, (a, b) -> {
            if (a.completed != b.completed) return a.completed ? 1 : -1;
            if (a.dueAt == 0L && b.dueAt != 0L) return 1;
            if (b.dueAt == 0L && a.dueAt != 0L) return -1;
            if (a.dueAt != b.dueAt) return Long.compare(a.dueAt, b.dueAt);
            return Long.compare(a.createdAt, b.createdAt);
        });
        return tasks;
    }

    public static synchronized boolean setCompleted(Context context, String id, boolean completed) {
        if (context == null || id == null || id.trim().isEmpty()) return false;
        List<Task> tasks = list(context);
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            if (id.equals(task.id)) {
                tasks.set(i, new Task(task.id, task.title, task.dueAt,
                        task.createdAt, completed));
                write(context, tasks);
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean rename(Context context, String id, String newTitle) {
        if (context == null || id == null || id.trim().isEmpty()
                || newTitle == null || newTitle.trim().isEmpty()
                || newTitle.trim().length() > MAX_TITLE_CHARS) return false;
        List<Task> tasks = list(context);
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            if (id.equals(task.id)) {
                tasks.set(i, new Task(task.id, newTitle.trim(), task.dueAt,
                        task.createdAt, task.completed));
                write(context, tasks);
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean delete(Context context, String id) {
        if (context == null || id == null || id.trim().isEmpty()) return false;
        List<Task> tasks = list(context);
        boolean changed = tasks.removeIf(task -> id.equals(task.id));
        if (changed) write(context, tasks);
        return changed;
    }

    static synchronized String backupJson(Context context) {
        return context == null ? "[]" : prefs(context).getString(KEY_ITEMS, "[]");
    }

    static synchronized boolean restoreBackupJson(Context context, String raw) {
        if (context == null || raw == null) return false;
        try {
            JSONArray values = new JSONArray(raw);
            if (values.length() > MAX_TASKS) return false;
            JSONArray canonical = new JSONArray();
            java.util.HashSet<String> ids = new java.util.HashSet<>();
            for (int i = 0; i < values.length(); i++) {
                JSONObject source = values.optJSONObject(i);
                Task task = Task.fromJson(source);
                if (source == null || task == null || task.title.length() > MAX_TITLE_CHARS
                        || task.id.length() > 80 || source.optLong("dueAt", 0L) < 0L
                        || (source.has("completed") && !(source.opt("completed") instanceof Boolean))
                        || !ids.add(task.id)) return false;
                canonical.put(task.toJson());
            }
            return prefs(context).edit().putString(KEY_ITEMS, canonical.toString()).commit();
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void write(Context context, List<Task> tasks) {
        JSONArray values = new JSONArray();
        for (Task task : tasks) {
            try { values.put(task.toJson()); } catch (Exception ignored) {}
        }
        prefs(context).edit().putString(KEY_ITEMS, values.toString()).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
