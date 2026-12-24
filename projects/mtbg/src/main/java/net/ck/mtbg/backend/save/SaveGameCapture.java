package net.ck.mtbg.backend.save;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.Inventory;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.AbstractEntity;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.state.GameStateMachine;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.items.*;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;

import java.awt.*;
import java.time.Instant;
import java.util.*;
import java.util.List;

import static net.ck.mtbg.backend.save.SaveGame.*;

/**
 * Captures loaded world state without invoking constructors or mutating live entities.
 * Call at a turn boundary; independent world simulation must be paused by the caller.
 */
public final class SaveGameCapture
{
    private final IdentityHashMap<net.ck.mtbg.map.Map, String> mapIds = new IdentityHashMap<>();
    private final IdentityHashMap<LifeForm, String> entityIds = new IdentityHashMap<>();
    private final IdentityHashMap<LifeForm, String> entityMaps = new IdentityHashMap<>();
    private final List<LifeForm> entities = new ArrayList<>();
    private final IdentityHashMap<AbstractItem, String> itemIds = new IdentityHashMap<>();
    private final Set<AbstractItem> visitingItems = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<ItemSaveData> items = new ArrayList<>();

    private SaveGameCapture()
    {
    }

    public static SaveGame capture(Game game, String contentVersion, String description)
    {
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(contentVersion, "contentVersion");
        Objects.requireNonNull(description, "description");
        synchronized (game)
        {
            if (TimerManager.isInputBlocked() || TimerManager.isPlayerMovementInProgress())
            {
                throw new IllegalStateException("Cannot capture unfinished movement or animation");
            }
            return new SaveGameCapture().captureWorld(game, contentVersion, description);
        }
    }

    private static PositionData position(Point point)
    {
        return point == null ? null : new PositionData(point.x, point.y);
    }

    private static GameTimeData time(GameTime time)
    {
        return time == null ? null : new GameTimeData(time.getCurrentYear(), time.getCurrentMonth(),
                time.getCurrentDay(), time.getCurrentHour(), time.getCurrentMinute());
    }

    private SaveGame captureWorld(Game game, String contentVersion, String description)
    {
        Objects.requireNonNull(game.getCurrentPlayer(), "currentPlayer");
        List<net.ck.mtbg.map.Map> maps = new ArrayList<>();
        for (net.ck.mtbg.map.Map map : game.getMaps())
        {
            collectMap(map, maps);
        }
        collectMap(Objects.requireNonNull(game.getCurrentMap(), "currentMap"), maps);
        for (net.ck.mtbg.map.Map map : maps)
        {
            if (map.getActiveMissile() != null)
            {
                throw new IllegalStateException("Cannot capture an active missile");
            }
            for (LifeForm entity : map.getLifeForms())
            {
                collectEntity(entity, mapIds.get(map));
            }
            for (MapTile[] row : map.mapTiles)
            {
                for (MapTile tile : row)
                {
                    if (tile != null && tile.getLifeForm() != null)
                    {
                        collectEntity(tile.getLifeForm(), mapIds.get(map));
                    }
                }
            }
        }
        collectEntity(game.getCurrentPlayer(), mapIds.get(game.getCurrentMap()));
        if (!game.getCurrentPlayer().getQueuedActions().isEmpty())
        {
            throw new IllegalStateException("Player queued actions cannot yet be represented in the save schema");
        }
        List<CharacterSaveData> characters = entities.stream().map(this::character).toList();
        List<MapSaveData> mapData = maps.stream().map(this::map).toList();
        return new SaveGame(CURRENT_SCHEMA_VERSION, contentVersion, Instant.now(), description,
                new TurnStateData(game.getTurnNumber(), GameStateMachine.getCurrent().getCurrentState(),
                        game.isPlayerMovedTwice()), time(game.getGameTime()), mapIds.get(game.getCurrentMap()),
                entityIds.get(game.getCurrentPlayer()), characters, items, mapData,
                new ProgressionSaveData(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of(), List.of()));
    }

