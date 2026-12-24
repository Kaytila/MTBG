package net.ck.mtbg.util.utils;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.entities.entities.LifeFormState;
import net.ck.mtbg.items.AbstractItem;
import net.ck.mtbg.items.Armor;
import net.ck.mtbg.items.ArmorPositions;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.util.astar.AStar;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import org.apache.commons.lang3.Range;

import java.awt.*;
import java.util.List;
import java.util.Random;

@Getter
@Setter
@Log4j2
public class NPCUtils
{
    public static boolean calculateHit(LifeForm attacker, LifeForm defender)
    {
        int baseHitChance = 50;
        int attackDex = attacker.getAttributes().get(AttributeTypes.DEXTERITY).getValue();
        int defendDex = defender.getAttributes().get(AttributeTypes.DEXTERITY).getValue();
        if (GameConfiguration.debugNPC == true)
        {
            logger.debug("attack dex: {}", attackDex);
            logger.debug("defendDex dex: {}", defendDex);
        }
        int diff = attackDex - defendDex;

        if (diff > 0)
        {
            //more nimble attacker
            baseHitChance = baseHitChance + (diff * 4);
        }
        else if (diff == 0)
        {
            //equal - favor attack slightly
            baseHitChance = baseHitChance + 5;
        }
        else
        {
            //defender more nimble
            baseHitChance = baseHitChance - (diff * 4);
        }

        Random rand = new Random();
        int random = rand.nextInt(100);
        if (GameConfiguration.debugNPC == true)
        {
            logger.debug("random: {}", random);
            logger.debug("hit chance: {}", baseHitChance);
        }
        return baseHitChance > random;
    }

    /**
     * damage calculation:
     * take strength (direct value) + random weapon damage ((high - low) + low)
     * in club 1d4 => rand(4 - 1) + 1. This should be correct. I hope.
     * - AC
     * equals damage. this makes strength too important, but it is good enough for now.
     */
    public static int calculateDamage(LifeForm attacker, LifeForm defender)
    {
        int attackStr = attacker.getAttributes().get(AttributeTypes.STRENGTH).getValue();
        Range<Integer> attackWeapon = attacker.getWeapon().getWeaponDamage();
        int low = attackWeapon.getMinimum();
        int high = attackWeapon.getMaximum();
        Random rand = new Random();

        int defendAC = defender.getArmorClass();

        return (attackStr + (rand.nextInt(high - low) + low)) - defendAC;
    }

    public static Armor calculateArmorToWear(ArmorPositions armorPosition)
    {

        for (AbstractItem item : Game.getCurrent().getCurrentPlayer().getInventory().getInventory())
        {
            if (item instanceof Armor)
            {
                if (((Armor) item).getPosition().equals(armorPosition))
                {
                    return (Armor) item;
                }
            }
        }
        return null;
    }


    public static NPCAction calculateVictimDirection(LifeForm n)
    {
        Point source = n.getMapPosition();
        Point target = n.getVictim().getMapPosition();
        if (source.x != target.x)
        {
            int nextX = source.x + Integer.signum(target.x - source.x);
            if (!MapUtils.lookAhead(nextX, source.y))
            {
                return new NPCAction(nextX < source.x ? new WestAction() : new EastAction());
            }
        }
        if (source.y != target.y)
        {
            int nextY = source.y + Integer.signum(target.y - source.y);
            if (!MapUtils.lookAhead(source.x, nextY))
            {
                return new NPCAction(nextY < source.y ? new NorthAction() : new SouthAction());
            }
        }
        return calculateVictimDirectionAStar(n);
    }

