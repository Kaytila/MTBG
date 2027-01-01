package net.ck.mtbg.backend.entities.ai;

import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;

public final class SchedulePolicy
{
    private SchedulePolicy()
    {
    }

    public static void run(LifeForm entity)
    {
        Schedule schedule = entity.getSchedule();
        if (schedule == null || !schedule.isActive() || schedule.getActivities() == null)
        {
            return;
        }
        ScheduleActivity activity = schedule.getCurrentlyActiveActivity();
        if (activity == null)
        {
            return;
        }
        GameTime startTime = activity.getStartTime();
        if (Schedule.hasReachedTime(Game.getCurrent().getGameTime(), startTime))
        {
            if (!activity.isActive())
            {
                activity.setActive(true);
            }
            AbstractKeyboardAction action = activity.getAction();
            if (action != null)
            {
                if (action.getType() == KeyboardActionType.MOVE)
                {
                    entity.setRunningAction(action);
                }
                entity.doAction(new NPCAction(action));
                if (action.getType() != KeyboardActionType.MOVE)
                {
                    MovementPolicy.completeCurrentActivity(entity);
                }
            }
        }
    }
}
