package net.ck.mtbg.backend.save;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.entities.AbstractEntity;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.entities.entities.Player;
import net.ck.mtbg.backend.game.Turn;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.state.*;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.items.*;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.Message;
import net.ck.mtbg.util.communication.keyboard.framework.ActionFactory;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;
import net.ck.mtbg.weather.Weather;
import net.ck.mtbg.weather.WeatherTypes;
import org.greenrobot.eventbus.EventBus;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.List;

import static net.ck.mtbg.backend.save.SaveGame.*;

/**
 * Atomic saving and detached restoration against already loaded, compatible base maps.
 */
public final class SaveGameService
{
    public static final String CONTENT_VERSION = "mtbg-1";
    public static final Path DEFAULT_PATH = Path.of("savegame.json");

    private SaveGameService()
    {
    }

    public static void save(Game game, Path path, String contentVersion, String description) throws IOException
    {
        SaveGame snapshot;
        synchronized (game)
        {
            requireIdle(game);
            snapshot = SaveGameCapture.capture(game, contentVersion, description);
            validateRestoration(game, snapshot);
        }
        Path target = path.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), ".mtbg-save-", ".tmp");
        try
        {
            SaveGameJsonIO.writeToFile(snapshot, temporary);
            try (var channel = java.nio.channels.FileChannel.open(temporary, StandardOpenOption.WRITE))
            {
                channel.force(true);
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    public static void load(Game game, Path path, String contentVersion) throws IOException
    {
        SaveGame save = SaveGameJsonIO.readFromFile(path);
        if (!save.contentVersion().equals(contentVersion))
        {
            throw new IOException("Incompatible save content version: " + save.contentVersion());
        }
        synchronized (game)
        {
            requireIdle(game);
            Restored restored = validateRestoration(game, save);
            // New NPCs have not been registered or attached to live maps during validation.
            Map<String, net.ck.mtbg.map.Map> oldMaps = new HashMap<>();
            game.getMaps().forEach(map -> collectTemplates(map, oldMaps));
            collectTemplates(game.getCurrentMap(), oldMaps);
            Set<net.ck.mtbg.backend.entities.entities.LifeForm> oldEntities =
                    Collections.newSetFromMap(new IdentityHashMap<>());
            for (net.ck.mtbg.map.Map map : oldMaps.values())
            {
                oldEntities.addAll(map.getLifeForms());
                for (MapTile[] row : map.mapTiles)
                {
                    for (MapTile tile : row)
                    {
                        if (tile != null && tile.getLifeForm() != null)
                        {
                            oldEntities.add(tile.getLifeForm());
                        }
                    }
                }
            }
            oldEntities.forEach(entity ->
            {
                if (EventBus.getDefault().isRegistered(entity))
                {
                    EventBus.getDefault().unregister(entity);
                }
            });
            game.setMaps(new ArrayList<>(restored.maps.values()));
            game.setCurrentMap(restored.maps.get(save.currentMapId()));
            game.setCurrentPlayer(restored.player);
            game.setGameTime(restored.time);
            game.setTurnNumber(save.turn().turnNumber());
            game.setPlayerMovedTwice(save.turn().playerMovedTwice());
            Turn turn = new Turn(save.turn().turnNumber());
            turn.setGameState(save.turn().gameState());
            game.setCurrentTurn(turn);
            game.setTurns(new ArrayList<>(List.of(turn)));
            game.setNextTurn(false);
            game.setNpcAction(false);
            game.setPlayerAction(null);
            game.setPlayerMapPositionAtTurnStart(new Point(restored.player.getMapPosition()));
            GameStateMachine.getCurrent().setCurrentState(save.turn().gameState());
            for (AbstractEntity entity : restored.entities.values())
            {
                if (entity instanceof NPC)
                {
                    EventBus.getDefault().register(entity);
                }
            }
        }
    }

    private static void requireIdle(Game game)
    {
        if (game.isNextTurn() || TimerManager.isInputBlocked() || TimerManager.isPlayerMovementInProgress())
        {
            throw new IllegalStateException("Save/load requires a completed turn and no active animation or movement");
        }
    }

    private static Restored validateRestoration(Game game, SaveGame save) throws IOException
    {
        try
        {
            return restore(game, save);
        }
        catch (IllegalArgumentException | NullPointerException | ArithmeticException ex)
        {
            throw new IOException("Invalid save game: " + ex.getMessage(), ex);
        }
    }

    private static Restored restore(Game game, SaveGame save)
    {
        require(save.turn().turnNumber() >= 0 && save.turn().gameState() != null, "Invalid turn state");
        require(empty(save.progression()), "Progression systems are not implemented by this engine");
        Map<String, net.ck.mtbg.map.Map> templates = new HashMap<>();
        for (net.ck.mtbg.map.Map map : game.getMaps())
        {
            collectTemplates(map, templates);
        }
        collectTemplates(game.getCurrentMap(), templates);
        LinkedHashMap<String, net.ck.mtbg.map.Map> maps = new LinkedHashMap<>();
        for (MapSaveData data : save.maps())
        {
            net.ck.mtbg.map.Map template = templates.get(data.mapId());
            require(template != null, "Unknown base map: " + data.mapId());
            require(!maps.containsKey(data.mapId()), "Duplicate map: " + data.mapId());
            maps.put(data.mapId(), copyMap(template));
        }
        maps.forEach((id, map) ->
        {
            var children = templates.get(id).getChildMaps();
            if (children != null)
            {
                map.setChildMaps(new ArrayList<>(children.stream()
                        .map(child -> reference(maps, child.getName(), "child map")).toList()));
            }
        });
        require(maps.containsKey(save.currentMapId()), "Missing current map");
        Map<String, AbstractItem> items = new LinkedHashMap<>();
        for (ItemSaveData data : save.items())
        {
            require(!items.containsKey(data.instanceId()), "Duplicate item: " + data.instanceId());
            items.put(data.instanceId(), restoreItem(data));
        }
        Map<String, ItemSaveData> itemData = new HashMap<>();
        save.items().forEach(data -> itemData.put(data.instanceId(), data));
        Set<String> checkedContainers = new HashSet<>();
        for (ItemSaveData data : save.items())
        {
            checkContainer(data.instanceId(), itemData, new HashSet<>(), checkedContainers);
            AbstractItem item = items.get(data.instanceId());
            require(item instanceof Utility || data.containedItemIds().isEmpty(), "Non-container has contents");
            if (item instanceof Utility utility)
            {
                data.containedItemIds().forEach(id -> utility.getInventory().add(reference(items, id, "item")));
            }
        }
        for (MapSaveData data : save.maps())
        {
            net.ck.mtbg.map.Map map = maps.get(data.mapId());
            if (data.weather() != null)
            {
                require(data.weather().windDirection() == null && data.weather().remainingTurns() == 0,
                        "Unsupported weather state");
                Weather weather = new Weather(data.weather().type() == null
                        ? null : WeatherTypes.valueOf(data.weather().type()));
                map.setWeather(weather);
            }
            else
            {
                map.setWeather(null);
            }
            map.setSpawnCounter(data.spawnCounter());
            Set<PositionData> positions = new HashSet<>();
            for (TileChangeData change : data.tileChanges())
            {
                require(positions.add(change.position()), "Duplicate tile");
                require(change.scriptFlags().isEmpty(), "Unsupported tile script flags");
                MapTile tile = tile(map, change.position());
                tile.setType(Objects.requireNonNull(change.type(), "tile type"));
                tile.setBlocked(change.terrainBlocked());
                tile.setLock(change.lock());
                AbstractItem furniture = change.furnitureItemId() == null ? null
                        : reference(items, change.furnitureItemId(), "furniture");
                require(furniture == null || furniture instanceof FurnitureItem, "Invalid furniture reference");
                tile.setFurniture((FurnitureItem) furniture);
                tile.getInventory().getInventory().clear();
                change.inventoryItemIds().forEach(id -> tile.getInventory().add(reference(items, id, "item")));
                tile.setTargetMap(null);
                tile.setTargetCoordinates(null);
                tile.setMessage(null);
                if (change.exit() != null)
                {
                    ExitData exit = change.exit();
                    require(exit.messageId() == null, "Authored message IDs are not yet supported");
                    if (exit.targetMapId() != null)
                    {
                        tile(reference(maps, exit.targetMapId(), "exit map"), exit.target());
                    }
                    tile.setTargetMap(exit.targetMapId());
                    tile.setTargetCoordinates(point(exit.target()));
                    if (exit.message() != null)
                    {
                        Message message = new Message();
                        message.setDescription(exit.message().description());
                        message.setRepeat(exit.message().repeat());
                        message.setMessageType(exit.message().type());
                        tile.setMessage(message);
                    }
                }
            }
            long expectedTiles = Arrays.stream(map.mapTiles)
                    .flatMap(Arrays::stream).filter(Objects::nonNull).count();
            require(positions.size() == expectedTiles, "Incomplete map snapshot");
            for (PositionData position : data.discoveredTiles())
            {
                tile(map, position).setDiscovered(true);
            }
        }
        Map<String, AbstractEntity> entities = new LinkedHashMap<>();
        Player player = null;
        for (CharacterSaveData data : save.characters())
        {
            require(!entities.containsKey(data.entityId()), "Duplicate entity");
            require(data.experience() == 0 && data.trainingPoints() == 0 && data.mana() == 0
                    && data.effects().isEmpty(), "Unsupported character progression or status effects");
            require(data.name().isEmpty(), "Character names are not implemented");
            boolean isPlayer = data.entityId().equals(save.playerEntityId());
            require(isPlayer == (data.type() == net.ck.mtbg.backend.entities.entities.NPCType.PLAYER),
                    "Invalid player identity");
            int id = definitionId(data.definitionId(), isPlayer ? "player" : "npc");
            AbstractEntity entity = isPlayer ? Player.forRestoration(id) : NPC.forRestoration();
            if (isPlayer)
            {
                player = (Player) entity;
            }
            entity.setId(id);
            entity.setType(Objects.requireNonNull(data.type(), "character type"));
            entity.setMapPosition(point(Objects.requireNonNull(data.position())));
            require(data.level() > 0 && data.state() != null, "Invalid character level/state");
            entity.setLevel(data.level());
            require(data.maxHealth() > 0 && data.health() <= data.maxHealth(), "Invalid character health limits");
            entity.setMaxHealth(data.maxHealth());
            entity.setHealth(data.health());
            entity.setState(data.state());
            entity.setArmorClass(data.armorClass());
            for (var type : net.ck.mtbg.backend.entities.attributes.AttributeTypes.values())
            {
                Integer value = data.attributes().get(type);
                require(value != null && value >= 0, "Missing or invalid attribute");
                entity.getAttributes().get(type).setValue(value);
            }
            data.inventoryItemIds().forEach(item -> entity.getInventory().add(reference(items, item, "item")));
            EquipmentData equipment = Objects.requireNonNull(data.equipment(), "equipment");
            if (equipment.weaponItemId() != null)
            {
                AbstractItem weapon = reference(items, equipment.weaponItemId(), "weapon");
                require(weapon instanceof Weapon && data.inventoryItemIds().contains(equipment.weaponItemId()),
                        "Invalid weapon ownership");
                entity.setWeapon((Weapon) weapon);
                entity.getInventory().remove(weapon);
            }
            if (equipment.shieldItemId() != null)
            {
                AbstractItem shield = reference(items, equipment.shieldItemId(), "shield");
                require(data.inventoryItemIds().contains(equipment.shieldItemId()), "Invalid shield ownership");
                entity.setShield(shield);
                entity.getInventory().remove(shield);
            }
            equipment.wornItemIds().forEach((slot, itemId) ->
            {
                AbstractItem armor = reference(items, itemId, "armor");
                require(armor instanceof Armor && ((Armor) armor).getPosition() == slot
                        && data.inventoryItemIds().contains(itemId), "Invalid armor slot/ownership");
                entity.getWearEquipment().put(slot, armor);
                entity.getInventory().remove(armor);
            });
            for (SkillProgressData skill : data.skills())
            {
                require(skill.rank() == 1, "Skill ranks are not implemented");
                entity.getSkills().add(reference(SkillManager.getSkillList(), skill.skillDefinitionId(), "skill"));
            }
            data.spellDefinitionIds().forEach(spell ->
                    entity.getSpells().add(reference(SpellManager.getSpellList(), spell, "spell")));
            entity.setLightSource(data.lightSource());
            entity.setLightRange(data.lightRange());
            net.ck.mtbg.map.Map map = reference(maps, data.mapId(), "character map");
            MapTile tile = tile(map, data.position());
            require(tile.getLifeForm() == null, "Multiple characters on one tile");
            tile.setLifeForm(entity);
            tile.setBlocked(data.state() != net.ck.mtbg.backend.entities.entities.LifeFormState.DEAD);
            map.getLifeForms().add(entity);
            entities.put(data.entityId(), entity);
            if (entity instanceof NPC npc)
            {
                npc.setMobasks(new Hashtable<>(data.dialogue()));
            }
            else
            {
                require(data.dialogue().isEmpty() && data.behaviour() == null, "Invalid player NPC state");
            }
        }
        require(player != null, "Missing player");
        require(save.characters().stream().filter(data -> data.entityId().equals(save.playerEntityId()))
                .allMatch(data -> data.mapId().equals(save.currentMapId())), "Player is not on current map");
        for (CharacterSaveData data : save.characters())
        {
            if (entities.get(data.entityId()) instanceof NPC npc)
            {
                NpcBehaviourData behaviour = Objects.requireNonNull(data.behaviour(), "NPC behaviour");
                npc.setStatic(behaviour.staticNpc());
                npc.setHostile(behaviour.hostile());
                npc.setPatrolling(behaviour.patrolling());
                npc.setOriginalMapPosition(point(behaviour.originalPosition()));
                npc.setOriginalTargetMapPosition(point(behaviour.originalTargetPosition()));
                npc.setTargetMapPosition(point(behaviour.targetPosition()));
                if (behaviour.victimEntityId() != null)
                {
                    npc.setVictim(reference(entities, behaviour.victimEntityId(), "victim"));
                }
                npc.setRunningAction(action(behaviour.movementIntent(), items));
                behaviour.queuedActions().forEach(intent -> npc.getQueuedActions().addEntry(action(intent, items)));
                if (behaviour.schedule() != null)
                {
                    ScheduleData scheduleData = behaviour.schedule();
                    require(scheduleData.currentActivityIndex() >= 0
                            && (scheduleData.activities().isEmpty() ? scheduleData.currentActivityIndex() == 0
                            : scheduleData.currentActivityIndex() < scheduleData.activities().size()), "Invalid schedule index");
                    Schedule schedule = new Schedule(npc);
                    schedule.setActive(scheduleData.active());
                    schedule.setCurrentScheduleActivityIndex(scheduleData.currentActivityIndex());
                    for (ScheduleActivityData activityData : scheduleData.activities())
                    {
                        ScheduleActivity activity = new ScheduleActivity();
                        activity.setNpc(npc);
                        activity.setActive(activityData.active());
                        activity.setScheduleActivityString(activityData.description());
                        activity.setStartTime(activityData.startTime() == null ? null : time(activityData.startTime()));
                        activity.setAction(action(activityData.action(), items));
                        schedule.add(activity);
                    }
                    npc.setSchedule(schedule);
                }
            }
        }
        return new Restored(maps, entities, player, time(save.time()));
    }

    private static AbstractItem restoreItem(ItemSaveData data)
    {
        int id = definitionId(data.definitionId(), Objects.requireNonNull(data.kind()).name().toLowerCase(Locale.ROOT));
        AbstractItem item = switch (data.kind())
        {
            case WEAPON ->
            {
                Weapon prototype = reference(ItemManager.getWeaponList(), id, "weapon definition");
                Weapon weapon = new Weapon(prototype);
                weapon.setType(prototype.getType());
                yield weapon;
            }
            case ARMOR -> new Armor(reference(ItemManager.getArmorList(), id, "armor definition"));
            case UTILITY ->
            {
                Utility utility = new Utility(reference(ItemManager.getUtilityList(), id, "utility definition"));
                utility.setInventory(new net.ck.mtbg.backend.entities.Inventory());
                yield utility;
            }
            case FURNITURE -> new FurnitureItem(reference(ItemManager.getFurnitureList(), id, "furniture definition"));
        };
        ItemStateData state = Objects.requireNonNull(data.state());
        require(Set.of("name", "image", "value", "weight", "effects", "capacity")
                .containsAll(state.text().keySet()), "Unsupported item text properties");
        require(Set.of("container", "burning", "lightSource", "openable").containsAll(state.flags().keySet())
                && Set.of("lightRange").containsAll(state.numbers().keySet()), "Unsupported item properties");
        if (state.flags().containsKey("container"))
        {
            item.setContainer(state.flags().get("container"));
        }
        if (state.text().containsKey("name"))
        {
            item.setName(state.text().get("name"));
        }
        if (state.text().containsKey("image"))
        {
            item.setImage(state.text().get("image"));
        }
        if (state.text().containsKey("value"))
        {
            item.setValue(decimal(state.text().get("value")));
        }
        if (state.text().containsKey("weight"))
        {
            item.setWeight(decimal(state.text().get("weight")));
        }
        if (state.text().containsKey("effects"))
        {
            String effects = state.text().get("effects");
            item.setAdditionalEffects(new ArrayList<>(effects.isEmpty() ? List.of()
                    : Arrays.stream(effects.split(",")).map(Effects::valueOf).toList()));
        }
        if (state.text().containsKey("capacity"))
        {
            require(item instanceof Utility, "Capacity on non-utility item");
            ((Utility) item).setCapacity(decimal(state.text().get("capacity")));
        }
        if (item instanceof FurnitureItem furniture)
        {
            furniture.setBurning(state.flags().getOrDefault("burning", false));
            furniture.setLightSource(state.flags().getOrDefault("lightSource", false));
            furniture.setOpenable(state.flags().getOrDefault("openable", false));
            furniture.setLightRange(Math.toIntExact(state.numbers().getOrDefault("lightRange", 0L)));
        }
        return item;
    }

    private static double decimal(String value)
    {
        double number = Double.parseDouble(value);
        require(Double.isFinite(number), "Non-finite item property");
        return number;
    }

    private static AbstractKeyboardAction action(ActionIntentData data, Map<String, AbstractItem> items)
    {
        if (data == null)
        {
            return null;
        }
        AbstractKeyboardAction action = ActionFactory.createAction(Objects.requireNonNull(data.type()));
        require(action != null && action.getType() == data.type(), "Unsupported action: " + data.type());
        action.setGetWhere(point(data.target()));
        if (data.affectedItemId() != null)
        {
            action.setAffectedItem(reference(items, data.affectedItemId(), "action item"));
        }
        if (data.spellDefinitionId() != null)
        {
            action.setCurrentSpell(reference(SpellManager.getSpellList(), data.spellDefinitionId(), "action spell"));
        }
        return action;
    }

    private static void collectTemplates(net.ck.mtbg.map.Map map, Map<String, net.ck.mtbg.map.Map> templates)
    {
        if (templates.get(map.getName()) == map)
        {
            return;
        }
        require(!templates.containsKey(map.getName()), "Duplicate base map name");
        templates.put(map.getName(), map);
        if (map.getChildMaps() != null)
        {
            map.getChildMaps().forEach(child -> collectTemplates(child, templates));
        }
    }

    private static net.ck.mtbg.map.Map copyMap(net.ck.mtbg.map.Map source)
    {
        net.ck.mtbg.map.Map map = new net.ck.mtbg.map.Map();
        map.setName(source.getName());
        map.setSize(new Point(source.getSize()));
        map.setWrapping(source.isWrapping());
        map.setParentMap(source.getParentMap());
        map.setTargetCoordinates(source.getTargetCoordinates() == null ? null : new Point(source.getTargetCoordinates()));
        map.setGameState(source.getGameState());
        map.setMinutesPerTurn(source.getMinutesPerTurn());
        map.setVisibilityRange(source.getVisibilityRange());
        map.setWeatherSystem(source.isWeatherSystem());
        map.setSyncedWeatherSystem(source.isSyncedWeatherSystem());
        map.setWeatherRandomness(source.getWeatherRandomness());
        map.setFixedWeather(source.getFixedWeather());
        map.setSpawnMobs(source.isSpawnMobs());
        map.setSpawnProbabilityThreshold(source.getSpawnProbabilityThreshold());
        map.setSpawnCounterThreshold(source.getSpawnCounterThreshold());
        map.mapTiles = new MapTile[source.mapTiles.length][];
        for (int x = 0; x < source.mapTiles.length; x++)
        {
            map.mapTiles[x] = new MapTile[source.mapTiles[x].length];
            for (int y = 0; y < source.mapTiles[x].length; y++)
            {
                MapTile old = source.mapTiles[x][y];
                if (old == null)
                {
                    continue;
                }
                MapTile tile = new MapTile(x, y);
                tile.setMapPosition(new Point(x, y));
                tile.setId(old.getId());
                tile.setType(old.getType());
                tile.setTargetID(old.getTargetID());
                tile.setBlocked(false);
                map.mapTiles[x][y] = tile;
            }
        }
        return map;
    }

    private static void checkContainer(String id, Map<String, ItemSaveData> items, Set<String> visiting, Set<String> done)
    {
        if (done.contains(id))
        {
            return;
        }
        require(visiting.add(id), "Cyclic container");
        for (String child : reference(items, id, "container").containedItemIds())
        {
            checkContainer(child, items, visiting, done);
        }
        visiting.remove(id);
        done.add(id);
    }

    private static GameTime time(GameTimeData data)
    {
        require(data.month() >= 1 && data.month() <= 12 && data.day() >= 1 && data.day() <= 30
                && data.hour() >= 0 && data.hour() < 24 && data.minute() >= 0 && data.minute() < 60, "Invalid game time");
        GameTime time = new GameTime();
        time.setCurrentYear(data.year());
        time.setCurrentMonth(data.month());
        time.setCurrentDay(data.day());
        time.setCurrentHour(data.hour());
        time.setCurrentMinute(data.minute());
        time.setOldYear(data.year());
        time.setOldMonth(data.month());
        time.setOldDay(data.day());
        time.setOldHour(data.hour());
        time.setOldMinute(data.minute());
        return time;
    }

    private static MapTile tile(net.ck.mtbg.map.Map map, PositionData position)
    {
        require(position != null && position.x() >= 0 && position.x() < map.mapTiles.length
                && position.y() >= 0 && position.y() < map.mapTiles[position.x()].length
                && map.mapTiles[position.x()][position.y()] != null, "Invalid map position");
        return map.mapTiles[position.x()][position.y()];
    }

    private static Point point(PositionData data)
    {
        return data == null ? null : new Point(data.x(), data.y());
    }

    private static int definitionId(String id, String kind)
    {
        require(id.startsWith(kind + ":"), "Invalid definition ID: " + id);
        return Integer.parseInt(id.substring(kind.length() + 1));
    }

    private static <K, V> V reference(Map<K, V> values, K id, String label)
    {
        V value = values.get(id);
        require(value != null, "Unknown " + label + ": " + id);
        return value;
    }

    private static boolean empty(ProgressionSaveData data)
    {
        return data.quests().isEmpty() && data.dialogueFlags().isEmpty() && data.virtues().isEmpty()
                && data.reputation().isEmpty() && data.worldScripts().isEmpty()
                && data.claimedRewardIds().isEmpty() && data.completedTrainingIds().isEmpty();
    }

    private static void require(boolean condition, String message)
    {
        if (!condition)
        {
            throw new IllegalArgumentException(message);
        }
    }

    private record Restored(
            LinkedHashMap<String, net.ck.mtbg.map.Map> maps,
            Map<String, AbstractEntity> entities, Player player, GameTime time)
    {
    }
}