    public static NPCAction calculateVictimDirectionAStar(LifeForm n)
    {
        Point sourcePoint = n.getMapPosition();
        Point targetPoint = n.getVictim().getMapPosition();
        if (GameConfiguration.debugNPC == true)
        {
            logger.debug("source: {}", sourcePoint);
            logger.debug("target: {}", targetPoint);
        }
        MapTile start = MapUtils.getMapTileByCoordinatesAsPoint(sourcePoint);
        MapTile target = MapUtils.getMapTileByCoordinatesAsPoint(targetPoint);
        if (start == null || target == null)
        {
            return new NPCAction(new SpaceAction());
        }
        AStar.initialize(Game.getCurrent().getCurrentMap().getSize().y,
                Game.getCurrent().getCurrentMap().getSize().x, start, target,
                Game.getCurrent().getCurrentMap());
        List<MapTile> path = AStar.findPath();

        if (GameConfiguration.debugNPC == true)
        {
            logger.debug("A* path result: size={}", path.size());
        }
        if (path.size() < 2)
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.warn("A* returned empty path from {} to {}. NPC waits.", sourcePoint, targetPoint);
            }
            return new NPCAction(new SpaceAction());
        }

        MapTile node = path.get(1);
        int deltaX = node.getX() - sourcePoint.x;
        int deltaY = node.getY() - sourcePoint.y;
        if (deltaX > 0)
        {
            return new NPCAction(new EastAction());
        }
        if (deltaX < 0)
        {
            return new NPCAction(new WestAction());
        }
        if (deltaY > 0)
        {
            return new NPCAction(new SouthAction());
        }
        if (deltaY < 0)
        {
            return new NPCAction(new NorthAction());
        }
        return new NPCAction(new SpaceAction());
    }

    /**
     * calculate the on-screen pixel position of the provided Map Point.
     *
     * @param mapPoint - the map point
     * @return a point with screen position (NOT UI Position)
     */
    public static Point calculateScreenPositionFromMapPosition(Point mapPoint)
    {
        final Point playerMapPosition = Game.getCurrent().getCurrentPlayer().getMapPosition();
        return calculateScreenPositionFromMapPosition(mapPoint, playerMapPosition);
    }

    public static Point calculateScreenPositionFromMapPosition(Point mapPoint, Point playerMapPosition)
    {
        if (playerMapPosition == null)
        {
            Point fallback = Game.getCurrent().getCurrentPlayer().getMapPosition();
            playerMapPosition = new Point(fallback.x, fallback.y);
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("calculateScreenPositionFromMapPosition: playerMapPosition was null, fallback used: {}", playerMapPosition);
            }
        }

        // Use the exact same transform as entity/tile rendering: player UI anchor + map delta.
        final Point playerUIPosition = Game.getCurrent().getCurrentPlayer().getUIPosition();
        final int uiX = playerUIPosition.x + (mapPoint.x - playerMapPosition.x);
        final int uiY = playerUIPosition.y + (mapPoint.y - playerMapPosition.y);

        final Point result = new Point(
                uiX * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2),
                uiY * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)
        );

        if (GameConfiguration.debugNPC == true)
        {
            logger.debug(
                    "calculateScreenPositionFromMapPosition: mapPoint={}, playerMapPosition={}, playerUIPosition={}, ui=({}, {}), screen={}",
                    mapPoint,
                    playerMapPosition,
                    playerUIPosition,
                    uiX,
                    uiY,
                    result
            );
        }

        return result;
    }

    public static Point calculatePlayerPosition()
    {
        int Px = (Game.getCurrent().getCurrentPlayer().getUIPosition().x * GameConfiguration.tileSize) + (GameConfiguration.tileSize / 2);
        int Py = (Game.getCurrent().getCurrentPlayer().getUIPosition().y * GameConfiguration.tileSize) + (GameConfiguration.tileSize / 2);
        return new Point(Px, Py);
    }

    /**
     * checks if the life form is not dead or unconscious or asleep
     *
     * @param e life form
     * @return true if is active, false if not
     */
    public static boolean isActive(LifeForm e)
    {
        if ((e.getState().equals(LifeFormState.DEAD)) || (e.getState().equals(LifeFormState.UNCONSCIOUS)) || (e.getState().equals(LifeFormState.ASLEEP)))
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.info("NPC {} is {}", e.getId(), e.getState());
            }
            return false;
        }
        return true;
    }
}
