package net.ck.mtbg.backend.time;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.util.communication.time.GameTimeChangeType;
import net.ck.mtbg.util.communication.time.GameTimeChanged;
import org.greenrobot.eventbus.EventBus;

import java.io.Serializable;

/**
 * Game time starts at 00:00 on day 1, month 1, year 0.
 * An hour has 60 minutes,
 * a day has 24 hours,
 * a month has 30 days.
 * a year has 12 months.
 * No need for more, this is good enough anyhow.
 */
@Log4j2
@Getter
@Setter
public class GameTime implements Serializable
{
    private int currentHour;
    private int currentMinute;
    private int currentDay;
    private int currentMonth;
    private int currentYear;

    private int oldHour;
    private int oldMinute;
    private int oldDay;
    private int oldMonth;

    private int oldYear;


    public GameTime()
    {
        setCurrentMinute(0);
        setCurrentHour(0);
        setCurrentDay(1);
        setCurrentMonth(1);
        setCurrentYear(0);

        setOldMinute(0);
        setOldHour(0);
        setOldDay(1);
        setOldMonth(1);
        setOldYear(0);
    }

    @Override
    public String toString()
    {
        return "GameTime{" +
                "currentDay=" + currentDay +
                ", currentHour=" + currentHour +
                ", currentMinute=" + currentMinute +
                ", currentMonth=" + currentMonth +
                ", currentYear=" + currentYear +
                '}';
    }

    /**
     * Advance the game time by the given number of minutes. Negative values
     * move the clock backwards.
     * The old fields are set to the time before this advance. One event is
     * posted with the largest changed calendar unit, or a null type if no
     * field changed.
     *
     * @param minutes the number of minutes to advance
     * @return this game time
     * @throws ArithmeticException if the resulting year cannot fit in an int
     */
    public GameTime advanceTime(int minutes)
    {
        long totalMinutes = (((((long) currentYear * 12 + currentMonth - 1) * 30
                + currentDay - 1) * 24 + currentHour) * 60 + currentMinute) + minutes;
        long totalHours = Math.floorDiv(totalMinutes, 60);
        long totalDays = Math.floorDiv(totalHours, 24);
        long totalMonths = Math.floorDiv(totalDays, 30);
        int year = Math.toIntExact(Math.floorDiv(totalMonths, 12));

        oldMinute = currentMinute;
        oldHour = currentHour;
        oldDay = currentDay;
        oldMonth = currentMonth;
        oldYear = currentYear;

        currentMinute = (int) Math.floorMod(totalMinutes, 60);
        currentHour = (int) Math.floorMod(totalHours, 24);
        currentDay = (int) Math.floorMod(totalDays, 30) + 1;
        currentMonth = (int) Math.floorMod(totalMonths, 12) + 1;
        currentYear = year;

        if (GameConfiguration.debugTime == true)
        {
            logger.info("advanced game time by {} minutes", minutes);
            logger.info("current time: {}", this);
        }

        GameTimeChangeType type = null;
        if (currentMinute != oldMinute)
        {
            type = GameTimeChangeType.MINUTE;
            //logger.info("minute changed");
        }

        if (currentHour != oldHour)
        {
            type = GameTimeChangeType.HOUR;
            //logger.info("hour changed");
        }

        if (currentDay != oldDay)
        {
            type = GameTimeChangeType.DAY;
            //logger.info("day changed");
        }

        if (currentMonth != oldMonth)
        {
            type = GameTimeChangeType.MONTH;
            //logger.info("month changed");
        }

        if (currentYear != oldYear)
        {
            type = GameTimeChangeType.YEAR;
            //logger.info("year changed");
        }
        if (GameConfiguration.debugEvents == true)
        {
            logger.debug("fire new game time change");
        }
        EventBus.getDefault().post(new GameTimeChanged(type));

        return this;
    }

    public boolean greaterOrEqual(GameTime time)
    {
        if (this.getCurrentHour() == time.getCurrentHour())
        {
            if (this.getCurrentMinute() == time.getCurrentMinute())
            {
                return true;
            }
            else if (this.getCurrentMinute() < time.getCurrentMinute())
            {
                return false;
            }
            else
            {
                return true;
            }
        }
        else if (this.getCurrentHour() < time.getCurrentHour())
        {
            return false;
        }
        else
        {
            return true;
        }
    }
}