    private void collectMap(net.ck.mtbg.map.Map map, List<net.ck.mtbg.map.Map> maps)
    {
        Objects.requireNonNull(map, "map");
        if (mapIds.containsKey(map))
        {
            return;
        }
        String name = Objects.requireNonNull(map.getName(), "map name");
        if (name.isBlank() || mapIds.containsValue(name))
        {
            throw new IllegalStateException("Map names must be nonempty and unique: " + name);
        }
        mapIds.put(map, name);
        maps.add(map);
        if (map.getChildMaps() != null)
        {
            for (net.ck.mtbg.map.Map child : map.getChildMaps())
            {
                collectMap(child, maps);
            }
        }
    }

    private void collectEntity(LifeForm entity, String mapId)
    {
        if (!(entity instanceof AbstractEntity))
        {
            throw new IllegalStateException("Unsupported map entity: " + entity.getClass().getName());
        }
        if (entityIds.containsKey(entity))
        {
            if (!entityMaps.get(entity).equals(mapId))
            {
                throw new IllegalStateException("Entity appears on multiple maps");
            }
            return;
        }
        entityIds.put(entity, "entity-" + (entities.size() + 1));
        entityMaps.put(entity, mapId);
        entities.add(entity);
    }

    private CharacterSaveData character(LifeForm lifeForm)
    {
        AbstractEntity entity = (AbstractEntity) lifeForm;
        Map<AttributeTypes, Integer> attributes = new EnumMap<>(AttributeTypes.class);
        for (AttributeTypes type : AttributeTypes.values())
        {
            attributes.put(type, entity.getAttributes().get(type).getValue());
        }
        List<String> inventory = new ArrayList<>(inventory(entity.getInventory()));
        String weapon = item(entity.getWeapon());
        String shield = item(entity.getShield());
        Map<ArmorPositions, String> worn = new EnumMap<>(ArmorPositions.class);
        entity.getWearEquipment().forEach((slot, equipment) -> worn.put(slot, item(equipment)));
        for (String equipped : worn.values())
        {
            if (!inventory.contains(equipped))
            {
                inventory.add(equipped);
            }
        }
        if (weapon != null && !inventory.contains(weapon))
        {
            inventory.add(weapon);
        }
        if (shield != null && !inventory.contains(shield))
        {
            inventory.add(shield);
        }
        return new CharacterSaveData(entityIds.get(entity),
                (entity.isPlayer() ? "player:" : "npc:") + entity.getId(), entity.getType(), "",
                entityMaps.get(entity), position(Objects.requireNonNull(entity.getMapPosition(), "entity position")),
                attributes, entity.getLevel(), 0, 0, entity.getHealth(), entity.getMaxHealth(), 0, entity.getState(),
                entity.getSkills().stream().map(skill -> new SkillProgressData(skill.getId(), 1)).toList(),
                entity.getSpells().stream().map(spell -> spell.getId()).toList(), inventory,
                new EquipmentData(weapon, shield, worn), List.of(), entity.isLightSource(),
                entity.getLightRange(), entity instanceof NPC npc ? behaviour(npc) : null,
                entity.getArmorClass(), entity instanceof NPC npc && npc.getMobasks() != null
                ? npc.getMobasks() : Map.of());
    }

    private NpcBehaviourData behaviour(NPC npc)
    {
        String victim = npc.getVictim() == null ? null : entityIds.get(npc.getVictim());
        if (npc.getVictim() != null && victim == null)
        {
            throw new IllegalStateException("NPC victim is outside the captured world");
        }
        Schedule schedule = npc.getSchedule();
        ScheduleData scheduleData = schedule == null ? null : new ScheduleData(
                schedule.isActive(), schedule.getCurrentScheduleActivityIndex(),
                schedule.getActivities().stream().map(activity -> new ScheduleActivityData(
                        time(activity.getStartTime()), activity.getScheduleActivityString(),
                        activity.isActive(), action(activity.getAction()))).toList());
        return new NpcBehaviourData(npc.isStatic(), npc.isHostile(), npc.isPatrolling(), victim,
                position(npc.getOriginalMapPosition()), position(npc.getOriginalTargetMapPosition()),
                position(npc.getTargetMapPosition()), scheduleData, action(npc.getRunningAction()),
                npc.getQueuedActions().getActionList().stream().map(this::action).toList());
    }

