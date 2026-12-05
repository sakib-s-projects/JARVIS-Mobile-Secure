package com.orbit.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/** Local to-do manager. Tasks stay on this device unless the user exports a backup. */
public final class TodoActivity extends Activity {
    private LinearLayout taskList;
    private OrbitPredictiveBack navigation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        UiKit.syncTheme(this);
        Window window = getWindow();
        window.setStatusBarColor(UiKit.BG);
        window.setNavigationBarColor(UiKit.BG);
        View content = buildContent();
        setContentView(content);
        UiKit.applyActivityInsets(this, content, true);
        navigation = OrbitPredictiveBack.install(this);
    }

    @Override protected void onResume() {
        super.onResume();
        UiPresence.enter(this);
        refresh();
    }

    @Override protected void onPause() {
        UiPresence.leave(this);
        super.onPause();
    }

    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        OrbitBackground.applyPage(scroll);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int padding = UiKit.dp(this, 20);
        page.setPadding(padding, UiKit.dp(this, 24), padding, UiKit.dp(this, 48));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setImageTintList(ColorStateList.valueOf(UiKit.accent(this)));
        back.setBackground(UiKit.ripple(UiKit.SURFACE, UiKit.accent(this), 18, this));
        back.setContentDescription("Back");
        back.setPadding(UiKit.dp(this, 11), UiKit.dp(this, 11), UiKit.dp(this, 11), UiKit.dp(this, 11));
        back.setOnClickListener(v -> navigation.performBack());
        header.addView(back, new LinearLayout.LayoutParams(UiKit.dp(this, 48), UiKit.dp(this, 48)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(UiKit.dp(this, 12), 0, 0, 0);
        titles.addView(UiKit.text(this, "To-do Manager", 25, UiKit.TEXT, true));
        titles.addView(UiKit.text(this, "Your tasks, kept locally on this phone", 12, UiKit.MUTED, false));
        header.addView(titles, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(header);

        TextView intro = UiKit.text(this,
                "Add a task, optionally set a due time, and tick it off when it is complete.",
                14, UiKit.MUTED, false);
        intro.setPadding(UiKit.dp(this, 2), UiKit.dp(this, 14), UiKit.dp(this, 2), UiKit.dp(this, 16));
        page.addView(intro);

        Button add = new Button(this);
        add.setText("+  Add task");
        add.setAllCaps(false);
        add.setTextColor(UiKit.TEXT);
        add.setBackground(UiKit.ripple(UiKit.accent(this), UiKit.TEXT, 16, this));
        add.setOnClickListener(v -> showAddTask());
        page.addView(add, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 50)));

        taskList = new LinearLayout(this);
        taskList.setOrientation(LinearLayout.VERTICAL);
        page.addView(taskList);
        return scroll;
    }

    private void showAddTask() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 8),
                UiKit.dp(this, 20), UiKit.dp(this, 4));

        EditText title = new EditText(this);
        title.setSingleLine(true);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(TodoStore.MAX_TITLE_CHARS)});
        title.setHint("What do you need to do?");
        form.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 54)));

        Calendar due = Calendar.getInstance();
        due.add(Calendar.HOUR_OF_DAY, 1);
        due.set(Calendar.MINUTE, 0);
        due.set(Calendar.SECOND, 0);
        due.set(Calendar.MILLISECOND, 0);
        boolean[] hasDue = {false};
        Button dueButton = new Button(this);
        dueButton.setAllCaps(false);
        dueButton.setText("Set due date & time (optional)");
        dueButton.setOnClickListener(v -> {
            Calendar initial = (Calendar) due.clone();
            DatePickerDialog datePicker = new DatePickerDialog(this, (picker, year, month, day) -> {
                due.set(Calendar.YEAR, year);
                due.set(Calendar.MONTH, month);
                due.set(Calendar.DAY_OF_MONTH, day);
                new TimePickerDialog(this, (timePicker, hour, minute) -> {
                    due.set(Calendar.HOUR_OF_DAY, hour);
                    due.set(Calendar.MINUTE, minute);
                    due.set(Calendar.SECOND, 0);
                    due.set(Calendar.MILLISECOND, 0);
                    hasDue[0] = true;
                    dueButton.setText("Due: " + DateFormat.getDateTimeInstance(
                            DateFormat.MEDIUM, DateFormat.SHORT).format(due.getTime()));
                }, initial.get(Calendar.HOUR_OF_DAY), initial.get(Calendar.MINUTE), false).show();
            }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                    initial.get(Calendar.DAY_OF_MONTH));
            datePicker.getDatePicker().setMinDate(System.currentTimeMillis());
            datePicker.show();
        });
        form.addView(dueButton);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("New task")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save task", null)
                .create();
        UiKit.styleOrbitDialog(dialog, this, false, () -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String value = title.getText().toString().trim();
                if (value.isEmpty()) {
                    title.setError("Enter a task");
                    return;
                }
                long dueAt = hasDue[0] ? due.getTimeInMillis() : 0L;
                if (hasDue[0] && dueAt <= System.currentTimeMillis()) {
                    Toast.makeText(this, "Choose a future due time", Toast.LENGTH_SHORT).show();
                    return;
                }
                TodoStore.Task task = TodoStore.add(this, value, dueAt);
                if (task == null) {
                    Toast.makeText(this, "Task limit reached (500)", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean alarmOk = true;
                if (dueAt > 0L) {
                    alarmOk = scheduleTaskReminder(task);
                }
                dialog.dismiss();
                refresh();
                Toast.makeText(this, alarmOk ? "Task saved" :
                        "Task saved, but its reminder could not be scheduled",
                        Toast.LENGTH_LONG).show();
            });
        });
        dialog.show();
    }

    private boolean scheduleTaskReminder(TodoStore.Task task) {
        if (task == null) return false;
        if (ReminderStore.get(this, task.id) == null
                && ReminderStore.list(this).size() >= ReminderStore.MAX_ITEMS) return false;
        ReminderStore.Item reminder = new ReminderStore.Item(
                task.id, task.title, task.dueAt, task.createdAt);
        return ReminderScheduler.schedule(this, reminder).scheduled;
    }

    private void refresh() {
        if (taskList == null) return;
        taskList.removeAllViews();
        List<TodoStore.Task> tasks = TodoStore.list(this);
        if (tasks.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(UiKit.text(this, "No tasks yet", 16, UiKit.TEXT, true));
            TextView hint = UiKit.text(this,
                    "Tap “Add task” to save your first to-do.", 13, UiKit.MUTED, false);
            hint.setPadding(0, UiKit.dp(this, 6), 0, 0);
            empty.addView(hint);
            taskList.addView(empty, cardLp());
            return;
        }

        TextView summary = UiKit.text(this,
                tasks.size() + " task" + (tasks.size() == 1 ? "" : "s"), 12, UiKit.MUTED, true);
        summary.setPadding(UiKit.dp(this, 3), UiKit.dp(this, 18), 0, UiKit.dp(this, 8));
        taskList.addView(summary);

        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (TodoStore.Task task : tasks) {
            LinearLayout item = card();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);

            CheckBox done = new CheckBox(this);
            done.setButtonTintList(ColorStateList.valueOf(UiKit.accent(this)));
            done.setChecked(task.completed);
            done.setText(task.title);
            done.setTextColor(task.completed ? UiKit.MUTED : UiKit.TEXT);
            done.setTextSize(15);
            done.setMaxLines(4);
            row.addView(done, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            done.setOnCheckedChangeListener((button, checked) -> {
                if (TodoStore.setCompleted(this, task.id, checked)) {
                    if (checked) {
                        ReminderScheduler.cancel(this, task.id);
                    } else if (task.dueAt > System.currentTimeMillis()) {
                        if (!scheduleTaskReminder(task)) {
                            Toast.makeText(this, "Task reopened, but no reminder slot is available",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                    refresh();
                }
            });
            item.addView(row);

            if (task.dueAt > 0L) {
                TextView due = UiKit.text(this, "Due: " + format.format(new Date(task.dueAt)),
                        12, UiKit.MUTED, false);
                due.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 3), 0, 0);
                item.addView(due);
            }

            Button delete = new Button(this);
            delete.setText("Delete task");
            delete.setAllCaps(false);
            delete.setTextSize(12);
            delete.setTextColor(UiKit.accent(this));
            delete.setBackground(UiKit.rippleOutlined(UiKit.SURFACE_2,
                    UiKit.withAlpha(UiKit.accent(this), 72), UiKit.accent(this), 12, this));
            delete.setOnClickListener(v -> {
                AlertDialog.Builder builder = new AlertDialog.Builder(this)
                        .setTitle("Delete task?")
                        .setMessage("“" + task.title + "” will be removed from this device.")
                        .setNegativeButton("Keep", null)
                        .setPositiveButton("Delete", (d, which) -> {
                            ReminderScheduler.cancel(this, task.id);
                            TodoStore.delete(this, task.id);
                            refresh();
                        });
                AlertDialog confirmation = builder.create();
                UiKit.styleOrbitDialog(confirmation, this, true);
                confirmation.show();
            });
            LinearLayout.LayoutParams deleteLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 42));
            deleteLp.topMargin = UiKit.dp(this, 8);
            item.addView(delete, deleteLp);
            taskList.addView(item, cardLp());
        }
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 13),
                UiKit.dp(this, 16), UiKit.dp(this, 13));
        card.setBackground(UiKit.outlined(UiKit.SURFACE,
                UiKit.withAlpha(UiKit.accent(this), 38), 18, this));
        return card;
    }

    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 10), 0, 0);
        return lp;
    }
}
