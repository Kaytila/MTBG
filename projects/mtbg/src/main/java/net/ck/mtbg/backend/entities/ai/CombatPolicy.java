package net.ck.mtbg.backend.entities.ai;

import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.util.communication.keyboard.framework.ActionFactory;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.AttackAction;
import net.ck.mtbg.util.communication.keyboard.gameactions.SpaceAction;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.util.utils.NPCUtils;

import java.awt.*;
import java.util.*;
import java.util.Queue;

@Log4j2
public final class CombatPolicy
{
    private CombatPolicy()
    {
    }

    public static void determine(LifeForm entity)
    {
        if (entity.getVictim() == null)
        {
            logger.warn("NPC {} is hostile without a victim; waiting", entity.getId());
            entity.doAction(new NPCAction(new SpaceAction()));
            return;
        }
        MapTile sourceTile = MapUtils.getMapTileByCoordinatesAsPoint(entity.getMapPosition());
        if (sourceTile == null)
        {
            entity.doAction(new NPCAction(new SpaceAction()));
            return;
        }
        if (sourceTile.isHidden())
        {
            entity.doAction(NPCUtils.calculateVictimDirection(entity));
            return;
        }

        boolean adjacent = MapUtils.isAdjacent(entity.getMapPosition(), entity.getVictim().getMapPosition());
        boolean preferMelee = adjacent || isAtOrBelowHalfHealth(entity);
        if (preferMelee && !isEquippedWith(entity, WeaponTypes.MELEE))
        {
            entity.switchWeapon(WeaponTypes.MELEE);
            if (isEquippedWith(entity, WeaponTypes.MELEE))
            {
                return;
            }
        }
        if (preferMelee && isEquippedWith(entity, WeaponTypes.MELEE))
        {
            if (adjacent)
            {
                attack(entity);
            }
            else
            {
                entity.doAction(NPCUtils.calculateVictimDirection(entity));
            }
            return;
        }

        if (!adjacent)
        {
            rangedOrPursue(entity);
            return;
        }
        attack(entity);
    }

    private static void rangedOrPursue(LifeForm entity)
    {
        if (!entity.isRanged())
        {
            entity.doAction(NPCUtils.calculateVictimDirection(entity));
            return;
        }
        if (entity.getWeapon() == null)
        {
            entity.switchWeapon(WeaponTypes.RANGED);
            return;
        }
        if (entity.getWeapon().getType() != WeaponTypes.RANGED)
        {
            entity.switchWeapon(WeaponTypes.RANGED);
            return;
        }

        int distance = MapUtils.calculateMaxDistance(entity.getMapPosition(), entity.getVictim().getMapPosition());
        boolean clearShot = MapUtils.hasLineOfSight(entity.getMapPosition(), entity.getVictim().getMapPosition());
        if (entity.getWeapon().getRange() < distance || !clearShot)
        {
            entity.doAction(findFiringPosition(entity, entity.getWeapon().getRange()));
        }
        else
        {
            attack(entity);
        }
    }

    private static void attack(LifeForm entity)
    {
        AttackAction action = new AttackAction();
        action.setGetWhere(entity.getVictim().getMapPosition());
        entity.doAction(new NPCAction(action));
    }

    private static boolean isEquippedWith(LifeForm lifeForm, WeaponTypes type)
    {
        return lifeForm.getWeapon() != null && lifeForm.getWeapon().getType() == type;
    }

    private static boolean isAtOrBelowHalfHealth(LifeForm lifeForm)
    {
        if (!(lifeForm instanceof NPC npc))
        {
            return false;
        }
        return (long) npc.getHealth() * 2 <= npc.getMaxHealth();
    }

    private static NPCAction findFiringPosition(LifeForm entity, int weaponRange)
    {
        if (entity.isStatic())
        {
            return new NPCAction(new SpaceAction());
        }
        Point start = entity.getMapPosition();
        Point target = entity.getVictim().getMapPosition();
        Queue<Point> queue = new ArrayDeque<>();
        Map<Point, KeyboardActionType> firstSteps = new HashMap<>();
        Set<Point> visited = new HashSet<>();
        queue.add(start);
        visited.add(start);
        int[][] offsets = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        KeyboardActionType[] directions = {
                KeyboardActionType.NORTH, KeyboardActionType.EAST,
                KeyboardActionType.SOUTH, KeyboardActionType.WEST
        };
        while (!queue.isEmpty())
        {
            Point position = queue.remove();
            if (!position.equals(start)
                    && MapUtils.calculateMaxDistance(position, target) <= weaponRange
                    && MapUtils.hasLineOfSight(position, target))
            {
                return new NPCAction(ActionFactory.createAction(firstSteps.get(position)));
            }
            for (int i = 0; i < offsets.length; i++)
            {
                Point next = new Point(position.x + offsets[i][0], position.y + offsets[i][1]);
                if (visited.contains(next))
                {
                    continue;
                }
                MapTile tile = MapUtils.getMapTileByCoordinates(next);
                if (tile == null || (tile.isBlocked() && !tile.isOpenable()) || tile.getLifeForm() != null)
                {
                    continue;
                }
                visited.add(next);
                firstSteps.put(next, position.equals(start) ? directions[i] : firstSteps.get(position));
                queue.add(next);
            }
        }
        return new NPCAction(new SpaceAction());
    }
}
