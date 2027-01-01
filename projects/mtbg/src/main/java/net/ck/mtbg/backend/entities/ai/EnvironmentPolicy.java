package net.ck.mtbg.backend.entities.ai;

import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.util.communication.keyboard.framework.ActionFactory;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.weather.DayNight;
import org.apache.commons.lang3.Range;

import java.awt.*;
import java.util.*;
import java.util.Queue;

public final class EnvironmentPolicy
{
    private EnvironmentPolicy()
    {
    }

    public static void determineRandom(LifeForm entity)
    {
        AbstractKeyboardAction action = entity.lookAroundForItems();
        if (action != null)
        {
            entity.doAction(new NPCAction(action));
        }
        else
        {
            entity.doAction(calculateAction(entity));
        }
    }

    public static NPCAction calculateAction(LifeForm entity)
    {
        DayNight time = MapUtils.calculateDayOrNight();
        if (time == DayNight.DAY || time == DayNight.NIGHT)
        {
            NPCAction lightAction = findLightAction(entity, time == DayNight.NIGHT);
            if (lightAction != null)
            {
                return lightAction;
            }
        }
        return entity.isStatic() ? new NPCAction(new SpaceAction()) : wander(entity, -1);
    }

    public static NPCAction findDoorClosingAction(LifeForm entity)
    {
        Point start = entity.getMapPosition();
        DoorRoute best = null;
        for (int dy = -3; dy <= 3; dy++)
        {
            for (int dx = -3; dx <= 3; dx++)
            {
                MapTile door = MapUtils.getMapTileByCoordinates(start.x + dx, start.y + dy);
                if (door == null || door.getType() == null || !door.isOpen()
                        || door.isBlocked() || door.getLifeForm() != null)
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
                if (!entity.isStatic())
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

    public static NPCAction findLightAction(LifeForm entity, boolean desiredBurning)
    {
        Point start = new Point(entity.getMapPosition());
        Set<Point> targets = new HashSet<>();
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
            if (entity.isStatic())
            {
                continue;
            }
            for (int i = 0; i < offsets.length; i++)
            {
                Point next = new Point(position.x + offsets[i][0], position.y + offsets[i][1]);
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

    public static NPCAction wander(LifeForm entity, int direction)
    {
        final Range<Integer> range = Range.of(-1, 3);
        if (!range.contains(direction))
        {
            return new NPCAction(new SpaceAction());
        }
        if (entity.getOriginalMapPosition() == null)
        {
            entity.setOriginalMapPosition(new Point(entity.getMapPosition()));
        }
        Range<Integer> rangeX = Range.of(entity.getOriginalMapPosition().x - 2,
                entity.getOriginalMapPosition().x + 2);
        Range<Integer> rangeY = Range.of(entity.getOriginalMapPosition().y - 2,
                entity.getOriginalMapPosition().y + 2);
        if (direction == -1)
        {
            direction = new Random().nextInt(4);
        }
        return switch (direction)
        {
            case 0 -> rangeY.contains(entity.getMapPosition().y - 1)
                    ? new NPCAction(new NorthAction()) : new NPCAction(new SouthAction());
            case 1 -> rangeX.contains(entity.getMapPosition().x + 1)
                    ? new NPCAction(new EastAction()) : new NPCAction(new WestAction());
            case 2 -> rangeY.contains(entity.getMapPosition().y + 1)
                    ? new NPCAction(new SouthAction()) : new NPCAction(new NorthAction());
            case 3 -> rangeX.contains(entity.getMapPosition().x - 1)
                    ? new NPCAction(new WestAction()) : new NPCAction(new EastAction());
            default -> new NPCAction(new SpaceAction());
        };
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

    private record DoorRoute(NPCAction action, int steps)
    {
    }
}
