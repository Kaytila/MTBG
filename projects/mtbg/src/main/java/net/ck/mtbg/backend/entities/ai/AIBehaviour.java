package net.ck.mtbg.backend.entities.ai;

import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.util.utils.NPCUtils;
import net.ck.mtbg.weather.DayNight;

/**
 * Compatibility dispatcher for NPC AI policies.
 * Role and domain-specific decisions live in policy classes.
 */
@Log4j2
public final class AIBehaviour
{
    private AIBehaviour()
    {
    }

    public static void determineCombat(LifeForm entity)
    {
        CombatPolicy.determine(entity);
    }

    public static void determinePatrol(LifeForm entity)
    {
        PatrolPolicy.determine(entity);
    }

    public static void determineMove(LifeForm entity)
    {
        MovementPolicy.determine(entity);
    }

    public static void determineRandom(LifeForm entity)
    {
        EnvironmentPolicy.determineRandom(entity);
    }

    public static NPCAction calculateAction(LifeForm entity)
    {
        return EnvironmentPolicy.calculateAction(entity);
    }

    public static NPCAction findDoorClosingAction(LifeForm entity)
    {
        return EnvironmentPolicy.findDoorClosingAction(entity);
    }

    public static NPCAction wanderAround(LifeForm entity, int direction)
    {
        return EnvironmentPolicy.wander(entity, direction);
    }

    public static void determineAction(LifeForm entity)
    {
        if (!NPCUtils.isActive(entity))
        {
            return;
        }
        if (!entity.isHostile())
        {
            DayNight time = MapUtils.calculateDayOrNight();
            if (time == DayNight.DAY || time == DayNight.NIGHT)
            {
                NPCAction lightAction = EnvironmentPolicy.findLightAction(entity, time == DayNight.NIGHT);
                if (lightAction != null)
                {
                    entity.doAction(lightAction);
                    return;
                }
            }
            NPCAction doorAction = EnvironmentPolicy.findDoorClosingAction(entity);
            if (doorAction != null)
            {
                entity.doAction(doorAction);
                return;
            }
        }
        if (entity.isHostile())
        {
            CombatPolicy.determine(entity);
        }
        else if (entity.isPatrolling())
        {
            PatrolPolicy.determine(entity);
        }
        else if (entity.getRunningAction() != null)
        {
            if (entity.getRunningAction().getType() == KeyboardActionType.MOVE)
            {
                MovementPolicy.determine(entity);
            }
        }
        else if (!entity.getQueuedActions().isEmpty())
        {
            entity.doAction(new NPCAction(entity.getQueuedActions().poll()));
        }
        else if (hasActiveSchedule(entity))
        {
            SchedulePolicy.run(entity);
        }
        else
        {
            EnvironmentPolicy.determineRandom(entity);
        }
    }

    private static boolean hasActiveSchedule(LifeForm entity)
    {
        Schedule schedule = entity.getSchedule();
        return schedule != null && schedule.isActive()
                && schedule.getCurrentlyActiveActivity() != null;
    }
}
