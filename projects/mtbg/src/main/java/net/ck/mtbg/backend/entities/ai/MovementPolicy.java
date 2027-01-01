package net.ck.mtbg.backend.entities.ai;

import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;

public final class MovementPolicy
{
    private MovementPolicy()
    {
    }

    public static void determine(LifeForm entity)
    {
        if (!entity.getMapPosition().equals(entity.getRunningAction().getGetWhere()))
        {
            entity.doAction(new NPCAction(entity.getRunningAction()));
            return;
        }
        completeCurrentActivity(entity);
    }

    public static void completeCurrentActivity(LifeForm entity)
    {
        Schedule schedule = entity.getSchedule();
        if (schedule != null && !schedule.getActivities().isEmpty())
        {
            ScheduleActivity activity = schedule.getCurrentlyActiveActivity();
            if (activity != null && activity.isActive())
            {
                activity.setActive(false);
                schedule.moveToNextScheduleActivity();
            }
        }
        entity.setRunningAction(null);
    }
}
