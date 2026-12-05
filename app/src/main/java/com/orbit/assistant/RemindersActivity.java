package com.orbit.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;
import java.util.Calendar;
import java.util.UUID;
import java.util.List;

/** Simple manager for pending one-time reminders created through Orbit. */
public final class RemindersActivity extends Activity {
    private LinearLayout reminderList;

    /** Interactive Back for this page. Its classification lives in OrbitNavigation. */
    private OrbitPredictiveBack navigation;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.syncTheme(this);
        Window w = getWindow();
        w.setStatusBarColor(UiKit.BG);
        w.setNavigationBarColor(UiKit.BG);
        View content = buildContent();
        setContentView(content);
        UiKit.applyActivityInsets(this, content, true);
        navigation = OrbitPredictiveBack.install(this);
    }

    @Override protected void onResume() {
        super.onResume();
        UiPresence.enter(this);
        ReminderScheduler.rescheduleAll(this);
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
        int p = UiKit.dp(this, 20);
        page.setPadding(p, UiKit.dp(this, 26), p, UiKit.dp(this, 48));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = iconButton(R.drawable.ic_back, "Back");
        back.setOnClickListener(v -> navigation.performBack());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(UiKit.dp(this, 48), UiKit.dp(this, 48));
        backLp.rightMargin = UiKit.dp(this, 12);
        header.addView(back, backLp);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(UiKit.text(this, "Reminders", 26, UiKit.TEXT, true));
        titles.addView(UiKit.text(this, "Scheduled tasks", 12, UiKit.MUTED, false));
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button create = secondaryButton("New reminder");
        create.setOnClickListener(v -> showReminderEditor(null));
        header.addView(create, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(this, 44)));
        page.addView(header);

        TextView intro = UiKit.text(this,
                "Reminders you create through Orbit live here until they fire or you cancel them.",
                14, UiKit.MUTED, false);
        intro.setLineSpacing(0, 1.13f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.setMargins(UiKit.dp(this, 2), UiKit.dp(this, 16), UiKit.dp(this, 2), UiKit.dp(this, 14));
        page.addView(intro, introLp);

        TextView timing = UiKit.text(this,
                RoutineTriggerScheduler.canScheduleExact(this)
                        ? "Precise timing is available."
                        : "Approximate timing is active. Enable Alarms & reminders for minute-level delivery.",
                12, UiKit.MUTED, false);
        LinearLayout timingCard = card();
        timingCard.addView(timing);
        page.addView(timingCard, cardLp());

        TextView section = UiKit.text(this, "PENDING REMINDERS", 11, UiKit.MUTED, true);
        section.setLetterSpacing(0.13f);
        section.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 20), 0, UiKit.dp(this, 8));
        page.addView(section);

        reminderList = new LinearLayout(this);
        reminderList.setOrientation(LinearLayout.VERTICAL);
        page.addView(reminderList);
        return scroll;
    }

    private void refresh() {
        if (reminderList == null) return;
        reminderList.removeAllViews();
        List<ReminderStore.Item> items = ReminderStore.list(this);
        if (items.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(UiKit.text(this, "No pending reminders", 16, UiKit.TEXT, true));
            TextView note = UiKit.text(this,
                    "Ask Orbit something like “Remind me to wash clothes tomorrow at 10 AM.”",
                    13, UiKit.MUTED, false);
            note.setPadding(0, UiKit.dp(this, 6), 0, 0);
            empty.addView(note);
            reminderList.addView(empty, cardLp());
            return;
        }

        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (ReminderStore.Item item : items) {
            LinearLayout card = card();
            TextView message = UiKit.text(this, item.message, 16, UiKit.TEXT, true);
            card.addView(message);
            String repeats = item.repeat.isEmpty() ? "" : " · Repeats " + item.repeat;
            TextView when = UiKit.text(this, format.format(new Date(item.triggerAt)) + repeats,
                    12, UiKit.MUTED, false);
            when.setPadding(0, UiKit.dp(this, 5), 0, 0);
            card.addView(when);
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 44));
            actionsLp.setMargins(0, UiKit.dp(this, 12), 0, 0);
            Button edit = secondaryButton("Edit");
            Button cancel = secondaryButton("Cancel reminder");
            LinearLayout.LayoutParams actionButtonLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            actionButtonLp.rightMargin = UiKit.dp(this, 8);
            actions.addView(edit, actionButtonLp);
            actions.addView(cancel, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            card.addView(actions, actionsLp);
            edit.setOnClickListener(v -> showReminderEditor(item));
            cancel.setOnClickListener(v -> {
                ReminderScheduler.cancel(this, item.id);
                Toast.makeText(this, "Reminder cancelled", Toast.LENGTH_SHORT).show();
                refresh();
            });
            reminderList.addView(card, cardLp());
        }
    }

    private void showReminderEditor(ReminderStore.Item existing) {
        Calendar initial = Calendar.getInstance();
        if (existing != null) initial.setTimeInMillis(existing.triggerAt);
        EditText message = new EditText(this);
        message.setSingleLine(false);
        message.setMinLines(1);
        message.setMaxLines(3);
        message.setHint("What should JARVIS remind you about?");
        if (existing != null) message.setText(existing.message);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "New reminder" : "Edit reminder")
                .setView(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Choose date and time", (dialogInterface, which) -> {
                    String text = message.getText().toString().trim();
                    if (text.isEmpty()) {
                        Toast.makeText(this, "Enter a reminder message", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    chooseReminderDateTime(text, existing, initial);
                }).create();
        UiKit.styleOrbitDialog(dialog, this, false);
        dialog.show();
    }

    private void chooseReminderDateTime(String message, ReminderStore.Item existing, Calendar chosen) {
        DatePickerDialog date = new DatePickerDialog(this, (view, year, month, day) -> {
            chosen.set(Calendar.YEAR, year);
            chosen.set(Calendar.MONTH, month);
            chosen.set(Calendar.DAY_OF_MONTH, day);
            new TimePickerDialog(this, (timeView, hour, minute) -> {
                chosen.set(Calendar.HOUR_OF_DAY, hour);
                chosen.set(Calendar.MINUTE, minute);
                chosen.set(Calendar.SECOND, 0);
                chosen.set(Calendar.MILLISECOND, 0);
                long triggerAt = chosen.getTimeInMillis();
                if (triggerAt <= System.currentTimeMillis() + 500L) {
                    Toast.makeText(this, "Choose a future date and time", Toast.LENGTH_LONG).show();
                    return;
                }
                String id = existing == null ? UUID.randomUUID().toString() : existing.id;
                long createdAt = existing == null ? System.currentTimeMillis() : existing.createdAt;
                ReminderStore.Item item = new ReminderStore.Item(id, message, triggerAt,
                        createdAt, existing == null ? "" : existing.repeat);
                ReminderScheduler.ScheduleResult result = ReminderScheduler.schedule(this, item);
                Toast.makeText(this, result.scheduled
                        ? (result.exact ? "Reminder scheduled" : "Reminder scheduled approximately")
                        : result.message, Toast.LENGTH_LONG).show();
                refresh();
            }, chosen.get(Calendar.HOUR_OF_DAY), chosen.get(Calendar.MINUTE), false).show();
        }, chosen.get(Calendar.YEAR), chosen.get(Calendar.MONTH), chosen.get(Calendar.DAY_OF_MONTH));
        date.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        date.show();
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(UiKit.dp(this, 18), UiKit.dp(this, 16), UiKit.dp(this, 18), UiKit.dp(this, 16));
        c.setBackground(UiKit.outlined(UiKit.SURFACE,
                UiKit.withAlpha(UiKit.accent(this), 38), 22, this));
        c.setElevation(UiKit.dp(this, 2));
        return c;
    }

    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiKit.dp(this, 10));
        return lp;
    }

    private Button secondaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(UiKit.accent(this));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setBackground(UiKit.rippleOutlined(UiKit.SURFACE_2,
                UiKit.withAlpha(UiKit.accent(this), 72), UiKit.accent(this), 14, this));
        UiKit.pressScale(b);
        return b;
    }

    private ImageButton iconButton(int res, String desc) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setImageTintList(ColorStateList.valueOf(UiKit.accent(this)));
        b.setBackground(UiKit.ripple(UiKit.SURFACE, UiKit.accent(this), 18, this));
        b.setContentDescription(desc);
        b.setPadding(UiKit.dp(this, 11), UiKit.dp(this, 11), UiKit.dp(this, 11), UiKit.dp(this, 11));
        UiKit.pressScale(b);
        return b;
    }
}
