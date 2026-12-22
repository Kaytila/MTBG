package net.ck.mtbg.test;

import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.util.communication.time.GameTimeChangeType;
import net.ck.mtbg.util.communication.time.GameTimeChanged;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameTimeTest
{
    @Test
    void advancesMinutesAndHours()
    {
        GameTime time = new GameTime();
        time.setCurrentHour(10);
        time.setCurrentMinute(50);

        assertSame(time, time.advanceTime(25));
        assertEquals(11, time.getCurrentHour());
        assertEquals(15, time.getCurrentMinute());
        assertEquals(1, time.getCurrentDay());
    }

    @Test
    void crossingMidnightPreservesRemainingMinutes()
    {
        GameTime time = new GameTime();
        time.setCurrentHour(23);
        time.setCurrentMinute(55);

        time.advanceTime(10);

        assertEquals(2, time.getCurrentDay());
        assertEquals(0, time.getCurrentHour());
        assertEquals(5, time.getCurrentMinute());
    }

    @Test
    void crossingEndOfMonthStartsNextMonthOnDayOne()
    {
        GameTime time = new GameTime();
        time.setCurrentDay(30);
        time.setCurrentHour(23);
        time.setCurrentMinute(59);

        time.advanceTime(1);

        assertEquals(2, time.getCurrentMonth());
        assertEquals(1, time.getCurrentDay());
        assertEquals(0, time.getCurrentHour());
        assertEquals(0, time.getCurrentMinute());
    }

    @Test
    void thirtiethDayRemainsInSameMonth()
    {
        GameTime time = new GameTime();
        time.setCurrentDay(29);
        time.setCurrentHour(23);
        time.setCurrentMinute(59);

        time.advanceTime(1);

        assertEquals(1, time.getCurrentMonth());
        assertEquals(30, time.getCurrentDay());
        assertEquals(0, time.getCurrentHour());
        assertEquals(0, time.getCurrentMinute());
    }

    @Test
    void crossingEndOfYearStartsNextYearOnMonthAndDayOne()
    {
        GameTime time = new GameTime();
        time.setCurrentMonth(12);
        time.setCurrentDay(30);
        time.setCurrentHour(23);
        time.setCurrentMinute(59);

        time.advanceTime(1);

        assertEquals(1, time.getCurrentYear());
        assertEquals(1, time.getCurrentMonth());
        assertEquals(1, time.getCurrentDay());
        assertEquals(0, time.getCurrentHour());
        assertEquals(0, time.getCurrentMinute());
    }

    @Test
    void twelfthMonthRemainsInSameYear()
    {
        GameTime time = new GameTime();
        time.setCurrentYear(4);
        time.setCurrentMonth(11);
        time.setCurrentDay(30);
        time.setCurrentHour(23);
        time.setCurrentMinute(59);

        time.advanceTime(1);

        assertEquals(4, time.getCurrentYear());
        assertEquals(12, time.getCurrentMonth());
        assertEquals(1, time.getCurrentDay());
        assertEquals(0, time.getCurrentHour());
        assertEquals(0, time.getCurrentMinute());
    }

    @Test
    void publishesChangesRelativeToPreviousAdvance()
    {
        GameTime time = new GameTime();
        TimeEvents events = new TimeEvents();
        EventBus.getDefault().register(events);
        try
        {
            time.advanceTime(60);
            time.advanceTime(1);
            assertEquals(List.of(GameTimeChangeType.HOUR, GameTimeChangeType.MINUTE), events.types);
        }
        finally
        {
            EventBus.getDefault().unregister(events);
        }
    }

    @Test
    void largeAdvanceCarriesAcrossMultipleCalendarUnits()
    {
        GameTime time = new GameTime();
        time.setCurrentYear(2);
        time.setCurrentMonth(11);
        time.setCurrentDay(29);
        time.setCurrentHour(23);
        time.setCurrentMinute(50);

        time.advanceTime(2 * 12 * 30 * 24 * 60 + 31 * 24 * 60 + 130);

        assertEquals(5, time.getCurrentYear());
        assertEquals(1, time.getCurrentMonth());
        assertEquals(1, time.getCurrentDay());
        assertEquals(2, time.getCurrentHour());
        assertEquals(0, time.getCurrentMinute());
        assertEquals(2, time.getOldYear());
        assertEquals(11, time.getOldMonth());
        assertEquals(29, time.getOldDay());
        assertEquals(23, time.getOldHour());
        assertEquals(50, time.getOldMinute());
    }

    @Test
    void negativeAdvanceCrossesYearBoundary()
    {
        GameTime time = new GameTime();
        time.advanceTime(-1);
        assertEquals(-1, time.getCurrentYear());
        assertEquals(12, time.getCurrentMonth());
        assertEquals(30, time.getCurrentDay());
        assertEquals(23, time.getCurrentHour());
        assertEquals(59, time.getCurrentMinute());
    }

    @Test
    void maximumMinuteAdvanceMatchesTwoSmallerAdvances()
    {
        GameTime single = new GameTime();
        GameTime split = new GameTime();
        single.advanceTime(Integer.MAX_VALUE);
        split.advanceTime(1_000_000_000);
        split.advanceTime(Integer.MAX_VALUE - 1_000_000_000);
        assertEquals(split.getCurrentYear(), single.getCurrentYear());
        assertEquals(split.getCurrentMonth(), single.getCurrentMonth());
        assertEquals(split.getCurrentDay(), single.getCurrentDay());
        assertEquals(split.getCurrentHour(), single.getCurrentHour());
        assertEquals(split.getCurrentMinute(), single.getCurrentMinute());
    }

    @Test
    void publishesLargestChangedCalendarUnitAndKeepsZeroAdvanceEvent()
    {
        GameTime time = new GameTime();
        time.setCurrentMonth(12);
        time.setCurrentDay(30);
        time.setCurrentHour(23);
        time.setCurrentMinute(59);
        TimeEvents events = new TimeEvents();
        EventBus.getDefault().register(events);
        try
        {
            time.advanceTime(1);
            time.advanceTime(24 * 60);
            time.advanceTime(0);
            assertEquals(3, events.types.size());
            assertEquals(GameTimeChangeType.YEAR, events.types.get(0));
            assertEquals(GameTimeChangeType.DAY, events.types.get(1));
            assertNull(events.types.get(2));
            assertEquals(2, time.getOldDay());
            assertEquals(1, time.getOldYear());
        }
        finally
        {
            EventBus.getDefault().unregister(events);
        }
    }

    @Test
    void exceedingYearRangeDoesNotChangeClock()
    {
        GameTime time = new GameTime();
        time.setCurrentYear(Integer.MAX_VALUE);
        time.setCurrentMonth(12);
        time.setCurrentDay(30);
        time.setCurrentHour(23);
        time.setCurrentMinute(59);

        assertThrows(ArithmeticException.class, () -> time.advanceTime(1));
        assertEquals(Integer.MAX_VALUE, time.getCurrentYear());
        assertEquals(12, time.getCurrentMonth());
        assertEquals(30, time.getCurrentDay());
        assertEquals(23, time.getCurrentHour());
        assertEquals(59, time.getCurrentMinute());
        assertEquals(0, time.getOldYear());
    }

    @Test
    void comparesTimeOfDayAtAndAroundBoundary()
    {
        GameTime start = new GameTime();
        start.setCurrentHour(9);
        start.setCurrentMinute(30);
        GameTime current = new GameTime();
        current.setCurrentHour(9);
        current.setCurrentMinute(29);
        assertFalse(current.greaterOrEqual(start));
        current.setCurrentMinute(30);
        assertTrue(current.greaterOrEqual(start));
        current.setCurrentHour(10);
        current.setCurrentMinute(0);
        assertTrue(current.greaterOrEqual(start));
    }

    public static class TimeEvents
    {
        final List<GameTimeChangeType> types = new ArrayList<>();

        @Subscribe
        public void onTimeChanged(GameTimeChanged event)
        {
            types.add(event.getType());
        }
    }
}
