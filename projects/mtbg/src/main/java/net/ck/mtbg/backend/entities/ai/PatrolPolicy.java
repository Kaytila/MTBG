package net.ck.mtbg.backend.entities.ai;

import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.util.communication.keyboard.gameactions.MoveAction;

import java.awt.*;

@Log4j2
public final class PatrolPolicy
{
    private PatrolPolicy()
    {
    }

    public static void determine(LifeForm entity)
    {
        if (!entity.getQueuedActions().isEmpty())
        {
            entity.doAction(new NPCAction(entity.getQueuedActions().poll()));
            return;
        }
        if (!entity.getMapPosition().equals(entity.getTargetMapPosition()))
        {
            MoveAction action = new MoveAction();
            action.setGetWhere(new Point(entity.getTargetMapPosition()));
            entity.doAction(new NPCAction(action));
            return;
        }
        if (entity.getMapPosition().equals(entity.getOriginalMapPosition()))
        {
            entity.setTargetMapPosition(entity.getOriginalTargetMapPosition());
        }
        else
        {
            entity.setTargetMapPosition(entity.getOriginalMapPosition());
        }
    }
}
