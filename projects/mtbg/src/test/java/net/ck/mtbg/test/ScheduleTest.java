package net.ck.mtbg.test;

import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.time.GameTime;
import org.junit.jupiter.api.Test;

import java.awt.*;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleTest
{
    @Test
    void emptyAndInvalidIndexAreHandled()
    {
        Schedule schedule = new Schedule((LifeForm) null);
        schedule.moveToNextScheduleActivity();
        assertNull(schedule.getCurrentlyActiveActivity());
        ScheduleActivity first = new ScheduleActivity();
        schedule.add(first);
        schedule.setCurrentScheduleActivityIndex(10);
        assertSame(first, schedule.getCurrentlyActiveActivity());
        assertEquals(0, schedule.getCurrentScheduleActivityIndex());
    }

    @Test
    void advancesAndWrapsThroughActivities()
    {
        Schedule schedule = new Schedule((LifeForm) null);
        ScheduleActivity first = new ScheduleActivity();
        ScheduleActivity second = new ScheduleActivity();
        schedule.add(first);
        schedule.add(second);
        assertSame(first, schedule.getCurrentlyActiveActivity());
        schedule.moveToNextScheduleActivity();
        assertSame(second, schedule.getCurrentlyActiveActivity());
        schedule.moveToNextScheduleActivity();
        assertSame(first, schedule.getCurrentlyActiveActivity());
    }

    @Test
    void comparesScheduledTimeInclusively()
    {
        GameTime start = new GameTime();
        start.setCurrentHour(12);
        start.setCurrentMinute(30);
        GameTime now = new GameTime();
        now.setCurrentHour(12);
        now.setCurrentMinute(29);
        assertFalse(Schedule.hasReachedTime(now, start));
        now.setCurrentMinute(30);
        assertTrue(Schedule.hasReachedTime(now, start));
        now.setCurrentHour(13);
        now.setCurrentMinute(0);
        assertTrue(Schedule.hasReachedTime(now, start));
        assertFalse(Schedule.hasReachedTime(null, start));
        assertFalse(Schedule.hasReachedTime(now, null));
    }

    @Test
    void copyHasIndependentActivityTimeAndTarget()
    {
        Schedule original = new Schedule((LifeForm) null);
        ScheduleActivity activity = new ScheduleActivity();
        activity.setTargetLocation(new Point(2, 3));
        GameTime start = new GameTime();
        start.setCurrentHour(8);
        activity.setStartTime(start);
        original.add(activity);
        original.setActive(true);

        Schedule copy = new Schedule(original);
        ScheduleActivity copied = copy.getCurrentlyActiveActivity();
        assertTrue(copy.isActive());
        assertNotSame(activity, copied);
        copied.getTargetLocation().move(5, 6);
        copied.getStartTime().setCurrentHour(10);
        assertEquals(new Point(2, 3), activity.getTargetLocation());
        assertEquals(8, activity.getStartTime().getCurrentHour());
    }
}
