package net.ck.mtbg.test;

import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MapTileTest
{
    @Test
    void doorsAndGatesToggleMovementAndSightProperties()
    {
        TileTypes[][] doors = {
                {TileTypes.WOODDOORCLOSED, TileTypes.WOODDOOROPEN},
                {TileTypes.STONEDOORCLOSED, TileTypes.STONEDOOROPEN},
                {TileTypes.GATECLOSED, TileTypes.GATEOPEN}
        };
        for (TileTypes[] pair : doors)
        {
            MapTile tile = new MapTile(1, 1);
            tile.setType(pair[0]);
            assertTrue(tile.isOpenable(), pair[0].name());
            assertTrue(tile.isBlocked(), pair[0].name());
            assertFalse(tile.isOpen(), pair[0].name());
            assertTrue(tile.isBlocksLOS(), pair[0].name());

            tile.switchTileType();
            assertEquals(pair[1], tile.getType());
            assertTrue(tile.isOpenable(), pair[1].name());
            assertFalse(tile.isBlocked(), pair[1].name());
            assertTrue(tile.isOpen(), pair[1].name());
            assertFalse(tile.isBlocksLOS(), pair[1].name());

            tile.switchTileType();
            assertEquals(pair[0], tile.getType());
        }
    }

    @Test
    void nonDoorDoesNotChangeType()
    {
        MapTile tile = new MapTile(0, 0);
        tile.setType(TileTypes.GRASS);
        tile.switchTileType();
        assertEquals(TileTypes.GRASS, tile.getType());
        assertFalse(tile.isOpenable());
    }

    @Test
    void lockPresenceControlsLockedStatus()
    {
        MapTile tile = new MapTile(0, 0);
        assertFalse(tile.isLocked());
        tile.setLock(42);
        assertTrue(tile.isLocked());
        tile.setLock(null);
        assertFalse(tile.isLocked());
    }

    @Test
    void everyTileTypeHasDefinedMovementSightAndInventorySemantics()
    {
        for (TileTypes type : TileTypes.values())
        {
            MapTile tile = new MapTile(0, 0);
            tile.setType(type);
            assertDoesNotThrow(tile::isBlocked, type.name());
            assertDoesNotThrow(tile::isOpenable, type.name());
            assertDoesNotThrow(tile::isBlocksLOS, type.name());
            assertDoesNotThrow(tile::hasInventory, type.name());
            assertEquals(type.name().endsWith("OPEN"), tile.isOpen(), type.name());
        }
    }

    @Test
    void waterAndVegetationClassificationIsConsistent()
    {
        for (TileTypes type : List.of(TileTypes.RIVERE, TileTypes.RIVERN, TileTypes.RIVER,
                TileTypes.RIVERS, TileTypes.RIVERW, TileTypes.OCEAN, TileTypes.SHALLOWOCEAN,
                TileTypes.REEF))
        {
            MapTile tile = new MapTile(0, 0);
            tile.setType(type);
            assertTrue(tile.isBlocked(), type.name());
            assertFalse(tile.isBlocksLOS(), type.name());
            assertFalse(tile.hasInventory(), type.name());
        }
        for (TileTypes type : List.of(TileTypes.LIGHTFOREST, TileTypes.BUSHES, TileTypes.BUSH,
                TileTypes.DENSEFOREST))
        {
            MapTile tile = new MapTile(0, 0);
            tile.setType(type);
            assertEquals(type == TileTypes.DENSEFOREST, tile.isBlocksLOS(), type.name());
        }
    }
}
