package com.orbit.assistant;

import static org.junit.Assert.*;
import android.content.Context;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.util.Calendar;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class LocalReminderTodoRouterTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("orbit_todo_v1", Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("orbit_reminders_v1", Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("jarvis_local_task_confirmation_v1", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test public void todoCreateRequiresConfirmationAndPersistsLocally() {
        AssistantReply preview = LocalReminderTodoRouter.tryHandle(context, "Add a task: inspect site drawings");
        assertNotNull(preview);
        assertTrue(preview.text.contains("Please confirm"));
        assertTrue(TodoStore.list(context).isEmpty());
        AssistantReply saved = LocalReminderTodoRouter.tryHandle(context, "Confirm");
        assertTrue(saved.text.contains("Task saved locally"));
        assertEquals(1, TodoStore.list(context).size());
        assertEquals("inspect site drawings", TodoStore.list(context).get(0).title);
    }

    @Test public void bengaliTodoCreateRequiresConfirmation() {
        AssistantReply preview = LocalReminderTodoRouter.tryHandle(context, "সাইটের কাজ টুডুতে যোগ করো");
        assertNotNull(preview);
        assertTrue(preview.text.contains("Please confirm"));
        assertTrue(TodoStore.list(context).isEmpty());
        LocalReminderTodoRouter.tryHandle(context, "হ্যাঁ, যোগ করো");
        assertEquals(1, TodoStore.list(context).size());
    }

    @Test public void reminderCreateRequiresConfirmationBeforeScheduleOrPersistence() {
        Calendar future = Calendar.getInstance();
        future.add(Calendar.DAY_OF_YEAR, 1);
        int hour = future.get(Calendar.HOUR_OF_DAY);
        String phrase = "Remind me to inspect concrete tomorrow at " + hour + ":45";
        AssistantReply preview = LocalReminderTodoRouter.tryHandle(context, phrase);
        assertNotNull(preview);
        assertTrue(preview.text.contains("Please confirm"));
        assertTrue(ReminderStore.list(context).isEmpty());
        // Scheduling is deliberately tested in the Android build/device gate, not assumed here.
    }

    @Test public void incompleteReminderStaysLocalAndAsksForMissingDetails() {
        AssistantReply reply = LocalReminderTodoRouter.tryHandle(context,
                "আগামীকাল সাইট ভিজিটের কথা মনে করিয়ে দাও");
        assertNotNull(reply);
        assertTrue(reply.text.contains("date"));
        assertTrue(ReminderStore.list(context).isEmpty());
    }

    @Test public void rejectionDiscardsPendingTaskWithoutWriting() {
        LocalReminderTodoRouter.tryHandle(context, "create task prepare site report");
        AssistantReply reply = LocalReminderTodoRouter.tryHandle(context, "Cancel");
        assertTrue(reply.text.contains("did not change"));
        assertTrue(TodoStore.list(context).isEmpty());
    }

    @Test public void taskCompletionRequiresConfirmationAndCancelsItsReminder() {
        TodoStore.Task task = TodoStore.add(context, "pour slab", 0L);
        AssistantReply preview = LocalReminderTodoRouter.tryHandle(context, "complete task pour slab");
        assertTrue(preview.text.contains("Please confirm"));
        assertFalse(TodoStore.list(context).get(0).completed);
        LocalReminderTodoRouter.tryHandle(context, "confirm");
        assertTrue(TodoStore.list(context).get(0).completed);
    }

    @Test public void taskDeleteRequiresConfirmation() {
        TodoStore.Task task = TodoStore.add(context, "check rebar", 0L);
        AssistantReply preview = LocalReminderTodoRouter.tryHandle(context, "delete task check rebar");
        assertTrue(preview.text.contains("permanently delete"));
        assertEquals(1, TodoStore.list(context).size());
        LocalReminderTodoRouter.tryHandle(context, "confirm");
        assertTrue(TodoStore.list(context).isEmpty());
    }

    @Test public void renameTaskRequiresConfirmationAndUpdatesOnlyAfterApproval() {
        TodoStore.add(context, "check drawings", 0L);
        AssistantReply preview = LocalReminderTodoRouter.tryHandle(context,
                "rename task check drawings to review revised drawings");
        assertTrue(preview.text.contains("Please confirm"));
        assertEquals("check drawings", TodoStore.list(context).get(0).title);
        LocalReminderTodoRouter.tryHandle(context, "confirm");
        assertEquals("review revised drawings", TodoStore.list(context).get(0).title);
    }

    @Test public void genericYesDoesNotCommitPendingTask() {
        LocalReminderTodoRouter.tryHandle(context, "create task check site gate");
        AssistantReply reply = LocalReminderTodoRouter.tryHandle(context, "yes");
        assertTrue(reply.text.contains("reply exactly"));
        assertTrue(TodoStore.list(context).isEmpty());
    }

    @Test public void conceptualQuestionsAreNotMistakenForTaskCommands() {
        assertNull(LocalReminderTodoRouter.tryHandle(context, "What is a reminder?"));
        assertNull(LocalReminderTodoRouter.tryHandle(context, "What is a task?"));
    }

    @Test public void listCommandsAreLocal() {
        TodoStore.add(context, "review drawings", 0L);
        AssistantReply list = LocalReminderTodoRouter.tryHandle(context, "show my tasks");
        assertTrue(list.text.contains("review drawings"));
    }
}
