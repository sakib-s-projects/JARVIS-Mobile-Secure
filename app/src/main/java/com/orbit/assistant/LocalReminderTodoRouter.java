package com.orbit.assistant;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, on-device Reminder and To-do routing.
 *
 * <p>This router is deliberately placed before provider routing. It never calls a model or
 * network service. Mutating operations are staged and require a separate, short confirmation
 * turn before local persistence or scheduling.
 */
public final class LocalReminderTodoRouter {
    private static final String PREFS = "jarvis_local_task_confirmation_v1";
    private static final String KEY_PENDING = "pending";
    private static final long PENDING_TTL_MS = 10L * 60L * 1000L;

    private LocalReminderTodoRouter() {}

    private static final class Pending {
        final String type;
        final String id;
        final String title;
        final long triggerAt;
        final long expiresAt;

        Pending(String type, String id, String title, long triggerAt, long expiresAt) {
            this.type = type;
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.triggerAt = triggerAt;
            this.expiresAt = expiresAt;
        }
    }

    /** Side-effect-free intent recognition; execution and confirmation remain in tryHandle. */
    public static boolean canHandle(Context context, String raw) {
        if (canHandle(raw)) return true;
        if (context == null || raw == null) return false;
        String text = raw.trim();
        if (!isConfirmation(text) && !isRejection(text) && !isGenericYes(text)) return false;
        String pending = prefs(context.getApplicationContext()).getString(KEY_PENDING, "");
        if (pending == null || pending.isEmpty()) return false;
        try {
            org.json.JSONObject value = new org.json.JSONObject(pending);
            return value.optLong("expiresAt") >= System.currentTimeMillis();
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean canHandle(String raw) {
        if (raw == null) return false;
        String text = raw.trim();
        if (text.isEmpty()) return false;
        if (isOpenTodoManager(text) || isReminderList(text) || isTodoList(text)
                || isReminderIntent(text) || isTodoIntent(text)) return true;
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.matches("^(?:mark|complete|finish)\\s+(?:the\\s+)?(?:task|to-?do)\\s+.+")
                || text.matches("^(.+?)\\s+(?:কাজ|টাস্ক)(?:টি|টা)?\\s+(?:সম্পন্ন|শেষ|complete).*")
                || lower.matches("^(?:delete|remove|cancel)\\s+(?:the\\s+)?(?:task|to-?do)\\s+.+")
                || text.matches("^(.+?)\\s+(?:কাজ|টাস্ক)(?:টি|টা)?\\s+(?:বাদ|মুছে|ডিলিট).*")
                || lower.matches("^(?:rename|update|edit)\\s+(?:the\\s+)?task\\s+.+\\s+to\\s+.+")
                || lower.matches("^(?:cancel|delete|remove)\\s+(?:the\\s+)?reminder\\s+.+")
                || text.matches("^(.+?)\\s+রিমাইন্ডার\\s+(?:বাতিল|মুছে|ডিলিট).*");
    }

    public static AssistantReply tryHandle(Context context, String raw) {
        if (context == null || raw == null) return null;
        Context app = context.getApplicationContext();
        String text = raw.trim();
        if (text.isEmpty()) return null;

        Pending pending = readPending(app);
        if (pending != null) {
            if (isConfirmation(text)) return commit(app, pending);
            if (isRejection(text)) {
                clearPending(app);
                return new AssistantReply("Okay. I did not change your reminders or tasks.");
            }
            if (isGenericYes(text)) {
                return new AssistantReply("To avoid an accidental change, reply exactly “Confirm” or “Cancel”.");
            }
            // A new explicit task command replaces an old unconfirmed preview. Ordinary chat
            // remains ordinary chat; the old preview expires after ten minutes.
            if (isReminderIntent(text) || isTodoIntent(text)) clearPending(app);
        }

        if (isOpenTodoManager(text)) {
            try {
                android.content.Intent intent = new android.content.Intent(app, TodoActivity.class)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                app.startActivity(intent);
                return new AssistantReply("Opening your on-device To-do Manager.");
            } catch (Exception e) {
                return new AssistantReply("I couldn't open the To-do Manager on this device.");
            }
        }
        if (isReminderList(text)) return listReminders(app);
        if (isTodoList(text)) return listTodos(app);

        AssistantReply completion = handleTodoCompletion(app, text);
        if (completion != null) return completion;

        AssistantReply taskDelete = stageTodoDelete(app, text);
        if (taskDelete != null) return taskDelete;

        AssistantReply taskRename = stageTodoRename(app, text);
        if (taskRename != null) return taskRename;

        AssistantReply reminderDelete = stageReminderDelete(app, text);
        if (reminderDelete != null) return reminderDelete;

        if (isReminderIntent(text)) {
            ReminderCommandParser.Parsed parsed =
                    ReminderCommandParser.parse(text, System.currentTimeMillis());
            if (parsed == null) {
                return new AssistantReply("I can set this reminder locally. Please include what I should remind you about, the date (today or tomorrow), and the time.");
            }
            Pending draft = new Pending("reminder_add", "", parsed.message,
                    parsed.triggerAt, System.currentTimeMillis() + PENDING_TTL_MS);
            writePending(app, draft);
            return new AssistantReply("Please confirm this local reminder:\n• "
                    + parsed.message + "\n• "
                    + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                    Locale.getDefault()).format(new Date(parsed.triggerAt))
                    + "\nReply “Confirm” / “হ্যাঁ, সেট করো” to save it, or “Cancel” to discard.");
        }

        if (isTodoIntent(text)) {
            String title = extractTodoTitle(text);
            if (title == null || title.trim().isEmpty()) {
                return new AssistantReply("What task should I add to your To-do list?");
            }
            if (title.length() > TodoStore.MAX_TITLE_CHARS) {
                return new AssistantReply("That task title is too long. Please keep it under "
                        + TodoStore.MAX_TITLE_CHARS + " characters.");
            }
            Pending draft = new Pending("todo_add", "", title,
                    0L, System.currentTimeMillis() + PENDING_TTL_MS);
            writePending(app, draft);
            return new AssistantReply("Please confirm adding this task to your on-device To-do list:\n• "
                    + title + "\nReply “Confirm” / “হ্যাঁ, যোগ করো” to save it, or “Cancel” to discard.");
        }
        return null;
    }

    private static AssistantReply commit(Context context, Pending pending) {
        clearPending(context);
        if (pending.expiresAt < System.currentTimeMillis()) {
            return new AssistantReply("That confirmation expired. Please give the command again.");
        }
        if ("reminder_add".equals(pending.type)) {
            ReminderStore.Item item = ReminderStore.create(pending.title, pending.triggerAt);
            ReminderScheduler.ScheduleResult result = ReminderScheduler.schedule(context, item);
            if (!result.scheduled) return new AssistantReply("I couldn't save or schedule that reminder: " + result.message + ".");
            return new AssistantReply("Reminder saved on this phone. " + pending.title + " — "
                    + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                    Locale.getDefault()).format(new Date(pending.triggerAt)) + ".");
        }
        if ("todo_add".equals(pending.type)) {
            TodoStore.Task task = TodoStore.add(context, pending.title, 0L);
            return task == null
                    ? new AssistantReply("I couldn't save the task. The To-do list may have reached its limit.")
                    : new AssistantReply("Task saved locally: " + task.title + ".");
        }
        if ("todo_complete".equals(pending.type)) {
            TodoStore.Task task = findTodoById(context, pending.id);
            if (task == null || !TodoStore.setCompleted(context, pending.id, true)) {
                return new AssistantReply("That task is no longer available. Nothing was changed.");
            }
            ReminderScheduler.cancel(context, task.id);
            return new AssistantReply("Marked task complete: " + task.title + ".");
        }
        if ("todo_delete".equals(pending.type)) {
            TodoStore.Task task = findTodoById(context, pending.id);
            if (task == null || !TodoStore.delete(context, pending.id)) {
                return new AssistantReply("That task is no longer available. Nothing was deleted.");
            }
            ReminderScheduler.cancel(context, task.id);
            return new AssistantReply("Deleted task: " + task.title + ".");
        }
        if ("todo_rename".equals(pending.type)) {
            if (!TodoStore.rename(context, pending.id, pending.title)) {
                return new AssistantReply("I couldn't update that task. Nothing was changed.");
            }
            return new AssistantReply("Task updated to: " + pending.title + ".");
        }
        if ("reminder_delete".equals(pending.type)) {
            ReminderStore.Item item = ReminderStore.get(context, pending.id);
            if (item == null) return new AssistantReply("That reminder is no longer available.");
            ReminderScheduler.cancel(context, item.id);
            return new AssistantReply("Cancelled reminder: " + item.message + ".");
        }
        return new AssistantReply("I couldn't complete that local task action.");
    }