    private ActionIntentData action(AbstractKeyboardAction action)
    {
        return action == null ? null : new ActionIntentData(action.getType(), position(action.getGetWhere()),
                item(action.getAffectedItem()), action.getCurrentSpell() == null ? null : action.getCurrentSpell().getId());
    }

    private MapSaveData map(net.ck.mtbg.map.Map map)
    {
        List<PositionData> discovered = new ArrayList<>();
        List<TileChangeData> tiles = new ArrayList<>();
        for (int x = 0; x < map.mapTiles.length; x++)
        {
            for (int y = 0; y < map.mapTiles[x].length; y++)
            {
                MapTile tile = map.mapTiles[x][y];
                if (tile == null)
                {
                    continue;
                }
                PositionData position = new PositionData(x, y);
                if (tile.isDiscovered())
                {
                    discovered.add(position);
                }
                ExitData exit = tile.getTargetMap() == null && tile.getTargetCoordinates() == null
                        && tile.getMessage() == null ? null
                        : new ExitData(tile.getTargetMap(), position(tile.getTargetCoordinates()), null,
                        tile.getMessage() == null ? null : new MessageData(tile.getMessage().getDescription(),
                                tile.getMessage().isRepeat(), tile.getMessage().getMessageType()));
                tiles.add(new TileChangeData(position, tile.getType(),
                        tile.getLifeForm() == null && tile.getFurniture() == null && tile.isBlocked(),
                        tile.getLock(), item(tile.getFurniture()), inventory(tile.getInventory()), exit, Map.of()));
            }
        }
        WeatherData weather = map.getWeather() == null ? null
                : new WeatherData(map.getWeather().getType() == null ? null : map.getWeather().getType().name(), null, 0);
        return new MapSaveData(mapIds.get(map), weather, discovered, tiles, map.getSpawnCounter());
    }

    private List<String> inventory(Inventory inventory)
    {
        return inventory == null ? List.of() : inventory.getInventory().stream().map(this::item).toList();
    }

    private String item(AbstractItem item)
    {
        if (item == null)
        {
            return null;
        }
        if (visitingItems.contains(item))
        {
            throw new IllegalStateException("Cyclic item container");
        }
        if (itemIds.containsKey(item))
        {
            return itemIds.get(item);
        }
        ItemKind kind;
        if (item instanceof Weapon)
        {
            kind = ItemKind.WEAPON;
        }
        else if (item instanceof Armor)
        {
            kind = ItemKind.ARMOR;
        }
        else if (item instanceof Utility)
        {
            kind = ItemKind.UTILITY;
        }
        else if (item instanceof FurnitureItem)
        {
            kind = ItemKind.FURNITURE;
        }
        else
        {
            throw new IllegalStateException("Unsupported item type: " + item.getClass().getName());
        }
        String id = "item-" + (itemIds.size() + 1);
        itemIds.put(item, id);
        visitingItems.add(item);
        List<String> contents = item instanceof Utility utility ? inventory(utility.getInventory()) : List.of();
        Map<String, Boolean> flags = new HashMap<>();
        flags.put("container", item.isContainer());
        Map<String, Long> numbers = new HashMap<>();
        Map<String, String> text = new HashMap<>();
        if (item.getName() != null)
        {
            text.put("name", item.getName());
        }
        if (item.getImage() != null)
        {
            text.put("image", item.getImage());
        }
        text.put("value", Double.toString(item.getValue()));
        text.put("weight", Double.toString(item.getWeight()));
        if (item.getAdditionalEffects() != null)
        {
            text.put("effects", String.join(",", item.getAdditionalEffects().stream().map(Enum::name).toList()));
        }
        if (item instanceof Utility utility && utility.getCapacity() != null)
        {
            text.put("capacity", Double.toString(utility.getCapacity()));
        }
        if (item instanceof FurnitureItem furniture)
        {
            flags.put("burning", furniture.isBurning());
            flags.put("lightSource", furniture.isLightSource());
            flags.put("openable", furniture.isOpenable());
            numbers.put("lightRange", (long) furniture.getLightRange());
        }
        items.add(new ItemSaveData(id, kind.name().toLowerCase(Locale.ROOT) + ":" + item.getId(),
                kind, new ItemStateData(flags, numbers, text), contents));
        visitingItems.remove(item);
        return id;
    }
}
