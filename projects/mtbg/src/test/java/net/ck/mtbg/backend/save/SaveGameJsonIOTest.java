package net.ck.mtbg.backend.save;

import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.LifeFormState;
import net.ck.mtbg.backend.entities.entities.NPCType;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.items.ArmorPositions;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SaveGameJsonIOTest
{
    @TempDir
    Path directory;

    @Test
    void completeSnapshotRoundTripsEveryNestedRecord() throws IOException
    {
        SaveGame save = snapshot();
        String json = SaveGameJsonIO.toJson(save);

        assertEquals(save, SaveGameJsonIO.fromJson(json));
        assertTrue(json.contains("\"savedAt\" : \"2026-12-22T21:19:54.123456789Z\""));
        assertTrue(json.contains("\"weaponItemId\" : \"sword-1\""));
        assertTrue(json.contains("\"lock\" : null"));
        assertTrue(json.contains("\"experience\" : 9007199254740993"));
        assertThrows(UnsupportedOperationException.class,
                () -> SaveGameJsonIO.fromJson(json).characters().clear());
    }

    @Test
    void utf8FileRoundTripPreservesTextAndNullReferences() throws IOException
    {
        Path file = directory.resolve("save.json");
        SaveGame save = snapshot();
        SaveGameJsonIO.writeToFile(save, file);

        assertEquals(save, SaveGameJsonIO.readFromFile(file));
        assertTrue(Files.readString(file).contains("Avatar \u00e4"));
        assertNull(SaveGameJsonIO.readFromFile(file).characters().get(1).behaviour());
    }

    @Test
    void readerAndWriterRemainOwnedByCaller() throws IOException
    {
        SaveGame save = snapshot();
        StringWriter writer = new StringWriter();
        SaveGameJsonIO.write(save, writer);
        StringReader reader = new StringReader(writer.toString());
        assertEquals(save, SaveGameJsonIO.read(reader));
        assertEquals(-1, reader.read());
        writer.write("still open");
    }

    @Test
    void rejectsUnsupportedOrInvalidSchemaVersions() throws IOException
    {
        String json = SaveGameJsonIO.toJson(snapshot());
        for (String version : List.of("0", "1", "-1", "\"2\"", "2.0", "null", "2147483648"))
        {
            IOException error = assertThrows(IOException.class,
                    () -> SaveGameJsonIO.fromJson(json.replace("\"schemaVersion\" : 2",
                            "\"schemaVersion\" : " + version)));
            assertTrue(error.getMessage().contains("schema"));
        }
        assertThrows(IOException.class,
                () -> SaveGameJsonIO.fromJson(json.replace("\"schemaVersion\" : 2,", "")));
        SaveGame save = snapshot();
        SaveGame future = new SaveGame(3, save.contentVersion(), save.savedAt(), save.description(),
                save.turn(), save.time(), save.currentMapId(), save.playerEntityId(),
                save.characters(), save.items(), save.maps(), save.progression());
        Path file = directory.resolve("existing.json");
        Files.writeString(file, "previous save");
        assertThrows(IOException.class, () -> SaveGameJsonIO.writeToFile(future, file));
        assertEquals("previous save", Files.readString(file));
    }

    @Test
    void rejectsMalformedIncompleteAndAmbiguousJson() throws IOException
    {
        String json = SaveGameJsonIO.toJson(snapshot());
        for (String invalid : List.of(
                "", "null", "[]", "{",
                json + "{}",
                json.replace("\"schemaVersion\" : 2", "\"schemaVersion\" : 2, \"schemaVersion\" : 2"),
                json.replace("\"schemaVersion\" : 2", "\"schemaVersion\" : 2, \"unknown\" : true"),
                json.replace("\"health\" : 100", "\"health\" : null"),
                json.replace("\"health\" : 100", "\"health\" : \"100\""),
                json.replace("\"health\" : 100", "\"health\" : 100.5"),
                json.replace("\"health\" : 100,", ""),
                json.replace("\"state\" : \"ALIVE\"", "\"state\" : \"INVALID\""),
                json.replace("\"state\" : \"ALIVE\"", "\"state\" : 1"),
                json.replace("\"savedAt\" : \"2026-12-22T21:19:54.123456789Z\"", "\"savedAt\" : \"bad\"")))
        {
            assertThrows(IOException.class, () -> SaveGameJsonIO.fromJson(invalid));
        }
    }

    private SaveGame snapshot()
    {
        SaveGame.GameTimeData time = new SaveGame.GameTimeData(0, 1, 1, 6, 0);
        SaveGame.PositionData position = new SaveGame.PositionData(2, 3);
        SaveGame.ActionIntentData move = new SaveGame.ActionIntentData(
                KeyboardActionType.MOVE, position, null, null);
        SaveGame.ActionIntentData cast = new SaveGame.ActionIntentData(
                KeyboardActionType.CAST, position, "sword-1", 1);
        SaveGame.NpcBehaviourData behaviour = new SaveGame.NpcBehaviourData(
                false, true, true, "player", position, position, position,
                new SaveGame.ScheduleData(true, 0, List.of(
                        new SaveGame.ScheduleActivityData(time, "Patrol", true, move))),
                move, List.of(cast));
        SaveGame.EquipmentData equipment = new SaveGame.EquipmentData(
                "sword-1", null, Map.of(ArmorPositions.values()[0], "armor-1"));
        SaveGame.CharacterSaveData npc = new SaveGame.CharacterSaveData(
                "npc-1", "npc:1", NPCType.values()[0], "Guard", "town", position,
                Map.of(AttributeTypes.STRENGTH, 10), 2, 9007199254740993L, 3,
                100, 120, 5, LifeFormState.ALIVE, List.of(new SaveGame.SkillProgressData(1, 2)),
                List.of(1, 2), List.of("sword-1", "armor-1"), equipment,
                List.of(new SaveGame.StatusEffectData("poison", null, 3, 1)), false, 0, behaviour, 2, Map.of("name", "Guard"));
        SaveGame.CharacterSaveData player = new SaveGame.CharacterSaveData(
                "player", "player-default", NPCType.PLAYER, "Avatar \u00e4", "town", position,
                Map.of(), 1, 0, 0, 100, 100, 0, LifeFormState.ALIVE, List.of(), List.of(),
                List.of("bag-1"), new SaveGame.EquipmentData(null, null, Map.of()),
                List.of(), true, 4, null, 0, Map.of());
        SaveGame.ItemStateData state = new SaveGame.ItemStateData(
                Map.of("burning", false), Map.of("durability", Long.MAX_VALUE), Map.of("label", "Sword"));
        List<SaveGame.ItemSaveData> items = List.of(
                new SaveGame.ItemSaveData("sword-1", "weapon:1", SaveGame.ItemKind.WEAPON, state, List.of()),
                new SaveGame.ItemSaveData("armor-1", "armor:1", SaveGame.ItemKind.ARMOR, state, List.of()),
                new SaveGame.ItemSaveData("bag-1", "utility:1", SaveGame.ItemKind.UTILITY, state, List.of("sword-2")),
                new SaveGame.ItemSaveData("sword-2", "weapon:1", SaveGame.ItemKind.WEAPON, state, List.of()),
                new SaveGame.ItemSaveData("chair-1", "furniture:1", SaveGame.ItemKind.FURNITURE, state, List.of()));
        SaveGame.TileChangeData tile = new SaveGame.TileChangeData(
                position, TileTypes.WOODDOOROPEN, false, null, "chair-1", List.of(),
                new SaveGame.ExitData("world", position, null, null), Map.of("triggered", true));
        SaveGame.MapSaveData map = new SaveGame.MapSaveData("town",
                new SaveGame.WeatherData("SUN", "NORTH", 5), List.of(position), List.of(tile), 1);
        SaveGame.ProgressionSaveData progression = new SaveGame.ProgressionSaveData(
                Map.of("quest-1", new SaveGame.QuestStateData(
                        SaveGame.QuestStatus.ACTIVE, Map.of("step-1", 2), List.of("journal-1"))),
                Map.of("met-guard", true), Map.of("honesty", 10), Map.of("town", -1),
                Map.of("script-1", new SaveGame.ScriptStateData(true, 12L, Map.of("counter", 1L))),
                List.of("reward-1"), List.of("training-1"));
        return new SaveGame(SaveGame.CURRENT_SCHEMA_VERSION, "content-1", Instant.parse("2026-12-22T21:19:54.123456789Z"),
                "Town \"visit\"\nDay 1", new SaveGame.TurnStateData(3, GameState.COMBAT, true),
                time, "town", "player", List.of(npc, player), items, List.of(map), progression);
    }
}