    private static AssistantReply handleTodoCompletion(Context c, String raw) {
        String lower = raw.toLowerCase(Locale.ROOT).trim();
        String target = null;
        Matcher en = Pattern.compile("^(?:mark|complete|finish)\\s+(?:the\\s+)?(?:task|to-?do)\\s+(.+?)(?:\\s+as\\s+(?:done|complete))?[.!?]?$",
                Pattern.CASE_INSENSITIVE).matcher(lower);
        if (en.matches()) target = en.group(1).trim();
        Matcher bn = Pattern.compile("^(.+?)\\s+(?:কাজ|টাস্ক)(?:টি|টা)?\\s+(?:সম্পন্ন|শেষ|complete)\\s*(?:করো|করুন)?[।.!?]?$").matcher(raw.trim());
        if (target == null && bn.matches()) target = bn.group(1).trim();
        if (target == null || target.isEmpty()) return null;
        Match<TodoStore.Task> match = matchTodo(c, target);
        if (match.item == null) return new AssistantReply(match.ambiguous
                ? "I found more than one matching task. Please use its full title."
                : "I couldn't find a matching task in your To-do list.");
        Pending draft = new Pending("todo_complete", match.item.id, match.item.title,
                0L, System.currentTimeMillis() + PENDING_TTL_MS);
        writePending(c, draft);
        return new AssistantReply("Please confirm marking this task complete:\n• "
                + match.item.title + "\nReply “Confirm” to complete it, or “Cancel” to leave it unchanged.");
    }

