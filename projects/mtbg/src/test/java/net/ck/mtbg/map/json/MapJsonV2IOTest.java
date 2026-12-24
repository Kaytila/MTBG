package net.ck.mtbg.map.json;

import org.junit.jupiter.api.Test;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MapJsonV2IOTest
{
    private static MapJsonV2 validModel()
    {
        MapJsonV2 model = new MapJsonV2();
        MapJsonV2.MapData map = new MapJsonV2.MapData();
        map.setName("valid");
        map.setSize(MapJsonV2.PositionData.fromPoint(new Point(2, 2)));
        MapJsonV2.TileData tile = new MapJsonV2.TileData();
        tile.setPosition(MapJsonV2.PositionData.fromPoint(new Point(1, 1)));
        tile.setType("GRASS");
        tile.setInventoryItemIds(List.of());
        map.getTiles().add(tile);
        model.setMap(map);
        return model;
    }

    private static void assertInvalid(MapJsonV2 model)
    {
        assertThrows(IOException.class, () -> MapJsonV2IO.fromJson(MapJsonV2IO.toJson(model)));
    }

    @Test
    void roundTripStringKeepsCoreFields() throws IOException
    {
        MapJsonV2 model = new MapJsonV2();
        MapJsonV2.MapData mapData = new MapJsonV2.MapData();
        mapData.setName("json_test_map");

        MapJsonV2.PositionData size = new MapJsonV2.PositionData();
        size.setX(64);
        size.setY(64);
        mapData.setSize(size);

        MapJsonV2.TileData tile = new MapJsonV2.TileData();
        MapJsonV2.PositionData pos = new MapJsonV2.PositionData();
        pos.setX(3);
        pos.setY(5);
        tile.setPosition(pos);
        tile.setType("GRASS");

        MapJsonV2.FlagsData flags = new MapJsonV2.FlagsData();
        flags.setBlocked(false);
        flags.setDiscovered(true);
        flags.setHidden(false);
        flags.setOpen(false);
        flags.setOpenable(false);
        flags.setBlocksLOS(false);
        flags.setSelected(false);
        tile.setFlags(flags);

        MapJsonV2.LegacyData legacy = new MapJsonV2.LegacyData();
        legacy.setId(42);
        legacy.setTargetID(-1);
        tile.setLegacy(legacy);

        mapData.getTiles().add(tile);
        model.setMap(mapData);

        String json = MapJsonV2IO.toJson(model);
        MapJsonV2 readBack = MapJsonV2IO.fromJson(json);

        assertEquals(2, readBack.getSchemaVersion());
        assertEquals("json_test_map", readBack.getMap().getName());
        assertEquals(1, readBack.getMap().getTiles().size());
        assertEquals(3, readBack.getMap().getTiles().get(0).getPosition().getX());
        assertEquals(5, readBack.getMap().getTiles().get(0).getPosition().getY());
        assertEquals("GRASS", readBack.getMap().getTiles().get(0).getType());
        assertEquals(42, readBack.getMap().getTiles().get(0).getLegacy().getId());
    }

    @Test
    void roundTripPreservesExitInventoryFlagsAndEscapedText() throws IOException
    {
        MapJsonV2 model = new MapJsonV2();
        MapJsonV2.MapData map = new MapJsonV2.MapData();
        map.setName("Cave \"North\"\nLevel 2");
        map.setSize(MapJsonV2.PositionData.fromPoint(new Point(5, 6)));
        model.setMap(map);

        MapJsonV2.TileData tile = new MapJsonV2.TileData();
        tile.setPosition(MapJsonV2.PositionData.fromPoint(new Point(2, 3)));
        tile.setType("WOODDOORCLOSED");
        tile.setFurnitureId(12);
        tile.setLock(7);
        tile.setInventoryItemIds(Arrays.asList(10, null, 20));
        MapJsonV2.FlagsData flags = new MapJsonV2.FlagsData();
        flags.setBlocked(true);
        flags.setOpenable(true);
        flags.setBlocksLOS(true);
        tile.setFlags(flags);
        MapJsonV2.ExitData exit = new MapJsonV2.ExitData();
        exit.setTargetMap("Town");
        exit.setTargetCoordinates(MapJsonV2.PositionData.fromPoint(new Point(4, 1)));
        MapJsonV2.MessageData message = new MapJsonV2.MessageData();
        message.setDescription("Enter \"Town\"");
        message.setRepeat(true);
        message.setMessageType("ENTER");
        exit.setMessage(message);
        tile.setExit(exit);
        map.getTiles().add(tile);

        MapJsonV2 result = MapJsonV2IO.fromJson(MapJsonV2IO.toJson(model));
        MapJsonV2.TileData resultTile = result.getMap().getTiles().get(0);
        assertEquals(map.getName(), result.getMap().getName());
        assertEquals(5, result.getMap().getSize().getX());
        assertEquals(6, result.getMap().getSize().getY());
        assertEquals(12, resultTile.getFurnitureId());
        assertEquals(7, resultTile.getLock());
        assertEquals(Arrays.asList(10, null, 20), resultTile.getInventoryItemIds());
        assertTrue(resultTile.getFlags().isBlocked());
        assertTrue(resultTile.getFlags().isOpenable());
        assertTrue(resultTile.getFlags().isBlocksLOS());
        assertEquals("Town", resultTile.getExit().getTargetMap());
        assertEquals(4, resultTile.getExit().getTargetCoordinates().getX());
        assertEquals(1, resultTile.getExit().getTargetCoordinates().getY());
        assertEquals("Enter \"Town\"", resultTile.getExit().getMessage().getDescription());
        assertEquals("ENTER", resultTile.getExit().getMessage().getMessageType());
        assertTrue(resultTile.getExit().getMessage().isRepeat());
        assertNull(resultTile.getLegacy());
    }

    @Test
    void writeAndReadFileWorks() throws IOException
    {
        MapJsonV2 model = new MapJsonV2();
        model.setMap(new MapJsonV2.MapData());
        model.getMap().setName("file_test_map");
        model.getMap().setSize(MapJsonV2.PositionData.fromPoint(new Point(1, 1)));

        Path tempFile = Files.createTempFile("map-json-v2-", ".json");
        try
        {
            MapJsonV2IO.writeToFile(model, tempFile);
            MapJsonV2 readBack = MapJsonV2IO.readFromFile(tempFile);

            assertNotNull(readBack);
            assertEquals(2, readBack.getSchemaVersion());
            assertEquals("file_test_map", readBack.getMap().getName());
        }
        finally
        {
            Files.deleteIfExists(tempFile);
        }
    }

    @Test
    void rejectsUnsupportedSchemaAndInvalidMapContents() throws IOException
    {
        MapJsonV2 unsupported = validModel();
        unsupported.setSchemaVersion(3);
        assertInvalid(unsupported);

        MapJsonV2 invalidSize = validModel();
        invalidSize.getMap().setSize(MapJsonV2.PositionData.fromPoint(new Point(0, 1)));
        assertInvalid(invalidSize);

        MapJsonV2 invalidType = validModel();
        invalidType.getMap().getTiles().get(0).setType("NOT_A_TILE");
        assertInvalid(invalidType);

        MapJsonV2 outside = validModel();
        outside.getMap().getTiles().get(0).setPosition(MapJsonV2.PositionData.fromPoint(new Point(3, 0)));
        assertInvalid(outside);
    }

    @Test
    void rejectsDuplicatePositionsMissingFieldsAndTrailingJson() throws IOException
    {
        MapJsonV2 duplicate = validModel();
        duplicate.getMap().getTiles().add(duplicate.getMap().getTiles().get(0));
        assertThrows(IOException.class, () -> MapJsonV2IO.fromJson(MapJsonV2IO.toJson(duplicate)));

        MapJsonV2 missingType = validModel();
        missingType.getMap().getTiles().get(0).setType(null);
        assertThrows(IOException.class, () -> MapJsonV2IO.fromJson(MapJsonV2IO.toJson(missingType)));

        String validJson = MapJsonV2IO.toJson(validModel());
        assertThrows(IOException.class, () -> MapJsonV2IO.fromJson(validJson + "{}"));
        assertThrows(IOException.class, () -> MapJsonV2IO.fromJson(
                "{\"schemaVersion\":2,\"map\":null}"));
    }
}
