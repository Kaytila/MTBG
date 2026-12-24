package net.ck.mtbg.backend.save;

import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.LifeFormState;
import net.ck.mtbg.backend.entities.entities.NPCType;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.items.ArmorPositions;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable save snapshot. Runtime objects, images and UI state are deliberately excluded.
 * Reference resolution and content compatibility belong to the future save loader.
 */
public record SaveGame(
        int schemaVersion,
        String contentVersion,
        Instant savedAt,
        String description,
        TurnStateData turn,
        GameTimeData time,
        String currentMapId,
        String playerEntityId,
        List<CharacterSaveData> characters,
        List<ItemSaveData> items,
        List<MapSaveData> maps,
        ProgressionSaveData progression)
{
    public static final int CURRENT_SCHEMA_VERSION = 2;

    public SaveGame
    {
        if (schemaVersion <= 0)
        {
            throw new IllegalArgumentException("Schema version must be positive");
        }
        Objects.requireNonNull(contentVersion, "contentVersion");
        Objects.requireNonNull(savedAt, "savedAt");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(turn, "turn");
        Objects.requireNonNull(time, "time");
        Objects.requireNonNull(currentMapId, "currentMapId");
        Objects.requireNonNull(playerEntityId, "playerEntityId");
        characters = List.copyOf(characters);
        items = List.copyOf(items);
        maps = List.copyOf(maps);
        Objects.requireNonNull(progression, "progression");
    }

    public enum ItemKind
    {
        WEAPON, ARMOR, UTILITY, FURNITURE
    }

    public enum QuestStatus
    {
        HIDDEN, AVAILABLE, ACTIVE, COMPLETED, FAILED
    }

    public record PositionData(int x, int y)
    {
    }

    public record TurnStateData(int turnNumber, GameState gameState, boolean playerMovedTwice)
    {
    }

    public record GameTimeData(int year, int month, int day, int hour, int minute)
    {
    }

    /**
     * Experience, training points and mana reserve state for the planned progression system.
     * Equipment references are not additional owners of inventory items.
     */
    public record CharacterSaveData(
            String entityId,
            String definitionId,
            NPCType type,
            String name,
            String mapId,
            PositionData position,
            Map<AttributeTypes, Integer> attributes,
            int level,
            long experience,
            int trainingPoints,
            int health,
            int maxHealth,
            int mana,
            LifeFormState state,
            List<SkillProgressData> skills,
            List<Integer> spellDefinitionIds,
            List<String> inventoryItemIds,
            EquipmentData equipment,
            List<StatusEffectData> effects,
            boolean lightSource,
            int lightRange,
            NpcBehaviourData behaviour,
            int armorClass,
            Map<String, String> dialogue)
    {
        public CharacterSaveData
        {
            attributes = Map.copyOf(attributes);
            skills = List.copyOf(skills);
            spellDefinitionIds = List.copyOf(spellDefinitionIds);
            inventoryItemIds = List.copyOf(inventoryItemIds);
            effects = List.copyOf(effects);
            dialogue = Map.copyOf(dialogue);
        }
    }

    public record SkillProgressData(int skillDefinitionId, int rank)
    {
    }

    /**
     * Null weapon/shield references mean an empty slot.
     */
    public record EquipmentData(
            String weaponItemId,
            String shieldItemId,
            Map<ArmorPositions, String> wornItemIds)
    {
        public EquipmentData
        {
            wornItemIds = Map.copyOf(wornItemIds);
        }
    }

    public record StatusEffectData(
            String effectId, String sourceEntityId, int remainingTurns, int magnitude)
    {
    }

    /**
     * Null victim, patrol positions, schedule and movement intent mean not applicable.
     */
    public record NpcBehaviourData(
            boolean staticNpc,
            boolean hostile,
            boolean patrolling,
            String victimEntityId,
            PositionData originalPosition,
            PositionData originalTargetPosition,
            PositionData targetPosition,
            ScheduleData schedule,
            ActionIntentData movementIntent,
            List<ActionIntentData> queuedActions)
    {
        public NpcBehaviourData
        {
            queuedActions = List.copyOf(queuedActions);
        }
    }

    public record ScheduleData(
            boolean active, int currentActivityIndex, List<ScheduleActivityData> activities)
    {
        public ScheduleData
        {
            activities = List.copyOf(activities);
        }
    }

    public record ScheduleActivityData(
            GameTimeData startTime, String description, boolean active, ActionIntentData action)
    {
    }

    /**
     * Logical intent only, never a serialized keyboard action or timer.
     */
    public record ActionIntentData(
            KeyboardActionType type,
            PositionData target,
            String affectedItemId,
            Integer spellDefinitionId)
    {
    }

    public record ItemSaveData(
            String instanceId,
            String definitionId,
            ItemKind kind,
            ItemStateData state,
            List<String> containedItemIds)
    {
        public ItemSaveData
        {
            containedItemIds = List.copyOf(containedItemIds);
        }
    }

    /**
     * Extension properties must be defined by the content version, not arbitrary Java objects.
     */
    public record ItemStateData(
            Map<String, Boolean> flags,
            Map<String, Long> numbers,
            Map<String, String> text)
    {
        public ItemStateData
        {
            flags = Map.copyOf(flags);
            numbers = Map.copyOf(numbers);
            text = Map.copyOf(text);
        }
    }

    /**
     * Tile entries are deltas against the base map identified by contentVersion and mapId.
     */
    public record MapSaveData(
            String mapId,
            WeatherData weather,
            List<PositionData> discoveredTiles,
            List<TileChangeData> tileChanges,
            int spawnCounter)
    {
        public MapSaveData
        {
            discoveredTiles = List.copyOf(discoveredTiles);
            tileChanges = List.copyOf(tileChanges);
        }
    }

    public record WeatherData(String type, String windDirection, int remainingTurns)
    {
    }

    /**
     * A listed tile supplies its complete mutable state: null lock means unlocked,
     * null furniture means removed/absent, and an empty inventory means no ground items.
     * Terrain blocking excludes temporary entity occupancy.
     */
    public record TileChangeData(
            PositionData position,
            TileTypes type,
            boolean terrainBlocked,
            Integer lock,
            String furnitureItemId,
            List<String> inventoryItemIds,
            ExitData exit,
            Map<String, Boolean> scriptFlags)
    {
        public TileChangeData
        {
            inventoryItemIds = List.copyOf(inventoryItemIds);
            scriptFlags = Map.copyOf(scriptFlags);
        }
    }

    public record ExitData(
            String targetMapId, PositionData target, String messageId, MessageData message)
    {
    }

    public record MessageData(String description, boolean repeat, net.ck.mtbg.map.MessageTypes type)
    {
    }

    /**
     * Reserved for the planned quest, virtue, training and world-script systems.
     */
    public record ProgressionSaveData(
            Map<String, QuestStateData> quests,
            Map<String, Boolean> dialogueFlags,
            Map<String, Integer> virtues,
            Map<String, Integer> reputation,
            Map<String, ScriptStateData> worldScripts,
            List<String> claimedRewardIds,
            List<String> completedTrainingIds)
    {
        public ProgressionSaveData
        {
            quests = Map.copyOf(quests);
            dialogueFlags = Map.copyOf(dialogueFlags);
            virtues = Map.copyOf(virtues);
            reputation = Map.copyOf(reputation);
            worldScripts = Map.copyOf(worldScripts);
            claimedRewardIds = List.copyOf(claimedRewardIds);
            completedTrainingIds = List.copyOf(completedTrainingIds);
        }
    }

    public record QuestStateData(
            QuestStatus status,
            Map<String, Integer> stepProgress,
            List<String> journalEntryIds)
    {
        public QuestStateData
        {
            stepProgress = Map.copyOf(stepProgress);
            journalEntryIds = List.copyOf(journalEntryIds);
        }
    }

    public record ScriptStateData(
            boolean fired, Long nextExecutionTurn, Map<String, Long> variables)
    {
        public ScriptStateData
        {
            variables = Map.copyOf(variables);
        }
    }
}