    private static AssistantReply stageTodoDelete(Context c, String raw) {
        Matcher en = Pattern.compile("^(?:delete|remove|cancel)\\s+(?:the\\s+)?(?:task|to-?do)\\s+(.+?)[.!?]?$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        Matcher bn = Pattern.compile("^(.+?)\\s+(?:কাজ|টাস্ক)(?:টি|টা)?\\s+(?:বাদ|মুছে|ডিলিট)\\s*(?:দাও|করো|করুন)?[।.!?]?$").matcher(raw.trim());
        String target = en.matches() ? en.group(1).trim() : bn.matches() ? bn.group(1).trim() : null;
        if (target == null || target.isEmpty()) return null;
        Match<TodoStore.Task> match = matchTodo(c, target);
        if (match.item == null) return new AssistantReply(match.ambiguous
                ? "I found more than one matching task. Please use its full title."
                : "I couldn't find a matching task.");
        Pending draft = new Pending("todo_delete", match.item.id, match.item.title,
                0L, System.currentTimeMillis() + PENDING_TTL_MS);
        writePending(c, draft);
        return new AssistantReply("This will permanently delete the task:\n• " + match.item.title
                + "\nReply “Confirm” to delete it, or “Cancel” to keep it.");
    }

    private static AssistantReply stageTodoRename(Context c, String raw) {
        Matcher en = Pattern.compile("^(?:rename|update|edit)\\s+(?:the\\s+)?task\\s+(.+?)\\s+to\\s+(.+?)[.!?]?$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        if (!en.matches()) return null;
        String oldTitle = en.group(1).trim();
        String newTitle = en.group(2).trim();
        if (newTitle.isEmpty() || newTitle.length() > TodoStore.MAX_TITLE_CHARS) {
            return new AssistantReply("Please provide a new task title under "
                    + TodoStore.MAX_TITLE_CHARS + " characters.");
        }
        Match<TodoStore.Task> match = matchTodo(c, oldTitle);
        if (match.item == null) return new AssistantReply(match.ambiguous
                ? "I found more than one matching task. Please use its full title."
                : "I couldn't find the task you want to rename.");
        writePending(c, new Pending("todo_rename", match.item.id, newTitle,
                0L, System.currentTimeMillis() + PENDING_TTL_MS));
        return new AssistantReply("Please confirm this task update:\\n• "
                + match.item.title + " → " + newTitle
                + "\\nReply “Confirm” to update it, or “Cancel” to leave it unchanged.");
    }

    private static AssistantReply stageReminderDelete(Context c, String raw) {
        Matcher en = Pattern.compile("^(?:cancel|delete|remove)\\s+(?:the\\s+)?reminder\\s+(.+?)[.!?]?$",
                Pattern.CASE_INSENSITIVE).matcher(raw.trim());
        Matcher bn = Pattern.compile("^(.+?)\\s+রিমাইন্ডার\\s+(?:বাতিল|মুছে|ডিলিট)\\s*(?:করো|করুন)?[।.!?]?$").matcher(raw.trim());
        String target = en.matches() ? en.group(1).trim() : bn.matches() ? bn.group(1).trim() : null;
        if (target == null || target.isEmpty()) return null;
        Match<ReminderStore.Item> match = matchReminder(c, target);
        if (match.item == null) return new AssistantReply(match.ambiguous
                ? "I found more than one matching reminder. Please use its full title."
                : "I couldn't find a matching reminder.");
        writePending(c, new Pending("reminder_delete", match.item.id, match.item.message,
                0L, System.currentTimeMillis() + PENDING_TTL_MS));
        return new AssistantReply("Please confirm cancelling this reminder:\n• " + match.item.message
                + "\nReply “Confirm” to cancel it, or “Cancel” to keep it.");
    }

    private static AssistantReply listTodos(Context c) {
        List<TodoStore.Task> tasks = TodoStore.list(c);
        if (tasks.isEmpty()) return new AssistantReply("Your local To-do list is empty.");
        StringBuilder out = new StringBuilder("Your on-device To-do list:\n");
        int shown = 0;
        for (TodoStore.Task task : tasks) {
            if (shown++ >= 12) break;
            out.append(task.completed ? "✓ " : "○ ").append(task.title).append('\n');
        }
        if (tasks.size() > 12) out.append("…and ").append(tasks.size() - 12).append(" more.");
        return new AssistantReply(out.toString().trim());
    }

    private static AssistantReply listReminders(Context c) {
        List<ReminderStore.Item> items = ReminderStore.list(c);
        if (items.isEmpty()) return new AssistantReply("You have no active local reminders.");
        StringBuilder out = new StringBuilder("Your local reminders:\n");
        int shown = 0;
        for (ReminderStore.Item item : items) {
            if (shown++ >= 12) break;
            out.append("• ").append(item.message).append(" — ")
                    .append(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                            Locale.getDefault()).format(new Date(item.triggerAt))).append('\n');
        }
        if (items.size() > 12) out.append("…and ").append(items.size() - 12).append(" more.");
        return new AssistantReply(out.toString().trim());
    }

    private static String extractTodoTitle(String raw) {
        String text = raw.trim();
        Matcher[] patterns = new Matcher[]{
                Pattern.compile("^(?:please\\s+)?(?:add|create|make)\\s+(?:a\\s+)?(?:to-?do|task)(?:\\s*(?:called|named|:|-)\\s*|\\s+)(.+)$", Pattern.CASE_INSENSITIVE).matcher(text),
                Pattern.compile("^(?:please\\s+)?(?:add|create)\\s+(?:this\\s+)?to my to-?do list\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE).matcher(text),
                Pattern.compile("^(.+?)\\s+(?:আমার\\s+)?(?:টুডু|টু-ডু|কাজের তালিকা)(?:তে|তে)\\s+(?:যোগ|রাখ)\\s*(?:করো|করুন|দাও)?[।.!?]?$").matcher(text),
                Pattern.compile("^(?:একটি|একটা)?\\s*(?:টুডু|টু-ডু|কাজের তালিকায়|কাজের তালিকায়)\\s+(.+?)\\s+(?:যোগ করো|যোগ করুন|রাখো|রাখুন)[।.!?]?$").matcher(text),
                Pattern.compile("^(?:নতুন\\s+)?to-?do\\s+যোগ\\s+করো\\s*[:：-]\\s*(.+)$", Pattern.CASE_INSENSITIVE).matcher(text),
                Pattern.compile("^(?:আমার\\s+)?to-?do\\s+তালিকায়\\s+যোগ\\s+করো\\s*[:：-]?\\s*(.+)$", Pattern.CASE_INSENSITIVE).matcher(text),
                Pattern.compile("^(.+?)\\s+to-?do\\s+তালিকায়\\s+যোগ\\s+করো$", Pattern.CASE_INSENSITIVE).matcher(text)
        };
        for (Matcher m : patterns) if (m.matches()) {
            String title = m.group(1).trim().replaceAll("[.!?।]+$", "").trim();
            if (title.length() >= 2) return title;
        }
        return null;
    }

    private static boolean isReminderIntent(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim();
        if (isConceptualQuestion(x)) return false;
        return x.contains("remind me") || x.contains("set a reminder")
                || x.contains("reminder") || x.contains("রিমাইন্ডার")
                || x.contains("মনে করিয়ে দাও") || x.contains("মনে করিয়ে দাও");
    }

    private static boolean isTodoIntent(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim();
        if (isConceptualQuestion(x)) return false;
        return x.contains("to-do") || x.contains("todo") || x.contains("to do")
                || x.contains("task") || x.contains("টুডু") || x.contains("টু-ডু")
                || x.contains("কাজের তালিকা") || x.contains("টাস্ক");
    }

    private static boolean isConceptualQuestion(String x) {
        return x.matches("^(?:what|why|how|explain|define|কী|কি|কেন|কিভাবে|কাকে বলে)\\b.*");
    }

    private static boolean isReminderList(String s) {
        String x = s.toLowerCase(Locale.ROOT);
        return x.matches(".*(?:show|list|view)\\s+(?:my\\s+)?reminders?.*")
                || x.matches("what reminders do i have")
                || x.contains("রিমাইন্ডার দেখাও") || x.contains("রিমাইন্ডারগুলো দেখাও")
                || x.contains("আমার রিমাইন্ডার");
    }

    private static boolean isOpenTodoManager(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim();
        return x.matches("(?:open|launch|show) (?:my )?(?:to-?do|task) manager")
                || x.equals("open my tasks")
                || x.contains("টুডু ম্যানেজার খোলো")
                || x.contains("কাজের তালিকা খুলে দাও");
    }

    private static boolean isTodoList(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim();
        return x.matches(".*(?:show|list|view)\\s+(?:my\\s+)?(?:to-?dos?|tasks).*")
                || x.matches("what (?:tasks|to-dos) do i have")
                || x.matches(".*(?:আমার\\s+)?to-?do\\s+(?:তালিকা|লিস্ট)\\s+(?:দেখাও|দেখতে\\s+চাই).*")
                || x.matches(".*(?:আমার\\s+)?(?:টুডু|টু-ডু)\\s+(?:তালিকা|লিস্ট)\\s+(?:দেখাও|দেখতে\\s+চাই).*")
                || x.contains("কাজের তালিকা দেখাও") || x.contains("আমার টুডু")
                || x.contains("টাস্কগুলো দেখাও") || x.contains("টু-ডু দেখাও");
    }

    private static boolean isConfirmation(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim().replaceAll("[,،.!?।]+", " ").replaceAll("\\s+", " ").trim();
        return x.matches("(?:confirm|confirm it|save it|do it|হ্যাঁ সেট করো|হ্যাঁ যোগ করো|নিশ্চিত করো|সেট করো|যোগ করো)");
    }

    private static boolean isGenericYes(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim().replaceAll("[,،.!?।]+", " ")
                .replaceAll("\\s+", " ").trim();
        return x.matches("(?:yes|yes please|okay|ok|জি|হ্যাঁ|ঠিক আছে)");
    }

    private static boolean isRejection(String s) {
        String x = s.toLowerCase(Locale.ROOT).trim().replaceAll("[,،.!?।]+", " ").replaceAll("\\s+", " ").trim();
        return x.matches("(?:no|no thanks|cancel|never mind|nevermind|না|বাতিল|থাক|করো না|বাদ দাও)");
    }

    private static final class Match<T> {
        final T item;
        final boolean ambiguous;
        Match(T item, boolean ambiguous) { this.item = item; this.ambiguous = ambiguous; }
    }

    private static Match<TodoStore.Task> matchTodo(Context c, String target) {
        String needle = normalize(target);
        TodoStore.Task found = null;
        for (TodoStore.Task item : TodoStore.list(c)) {
            if (!normalize(item.title).contains(needle) && !needle.contains(normalize(item.title))) continue;
            if (found != null) return new Match<>(null, true);
            found = item;
        }
        return new Match<>(found, false);
    }

    private static Match<ReminderStore.Item> matchReminder(Context c, String target) {
        String needle = normalize(target);
        ReminderStore.Item found = null;
        for (ReminderStore.Item item : ReminderStore.list(c)) {
            if (!normalize(item.message).contains(needle) && !needle.contains(normalize(item.message))) continue;
            if (found != null) return new Match<>(null, true);
            found = item;
        }
        return new Match<>(found, false);
    }

    private static TodoStore.Task findTodoById(Context c, String id) {
        for (TodoStore.Task task : TodoStore.list(c)) if (id.equals(task.id)) return task;
        return null;
    }

    private static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    private static Pending readPending(Context c) {
        String raw = prefs(c).getString(KEY_PENDING, "");
        if (raw == null || raw.isEmpty()) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(raw);
            Pending p = new Pending(o.optString("type"), o.optString("id"),
                    o.optString("title"), o.optLong("triggerAt"),
                    o.optLong("expiresAt"));
            if (p.expiresAt < System.currentTimeMillis()) { clearPending(c); return null; }
            return p;
        } catch (Exception ignored) { clearPending(c); return null; }
    }

    private static void writePending(Context c, Pending p) {
        try {
            String raw = new org.json.JSONObject().put("type", p.type).put("id", p.id)
                    .put("title", p.title).put("triggerAt", p.triggerAt)
                    .put("expiresAt", p.expiresAt).toString();
            prefs(c).edit().putString(KEY_PENDING, raw).commit();
        } catch (Exception ignored) { clearPending(c); }
    }

    private static void clearPending(Context c) {
        prefs(c).edit().remove(KEY_PENDING).commit();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
