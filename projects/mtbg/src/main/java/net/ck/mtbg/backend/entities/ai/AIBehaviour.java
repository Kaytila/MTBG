package net.ck.mtbg.backend.entities.ai;


import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.util.communication.keyboard.framework.ActionFactory;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.util.utils.NPCUtils;
import net.ck.mtbg.weather.DayNight;
import org.apache.commons.lang3.Range;

import java.awt.*;
import java.util.*;
import java.util.Queue;

@SuppressWarnings("PointlessBooleanExpression")
@Log4j2
@Setter
@Getter
public class AIBehaviour
{
    public static void determineCombat(LifeForm e)
    {
        if (e.getVictim() == null)
        {
            logger.warn("NPC {} is hostile without a victim; waiting", e.getId());
            e.doAction(new NPCAction(new SpaceAction()));
            return;
        }
        if (Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(e.getMapPosition())).isHidden())
        {
            //noinspection PointlessBooleanExpression
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} at position: {} moving towards player", e.getId(), e.getMapPosition());
            }
            e.doAction((NPCUtils.calculateVictimDirection(e)));
        }
        else
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} trying to attack", e.getId());
            }
            boolean adjacent = MapUtils.isAdjacent(e.getMapPosition(), e.getVictim().getMapPosition());
            boolean preferMelee = adjacent || isAtOrBelowHalfHealth(e);
            if (preferMelee && !isEquippedWith(e, WeaponTypes.MELEE))
            {
                e.switchWeapon(WeaponTypes.MELEE);
                if (isEquippedWith(e, WeaponTypes.MELEE))
                {
                    return;
                }
            }
            if (preferMelee && isEquippedWith(e, WeaponTypes.MELEE))
            {
                if (adjacent)
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("npc {} attacking", e.getId());
                    }
                    AttackAction action = new AttackAction();
                    action.setGetWhere(e.getVictim().getMapPosition());
                    e.doAction(new NPCAction(action));
                }
                else
                {
                    e.doAction(NPCUtils.calculateVictimDirection(e));
                }
            }
            else if (!adjacent)
            {
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("npc {} is out of melee range, what to do", e.getId());
                }
                //Weapon sling = getWeaponList().get(3);
                //e.getItem(sling);
                //npc has ranged weapon wielded or has one in inventory
                if (e.isRanged())
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("NPC {} has ranged capabilities", e.getId());
                    }
                    //wielded attack
                    if (e.getWeapon() != null)
                    {
                        if (e.getWeapon().getType().equals(WeaponTypes.RANGED))
                        {
                            int distance = MapUtils.calculateMaxDistance(e.getMapPosition(), e.getVictim().getMapPosition());
                            boolean clearShot = MapUtils.hasLineOfSight(e.getMapPosition(), e.getVictim().getMapPosition());
                            if (e.getWeapon().getRange() < distance || !clearShot)
                            {
                                if (GameConfiguration.debugNPC == true)
                                {
                                    logger.debug("npc {} needs a firing position", e.getId());
                                }
                                e.doAction(findFiringPositionAction(e, e.getWeapon().getRange()));
                            }
                            else
                            {
                                //todo check weapon range here
                                //todo implement range check
                                //todo implement rage on weapon
                                if (GameConfiguration.debugNPC == true)
                                {
                                    logger.debug("npc {} already wields ranged weapon, attack!", e.getId());
                                }
                                AttackAction ac = new AttackAction();
                                ac.setGetWhere(e.getVictim().getMapPosition());
                                NPCAction action = new NPCAction(ac);
                                e.doAction(action);
                            }
                            //return;
                        }
                        //in inventory, wield
                        else
                        {
                            if (GameConfiguration.debugNPC == true)
                            {
                                logger.debug("npc {} has ranged weapon in inventory, switch", e.getId());
                            }
                            e.switchWeapon(WeaponTypes.RANGED);
                            //return;
                        }
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} weapon is null", e.getId());
                        }
                        e.switchWeapon(WeaponTypes.RANGED);
                    }
                }
                else
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("npc {} - victim is out of range move towards victim", e.getId());
                    }
                    e.doAction((NPCUtils.calculateVictimDirection(e)));
                }
            }
            else
            {
                AttackAction action = new AttackAction();
                action.setGetWhere(e.getVictim().getMapPosition());
                e.doAction(new NPCAction(action));
            }
        }
    }

    private static boolean isEquippedWith(LifeForm lifeForm, WeaponTypes type)
    {
        return lifeForm.getWeapon() != null && lifeForm.getWeapon().getType() == type;
    }

    private static NPCAction findFiringPositionAction(LifeForm e, int weaponRange)
    {
        if (e.isStatic())
        {
            return new NPCAction(new SpaceAction());
        }
        Point start = e.getMapPosition();
        Point target = e.getVictim().getMapPosition();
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

    private static boolean isAtOrBelowHalfHealth(LifeForm lifeForm)
    {
        if (!(lifeForm instanceof NPC npc))
        {
            return false;
        }
        int maximumHealth = GameConfiguration.baseHealth + npc.getLevel() * 10;
        return npc.getHealth() * 2 <= maximumHealth;
    }

    public static void determineRandom(LifeForm e)
    {
        AbstractKeyboardAction action;
        action = e.lookAroundForItems();
        //TODO - this is what leads to the bug
        /*if (action == null)
        {
            action = e.lookForExit();
        }*/
        if (action != null)
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} is trying to get", e.getId());
            }
            NPCAction ac = new NPCAction(action);
            e.doAction(ac);
        }
        else
        {
            e.doAction(calculateAction(e));
        }
    }

    public static void determinePatrol(LifeForm e)
    {
        if (GameConfiguration.debugNPC == true)
        {
            logger.debug("NPC {} map position: {}", e.getId(), e.getMapPosition());
            logger.debug("NPC {} original map position: {}", e.getId(), e.getOriginalMapPosition());
            logger.debug("NPC {} target position: {}", e.getId(), e.getTargetMapPosition());
            logger.debug("NPC {} original target position: {}", e.getId(), e.getOriginalTargetMapPosition());
        }
        if (!e.getQueuedActions().isEmpty())
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} action in queue: {}", e.getId(), e.getQueuedActions().peek());
            }
            e.doAction(new NPCAction(e.getQueuedActions().poll()));
        }
        else
        {
            if (!(e.getMapPosition().equals(e.getTargetMapPosition())))
            {
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("npc {} we have not reached the target", e.getId());
                }
                MoveAction action = new MoveAction();

                action.setGetWhere(new Point(e.getTargetMapPosition().x, e.getTargetMapPosition().y));
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("npc {} move towards target map position: {},{}", e.getId(), e.getTargetMapPosition().x, e.getTargetMapPosition().y);
                }
                e.doAction(new NPCAction(action));
                //e.moveTo(Game.getCurrent().getCurrentMap().mapTiles[e.getTargetMapPosition().x][e.getTargetMapPosition().y]);
            }
            //we have reached the target
            else
            {
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("npc {} we have reached the original position, switch to original map position: {}", e.getId(), e.getOriginalMapPosition());
                }
                //we have reached the original position, switch to original target
                if (e.getMapPosition().equals(e.getOriginalMapPosition()))
                {
                    e.setTargetMapPosition(e.getOriginalTargetMapPosition());
                }

                //we have reached the original target, switch to original position
                else
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("npc {} we have reached the original target, switch to original position", e.getId());
                    }
                    e.setTargetMapPosition(e.getOriginalMapPosition());
                }
            }
        }
    }

    public static void determineMove(LifeForm e)
    {
        if (!(e.getMapPosition().equals(e.getRunningAction().getGetWhere())))
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} move towards target map position: {}", e.getId(), e.getRunningAction().getGetWhere());
            }
            e.doAction(new NPCAction(e.getRunningAction()));
            //e.moveTo(Game.getCurrent().getCurrentMap().mapTiles[e.getTargetMapPosition().x][e.getTargetMapPosition().y]);
        }
        else
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("ncp {} has reached target", e.getId());
            }

            completeCurrentScheduleActivity(e);
        }
    }

    private static void completeCurrentScheduleActivity(LifeForm e)
    {
        Schedule schedule = e.getSchedule();
        if (schedule != null && !schedule.getActivities().isEmpty())
        {
            ScheduleActivity activity = schedule.getCurrentlyActiveActivity();
            if (activity != null && activity.isActive())
            {
                if (GameConfiguration.debugSchedule)
                {
                    logger.debug("npc {} completed current schedule activity", e.getId());
                }
                activity.setActive(false);
                schedule.moveToNextScheduleActivity();
            }
        }
        e.setRunningAction(null);
    }

    /**
     * this is the global method that is called in game in advance turn
     * to determine NPC behaviour generally
     *
     * @param e - the life form in question
     */
    public static void determineAction(LifeForm e)
    {
        if (NPCUtils.isActive(e) == false)
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} is not active, because it is: {}", e, e.getState());
            }
            return;
        }
        if (!e.isHostile())
        {
            DayNight time = MapUtils.calculateDayOrNight();
            if (time == DayNight.DAY || time == DayNight.NIGHT)
            {
                NPCAction lightAction = findLightAction(e, time == DayNight.NIGHT);
                if (lightAction != null)
                {
                    e.doAction(lightAction);
                    return;
                }
            }
            NPCAction doorAction = findDoorClosingAction(e);
            if (doorAction != null)
            {
                e.doAction(doorAction);
                return;
            }
        }
        if (e.isHostile())
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} is hostile", e.getId());
            }
            AIBehaviour.determineCombat(e);
        }
        else if (e.isPatrolling())
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} is patrolling", e.getId());
            }
            AIBehaviour.determinePatrol(e);
        }
        else if (e.getRunningAction() != null)
        {
            if (e.getRunningAction().getType().equals(KeyboardActionType.MOVE))
            {
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("npc {} has a running action and it is move", e.getId());
                }
                AIBehaviour.determineMove(e);
            }
        }
        else if (!e.getQueuedActions().isEmpty())
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {}, action in queue: {}", e.getId(), e.getQueuedActions().peek());
            }
            e.doAction(new NPCAction(e.getQueuedActions().poll()));
        }
        //TODO this is already too naive
        //if i only check for schedule existing, npc will never to anything else
        //i need to determine here whether there is a schedule activity that needs to be run
        //now instead of doing that within the call
        else if ((e.getSchedule() != null) && e.getSchedule().isActive() && (e.getSchedule().getCurrentlyActiveActivity() != null))
        {
            if (GameConfiguration.debugSchedule == true)
            {
                logger.debug("npc {} has a schedule", e.getId());
            }
            AIBehaviour.runSchedule(e);
        }
        else
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("NPC {} is random", e.getId());
            }
            AIBehaviour.determineRandom(e);
        }
    }

    private static void runSchedule(LifeForm e)
    {
        if (e.getSchedule() != null)
        {
            if (GameConfiguration.debugSchedule == true)
            {
                logger.debug("npc  {} has schedule", e.getId());
            }
            //easy for now
            if (e.getSchedule().isActive() == true)
            {
                if (GameConfiguration.debugSchedule == true)
                {
                    logger.debug("npc {} schedule is active", e.getId());
                }
                if (e.getSchedule().getActivities() != null)
                {
                    if (GameConfiguration.debugSchedule == true)
                    {
                        logger.debug("npc {} schedule has activities", e.getId());
                    }

                    ScheduleActivity activity = e.getSchedule().getCurrentlyActiveActivity();
                    if (activity == null)
                    {
                        return;
                    }

                    GameTime startTime = activity.getStartTime();
                    if (GameConfiguration.debugSchedule == true)
                    {
                        logger.debug("npc {} game time: {}", e.getId(), Game.getCurrent().getGameTime());
                        logger.debug("npc {} activity start time: {}", e.getId(), startTime);
                    }
                    if (Schedule.hasReachedTime(Game.getCurrent().getGameTime(), startTime))
                    {
                        if (!activity.isActive())
                        {
                            activity.setActive(true);
                        }
                        if (GameConfiguration.debugSchedule == true)
                        {
                            logger.debug("npc {} activating activity: {}", e.getId(), activity);
                        }
                        if (activity.getAction() != null)
                        {
                            AbstractKeyboardAction action = activity.getAction();
                            if (action.getType() == KeyboardActionType.MOVE)
                            {
                                e.setRunningAction(action);
                            }
                            e.doAction(new NPCAction(action));
                            if (action.getType() != KeyboardActionType.MOVE)
                            {
                                completeCurrentScheduleActivity(e);
                            }
                        }
                    }

                }
            }
        }
    }

    /**
     * this is the pseudo AI which calculates actions done by NPCs.
     * There probably needs to be a difference between hostile and friendly NPCs meaning
     * that there will need to be a separate class for
     * that instead of having this in a Utils class.
     *
     * @param e the abstract entity, npc probably
     * @return an action that is done once the npc is doing action
     */
    public static NPCAction calculateAction(LifeForm e)
    {
        DayNight time = MapUtils.calculateDayOrNight();

        if (time == DayNight.DAY || time == DayNight.NIGHT)
        {
            boolean desiredBurning = time == DayNight.NIGHT;
            NPCAction lightAction = findLightAction(e, desiredBurning);
            if (lightAction != null)
            {
                return lightAction;
            }
        }

        return e.isStatic() ? new NPCAction(new SpaceAction()) : wanderAround(e, -1);
    }

    /**
     * Finds an action to close a reachable open door within three tiles,
     * using the same diagonal distance as adjacent interactions.
     */
    public static NPCAction findDoorClosingAction(LifeForm e)
    {
        Point start = e.getMapPosition();
        DoorRoute best = null;
        for (int dy = -3; dy <= 3; dy++)
        {
            for (int dx = -3; dx <= 3; dx++)
            {
                MapTile door = MapUtils.getMapTileByCoordinates(start.x + dx, start.y + dy);
                if (door == null || door.getType() == null || !door.isOpen() || door.isBlocked() || door.getLifeForm() != null)
                {
                    continue;
                }
                Point target = new Point(start.x + dx, start.y + dy);
                if (target.equals(start))
                {
                    continue;
                }
                if (MapUtils.isAdjacent(start, target))
                {
                    CloseDoorAction close = new CloseDoorAction();
                    close.setGetWhere(target);
                    return new NPCAction(close);
                }
                if (!e.isStatic())
                {
                    DoorRoute route = routeToDoor(start, target);
                    if (route != null && (best == null || route.steps() < best.steps()))
                    {
                        best = route;
                    }
                }
            }
        }
        return best == null ? null : best.action();
    }

    private static DoorRoute routeToDoor(Point start, Point target)
    {
        Queue<Point> queue = new ArrayDeque<>();
        Map<Point, KeyboardActionType> firstSteps = new HashMap<>();
        Map<Point, Integer> distances = new HashMap<>();
        queue.add(new Point(start));
        distances.put(new Point(start), 0);
        int[][] offsets = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        KeyboardActionType[] directions = {
                KeyboardActionType.NORTH, KeyboardActionType.EAST,
                KeyboardActionType.SOUTH, KeyboardActionType.WEST
        };
        while (!queue.isEmpty())
        {
            Point position = queue.remove();
            int distance = distances.get(position);
            if (distance > 0 && MapUtils.isAdjacent(position, target))
            {
                return new DoorRoute(new NPCAction(ActionFactory.createAction(firstSteps.get(position))), distance);
            }
            for (int i = 0; i < offsets.length; i++)
            {
                Point next = new Point(position.x + offsets[i][0], position.y + offsets[i][1]);
                if (Math.abs(next.x - target.x) > 3 || Math.abs(next.y - target.y) > 3
                        || distances.containsKey(next))
                {
                    continue;
                }
                MapTile tile = MapUtils.getMapTileByCoordinates(next.x, next.y);
                if (tile != null && !tile.isBlocked() && tile.getLifeForm() == null
                        && (tile.getType() == null || !tile.isOpen()))
                {
                    distances.put(next, distance + 1);
                    firstSteps.put(next, distance == 0 ? directions[i] : firstSteps.get(position));
                    queue.add(next);
                }
            }
        }
        return null;
    }

    private static NPCAction findLightAction(LifeForm e, boolean desiredBurning)
    {
        Point start = new Point(e.getMapPosition());
        Set<Point> targets = new HashSet<>();

        // Preserve the existing 17-tile search radius.
        for (int dx = -17; dx <= 17; dx++)
        {
            for (int dy = -17; dy <= 17; dy++)
            {
                MapTile tile = MapUtils.getMapTileByCoordinates(start.x + dx, start.y + dy);
                if (tile != null && tile.getFurniture() != null
                        && tile.getFurniture().isLightSource()
                        && tile.getFurniture().isBurning() != desiredBurning)
                {
                    targets.add(new Point(tile.x, tile.y));
                }
            }
        }

        if (targets.isEmpty())
        {
            return null;
        }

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

            // Looking is allowed from any adjacent tile, including diagonals.
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    Point target = new Point(position.x + dx, position.y + dy);
                    if (targets.contains(target))
                    {
                        if (position.equals(start))
                        {
                            LookAction action = new LookAction();
                            action.setGetWhere(target);
                            return new NPCAction(action);
                        }

                        return new NPCAction(ActionFactory.createAction(firstSteps.get(position)));
                    }
                }
            }

            if (e.isStatic())
            {
                continue;
            }

            for (int i = 0; i < offsets.length; i++)
            {
                Point next = new Point(
                        position.x + offsets[i][0], position.y + offsets[i][1]);
                MapTile tile = MapUtils.getMapTileByCoordinates(next.x, next.y);

                if (tile != null && !tile.isBlocked() && visited.add(next))
                {
                    firstSteps.put(next, position.equals(start)
                            ? directions[i] : firstSteps.get(position));
                    queue.add(next);
                }
            }
        }

        return null;
    }

    /**
     * @param e AbstractEntity - the npc
     * @return PlayerAction which direction the NPC will move to
     * only move 2 squares in any direction
     */
    public static NPCAction wanderAround(LifeForm e, int i)
    {
        if (GameConfiguration.debugNPC == true)
        {
            logger.debug("npc: {} is wanderer, move {}", e, i);
        }
        final Range<Integer> range = Range.of(-1, 3);

        if (range.contains(i))
        {
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("npc {} current map position: {}", e.getId(), e.getMapPosition());
                logger.debug("npc {} original map position {}", e.getId(), e.getOriginalMapPosition());
            }
            if (e.getOriginalMapPosition() == null)
            {
                e.setOriginalMapPosition(new Point(e.getMapPosition()));
            }

            final Range<Integer> rangeX = Range.of(e.getOriginalMapPosition().x - 2, e.getOriginalMapPosition().x + 2);
            final Range<Integer> rangeY = Range.of(e.getOriginalMapPosition().y - 2, e.getOriginalMapPosition().y + 2);

            if (i == -1)
            {
                Random rand = new Random();
                i = rand.nextInt(4);
            }

            switch (i)
            {
                // north
                case 0:
                    if (rangeY.contains(e.getMapPosition().y - 1))
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} wander north", e.getId());
                        }
                        return new NPCAction(new NorthAction());
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} at border of box {}, map position: {}", e.getId(), "north", e.getMapPosition());
                            logger.debug("npc {} wander south", e.getId());
                        }
                        return new NPCAction(new SouthAction());
                    }
                    // east
                case 1:
                    if (rangeX.contains(e.getMapPosition().x + 1))
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} wander east", e.getId());
                        }
                        return new NPCAction(new EastAction());
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} at border of box {}, map position: {}", e.getId(), "east", e.getMapPosition());
                            logger.debug("npc {} wander west", e.getId());
                        }
                        return new NPCAction(new WestAction());
                    }
                    // south
                case 2:
                    if (rangeY.contains(e.getMapPosition().y + 1))
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} wander south", e.getId());
                        }
                        return new NPCAction(new SouthAction());
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} at border of box {}, map position: {}", e.getId(), "south", e.getMapPosition());
                            logger.debug("npc {} wander north", e.getId());
                        }
                        return new NPCAction(new NorthAction());
                    }
                    // west
                case 3:
                    if (rangeX.contains(e.getMapPosition().x - 1))
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} wander west", e.getId());
                        }
                        return new NPCAction(new WestAction());
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("npc {} at border of box {}, map position: {}", e.getId(), "west", e.getMapPosition());
                            logger.debug("npc {} wander east", e.getId());
                        }
                        return new NPCAction(new EastAction());
                    }
                default:
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("npc {} spaces out", e.getId());
                    }
                    return new NPCAction(new SpaceAction());
            }
        }
        else
        {
            logger.error("issue in calling wanderer!");
            Game.getCurrent().stopGame();
        }
        return null;
    }

    private record DoorRoute(NPCAction action, int steps)
    {
    }

}
