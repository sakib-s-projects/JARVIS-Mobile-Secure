package com.orbit.assistant;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class TodoStoreTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("orbit_todo_v1", Context.MODE_PRIVATE)
                .edit().clear().commit();
        ReminderStore.restoreBackupJson(context, "[]");
    }

    @Test public void savesAndReloadsTasksLocally() {
        TodoStore.Task task = TodoStore.add(context, "Visit site", 1234567890000L);
        assertNotNull(task);
        List<TodoStore.Task> tasks = TodoStore.list(context);
        assertEquals(1, tasks.size());
        assertEquals(task.id, tasks.get(0).id);
        assertEquals("Visit site", tasks.get(0).title);
        assertEquals(1234567890000L, tasks.get(0).dueAt);
        assertFalse(tasks.get(0).completed);
    }

    @Test public void completionStatePersists() {
        TodoStore.Task task = TodoStore.add(context, "Submit report", 0L);
        assertTrue(TodoStore.setCompleted(context, task.id, true));
        assertTrue(TodoStore.list(context).get(0).completed);
    }

    @Test public void deleteRemovesOnlySelectedTask() {
        TodoStore.Task first = TodoStore.add(context, "Task A", 0L);
        TodoStore.Task second = TodoStore.add(context, "Task B", 0L);
        assertTrue(TodoStore.delete(context, first.id));
        assertEquals(1, TodoStore.list(context).size());
        assertEquals(second.id, TodoStore.list(context).get(0).id);
    }

    @Test public void rejectsEmptyTitlesAndEnforcesTaskLimit() {
        assertNull(TodoStore.add(context, "  ", 0L));
        for (int i = 0; i < TodoStore.MAX_TASKS; i++) {
            assertNotNull("task " + i, TodoStore.add(context, "Task " + i, 0L));
        }
        assertNull(TodoStore.add(context, "Overflow", 0L));
        assertEquals(TodoStore.MAX_TASKS, TodoStore.list(context).size());
    }

    @Test public void openTasksSortBeforeCompletedTasksAndByDueTime() {
        TodoStore.Task later = TodoStore.add(context, "Later", 2000L);
        TodoStore.Task earlier = TodoStore.add(context, "Earlier", 1000L);
        TodoStore.Task noDue = TodoStore.add(context, "No due", 0L);
        TodoStore.setCompleted(context, earlier.id, true);
        List<TodoStore.Task> tasks = TodoStore.list(context);
        assertEquals(later.id, tasks.get(0).id);
        assertEquals(noDue.id, tasks.get(1).id);
        assertEquals(earlier.id, tasks.get(2).id);
    }
}
