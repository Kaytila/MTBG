package net.ck.mtbg.backend.save;

import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.LifeFormState;
import net.ck.mtbg.backend.entities.entities.NPCType;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.map.TileTypes;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SaveGameTest
{
    @Test
    void snapshotCopiesCollectionsAndPreservesItemIdentity()
    {
        List<String> inventory = new ArrayList<>(List.of("sword-1", "sword-2"));
        Map<AttributeTypes, Integer> attributes = new HashMap<>();
        attributes.put(AttributeTypes.STRENGTH, 10);
        SaveGame.CharacterSaveData player = new SaveGame.CharacterSaveData(
                "player", "player-default", NPCType.PLAYER, "Avatar", "town",
                new SaveGame.PositionData(2, 3), attributes, 1, 0, 0, 100, 100, 0,
                LifeFormState.ALIVE, List.of(new SaveGame.SkillProgressData(1, 1)),
                List.of(1), inventory, new SaveGame.EquipmentData("sword-1", null, Map.of()),
                List.of(), true, 4, null, 0, Map.of());
        SaveGame.ItemStateData itemState = new SaveGame.ItemStateData(Map.of(), Map.of(), Map.of());
        List<SaveGame.ItemSaveData> items = new ArrayList<>(List.of(
                new SaveGame.ItemSaveData("sword-1", "weapon:1", SaveGame.ItemKind.WEAPON, itemState, List.of()),
                new SaveGame.ItemSaveData("sword-2", "weapon:1", SaveGame.ItemKind.WEAPON, itemState, List.of())));
        SaveGame save = snapshot(List.of(player), items);

        inventory.clear();
        attributes.put(AttributeTypes.STRENGTH, 99);
        items.clear();

        assertEquals(List.of("sword-1", "sword-2"), save.characters().get(0).inventoryItemIds());
        assertEquals(10, save.characters().get(0).attributes().get(AttributeTypes.STRENGTH));
        assertEquals(2, save.items().size());
        assertEquals(save.items().get(0).instanceId(), player.equipment().weaponItemId());
        assertEquals(save.items().get(0).definitionId(), save.items().get(1).definitionId());
        assertThrows(UnsupportedOperationException.class, () -> save.items().clear());
        assertThrows(UnsupportedOperationException.class, () -> player.inventoryItemIds().clear());
        assertThrows(UnsupportedOperationException.class, () -> player.attributes().clear());
    }

    @Test
    void tileDeltaCanExpressRemovedFurnitureUnlockedDoorAndEmptyInventory()
    {
        SaveGame.TileChangeData change = new SaveGame.TileChangeData(
                new SaveGame.PositionData(1, 2), TileTypes.WOODDOOROPEN,
                false, null, null, List.of(), null, Map.of());

        assertNull(change.lock());
        assertNull(change.furnitureItemId());
        assertTrue(change.inventoryItemIds().isEmpty());
        assertFalse(change.terrainBlocked());
    }

    @Test
    void progressionCopiesNestedState()
    {
        Map<String, Integer> steps = new HashMap<>(Map.of("visit-shrine", 1));
        List<String> journal = new ArrayList<>(List.of("shrine-found"));
        SaveGame.QuestStateData quest = new SaveGame.QuestStateData(SaveGame.QuestStatus.ACTIVE, steps, journal);
        Map<String, SaveGame.QuestStateData> quests = new HashMap<>(Map.of("pilgrimage", quest));
        SaveGame.ProgressionSaveData progression = new SaveGame.ProgressionSaveData(
                quests, Map.of(), Map.of(), Map.of(), Map.of(), List.of(), List.of());
        quests.clear();
        steps.clear();
        journal.clear();

        assertEquals(1, progression.quests().get("pilgrimage").stepProgress().get("visit-shrine"));
        assertEquals(List.of("shrine-found"), quest.journalEntryIds());
        assertThrows(UnsupportedOperationException.class, () -> progression.quests().clear());
    }

    @Test
    void snapshotRequiresMetadataAndPositiveSchemaVersion()
    {
        SaveGame save = snapshot(List.of(), List.of());
        assertEquals(SaveGame.CURRENT_SCHEMA_VERSION, save.schemaVersion());
        assertThrows(IllegalArgumentException.class, () -> new SaveGame(
                0, save.contentVersion(), save.savedAt(), save.description(), save.turn(),
                save.time(), save.currentMapId(), save.playerEntityId(), save.characters(),
                save.items(), save.maps(), save.progression()));
        assertThrows(NullPointerException.class, () -> new SaveGame(
                1, null, save.savedAt(), save.description(), save.turn(),
                save.time(), save.currentMapId(), save.playerEntityId(), save.characters(),
                save.items(), save.maps(), save.progression()));
    }

    private SaveGame snapshot(List<SaveGame.CharacterSaveData> characters, List<SaveGame.ItemSaveData> items)
    {
        return new SaveGame(SaveGame.CURRENT_SCHEMA_VERSION, "test-content-1",
                Instant.parse("2026-12-22T21:00:00Z"), "In town",
                new SaveGame.TurnStateData(1, GameState.COMBAT, false),
                new SaveGame.GameTimeData(0, 1, 1, 6, 0), "town", "player", characters,
                items, List.of(), new SaveGame.ProgressionSaveData(
                Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of(), List.of()));
    }
}
