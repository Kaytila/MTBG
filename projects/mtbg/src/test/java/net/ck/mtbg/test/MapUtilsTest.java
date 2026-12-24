package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.items.FurnitureItem;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.map.json.MapJsonV2IO;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.utils.Directions;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.weather.DayNight;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MapUtilsTest
{
    private TestGameFixture fixture;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        fixture = new TestGameFixture(8, 8);
    }

    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    @Test
    void explicitAndCurrentMapLookupsRespectAllBoundaries()
    {
        Map map = fixture.map();
        for (Point position : List.of(new Point(0, 0), new Point(7, 7), new Point(3, 5)))
        {
            MapTile expected = map.mapTiles[position.x][position.y];
            assertSame(expected, MapUtils.getMapTileByCoordinates(map, position.x, position.y));
            assertSame(expected, MapUtils.getMapTileByCoordinates(position.x, position.y));
            assertSame(expected, MapUtils.getMapTileByCoordinates(position));
            assertSame(expected, MapUtils.getMapTileByCoordinatesAsPoint(position));
        }
        for (Point position : List.of(new Point(-1, 0), new Point(0, -1), new Point(8, 0), new Point(0, 8)))
        {
            assertNull(MapUtils.getMapTileByCoordinates(map, position.x, position.y));
            assertNull(MapUtils.getMapTileByCoordinates(position.x, position.y));
            assertNull(MapUtils.getMapTileByCoordinates(position));
            assertNull(MapUtils.getMapTileByCoordinatesAsPoint(position));
        }
    }

    @Test
    void explicitMapLookupHandlesMissingAndShortRows()
    {
        Map map = new Map();
        map.setSize(new Point(3, 3));
        map.mapTiles = new MapTile[2][];
        map.mapTiles[0] = new MapTile[1];
        MapTile tile = new MapTile(0, 0);
        map.mapTiles[0][0] = tile;
        assertSame(tile, MapUtils.getMapTileByCoordinates(map, 0, 0));
        assertNull(MapUtils.getMapTileByCoordinates(map, 0, 1));
        assertNull(MapUtils.getMapTileByCoordinates(map, 1, 0));
        assertNull(MapUtils.getMapTileByCoordinates(map, 2, 0));
    }

    @Test
    void lookAheadTreatsBlockedAndOutOfBoundsTilesAsImpassable()
    {
        assertFalse(MapUtils.lookAhead(3, 3));
        fixture.map().mapTiles[3][3].setBlocked(true);
        assertTrue(MapUtils.lookAhead(3, 3));
        assertTrue(MapUtils.lookAhead(-1, 0));
        assertTrue(MapUtils.lookAhead(8, 0));
        assertTrue(MapUtils.lookAhead(0, 8));
    }

    @Test
    void directionalLookAheadChecksExistenceNotBlocking()
    {
        Point center = new Point(3, 3);
        fixture.map().mapTiles[4][3].setBlocked(true);
        for (KeyboardActionType direction : List.of(KeyboardActionType.NORTH, KeyboardActionType.EAST,
                KeyboardActionType.SOUTH, KeyboardActionType.WEST))
        {
            assertTrue(MapUtils.lookAheadForTile(center, direction));
        }
        assertFalse(MapUtils.lookAheadForTile(new Point(0, 0), KeyboardActionType.NORTH));
        assertFalse(MapUtils.lookAheadForTile(new Point(0, 0), KeyboardActionType.WEST));
        assertFalse(MapUtils.lookAheadForTile(new Point(7, 7), KeyboardActionType.SOUTH));
        assertFalse(MapUtils.lookAheadForTile(new Point(7, 7), KeyboardActionType.EAST));
    }

    @Test
    void allEightDirectionsHaveCorrectTilesAndInverses()
    {
        Point center = new Point(3, 3);
        Directions[] directions = {Directions.N, Directions.NE, Directions.E, Directions.SE,
                Directions.S, Directions.SW, Directions.W, Directions.NW};
        Point[] targets = {new Point(3, 2), new Point(4, 2), new Point(4, 3), new Point(4, 4),
                new Point(3, 4), new Point(2, 4), new Point(2, 3), new Point(2, 2)};
        for (int i = 0; i < directions.length; i++)
        {
            Directions direction = directions[i];
            Point target = targets[i];
            assertEquals(direction, MapUtils.calculateDirectionOfMapTileFromPlayer(target, center));
            assertSame(fixture.map().mapTiles[target.x][target.y],
                    MapUtils.calculateTileByDirection(center, direction));
            assertEquals(directions[(i + 4) % directions.length], MapUtils.invertDirection(direction));
            assertEquals(direction, MapUtils.invertDirection(MapUtils.invertDirection(direction)));
        }
    }

    @Test
    void adjacencyAndDistanceUseBothAxesAndIncludeDiagonals()
    {
        Point center = new Point(3, 3);
        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dy = -2; dy <= 2; dy++)
            {
                Point target = new Point(center.x + dx, center.y + dy);
                int distance = Math.max(Math.abs(dx), Math.abs(dy));
                assertEquals(distance <= 1, MapUtils.isAdjacent(center, target));
                assertEquals(distance, MapUtils.calculateMaxDistance(center, target));
                assertEquals(distance, MapUtils.calculateMaxDistance(target, center));
            }
        }
    }

    @Test
    void linesCoverHorizontalVerticalDiagonalAndAllOctants()
    {
        Point start = new Point(3, 3);
        for (Point target : List.of(new Point(3, 3), new Point(7, 3), new Point(0, 3),
                new Point(3, 7), new Point(3, 0), new Point(7, 7), new Point(0, 0),
                new Point(7, 5), new Point(5, 7), new Point(1, 7), new Point(0, 5),
                new Point(0, 1), new Point(1, 0), new Point(5, 0), new Point(7, 1)))
        {
            List<Point> line = MapUtils.getLine(start, target);
            assertEquals(start, line.get(0));
            assertEquals(target, line.get(line.size() - 1));
            assertEquals(MapUtils.calculateMaxDistance(start, target) + 1, line.size());
            assertEquals(line.size(), new HashSet<>(line).size());
            for (int i = 1; i < line.size(); i++)
            {
                Point previous = line.get(i - 1);
                Point current = line.get(i);
                assertEquals(1, MapUtils.calculateMaxDistance(previous, current));
                assertTrue(current.x >= Math.min(start.x, target.x) && current.x <= Math.max(start.x, target.x));
                assertTrue(current.y >= Math.min(start.y, target.y) && current.y <= Math.max(start.y, target.y));
            }
        }
        assertEquals(List.of(new Point(0, 0), new Point(1, 1), new Point(2, 1), new Point(3, 2)),
                MapUtils.getLine(new Point(0, 0), new Point(3, 2)));
    }

    @Test
    void lineOfSightRejectsBlockingTilesEndpointsAndOutOfBounds()
    {
        Point start = new Point(1, 3);
        Point target = new Point(6, 3);
        assertTrue(MapUtils.hasLineOfSight(start, target));

        fixture.map().mapTiles[4][3].setType(TileTypes.STONEWALL);
        assertFalse(MapUtils.hasLineOfSight(start, target));
        fixture.map().mapTiles[4][3].setType(TileTypes.GRASS);

        fixture.map().mapTiles[start.x][start.y].setType(TileTypes.STONEWALL);
        fixture.map().mapTiles[target.x][target.y].setType(TileTypes.STONEWALL);
        assertTrue(MapUtils.hasLineOfSight(start, target));
        assertFalse(MapUtils.hasLineOfSight(new Point(-1, 3), target));
        assertFalse(MapUtils.hasLineOfSight(start, new Point(8, 3)));
        assertThrows(NullPointerException.class, () -> MapUtils.hasLineOfSight(null, target));
    }

    @Test
    void lineOfSightHandlesDiagonalWalls()
    {
        Point start = new Point(1, 1);
        Point target = new Point(5, 4);
        fixture.map().mapTiles[3][3].setType(TileTypes.WOODWALL);
        assertFalse(MapUtils.hasLineOfSight(start, target));
        fixture.map().mapTiles[3][3].setType(TileTypes.GRASS);
        assertTrue(MapUtils.hasLineOfSight(start, target));
    }

    @Test
    void dayNightClassificationCoversEveryHour()
    {
        for (int hour = 0; hour < 24; hour++)
        {
            Game.getCurrent().getGameTime().setCurrentHour(hour);
            DayNight expected = hour < 5 || hour >= 22 ? DayNight.NIGHT
                    : hour < 8 ? DayNight.DAWN : hour < 19 ? DayNight.DAY : DayNight.DUSK;
            assertEquals(expected, MapUtils.calculateDayOrNight(), "hour " + hour);
        }
    }

    @Test
    void visibilityRangeFollowsTimeOfDayConfiguration()
    {
        DayNight[] times = {DayNight.DAY, DayNight.NIGHT, DayNight.DAWN, DayNight.DUSK};
        int[] ranges = {GameConfiguration.numberOfTiles, GameConfiguration.nightVisibility,
                GameConfiguration.dawnVisibility, GameConfiguration.duskVisibility};
        for (int i = 0; i < times.length; i++)
        {
            MapUtils.setVisibility(times[i]);
            assertEquals(ranges[i], fixture.map().getVisibilityRange());
        }
    }

    @Test
    void coordinateConversionsCenterOnPlayerAndLocateCursorTile()
    {
        Game.getCurrent().getCurrentPlayer().setMapPosition(new Point(3, 4));
        int middle = MapUtils.getMiddle();
        int tileSize = GameConfiguration.tileSize;
        assertEquals(new Point(middle - 3, middle - 4), MapUtils.calculateUIOffsetFromMapPoint());
        assertEquals(new Point(2, -1), MapUtils.calculateMapOffsetFromPlayerMapPosition(new Point(5, 3)));
        assertEquals(new Point(middle + 2, middle - 1), MapUtils.calculateUIPositionFromMapOffset(new Point(5, 3)));
        assertEquals(new Point(middle + 2, middle - 1),
                MapUtils.getUICoordinateUnderCursor(new Point((middle + 2) * tileSize, (middle - 1) * tileSize)));
        assertSame(fixture.map().mapTiles[5][3],
                MapUtils.calculateMapTileUnderCursor(new Point((middle + 2) * tileSize, (middle - 1) * tileSize)));
        assertNull(MapUtils.calculateMapTileUnderCursor(new Point(-tileSize, -tileSize)));
    }

    @Test
    void visiblePointsAndRectangleAreCenteredAndIncludeOffMapPositions()
    {
        Point center = new Point(0, 0);
        Game.getCurrent().getCurrentPlayer().setMapPosition(center);
        int middle = MapUtils.getMiddle();
        int side = 2 * middle + 1;
        List<Point> visible = MapUtils.getVisibleMapPointsAroundPlayer();
        assertEquals(side * side, visible.size());
        assertEquals(new Point(-middle, -middle), visible.get(0));
        assertEquals(new Point(middle, middle), visible.get(visible.size() - 1));
        assertEquals(visible.size(), new HashSet<>(visible).size());
        assertTrue(visible.contains(center));
        assertEquals(new Rectangle(-middle, -middle, GameConfiguration.numberOfTiles, GameConfiguration.numberOfTiles),
                MapUtils.getVisibleRectAroundPlayer());
    }

    @Test
    void visiblePointArrayUsesViewportIndexesAtCornersAndAwayFromOrigin()
    {
        int side = GameConfiguration.numberOfTiles;
        int middle = MapUtils.getMiddle();
        for (Point center : List.of(new Point(0, 0), new Point(7, 0), new Point(0, 7),
                new Point(7, 7), new Point(20, 30)))
        {
            Game.getCurrent().getCurrentPlayer().setMapPosition(center);
            Point[][] points = MapUtils.getVisibleMapPointsAroundPlayerAsArray();
            List<Point> visible = MapUtils.getVisibleMapPointsAroundPlayer();
            assertEquals(side, points.length);
            assertEquals(center, points[middle][middle]);
            for (int x = 0; x < side; x++)
            {
                assertEquals(side, points[x].length);
                for (int y = 0; y < side; y++)
                {
                    assertEquals(new Point(center.x - middle + x, center.y - middle + y), points[x][y]);
                    assertEquals(visible.get(x * side + y), points[x][y]);
                }
            }
        }
    }

    @Test
    void lightSearchFiltersRangeBurningStateAndLightSource()
    {
        MapTile center = fixture.map().mapTiles[3][3];
        MapTile target = fixture.map().mapTiles[5][4];
        FurnitureItem light = new FurnitureItem();
        light.setLightSource(true);
        light.setBurning(true);
        target.setFurniture(light);
        assertNull(MapUtils.getClosestLightSourceInVicinity(center, 1, true));
        assertSame(target, MapUtils.getClosestLightSourceInVicinity(center, 2, true));
        assertNull(MapUtils.getClosestLightSourceInVicinity(center, 2, false));
        light.setBurning(false);
        assertSame(target, MapUtils.getClosestLightSourceInVicinity(center, 2, false));
        light.setLightSource(false);
        assertNull(MapUtils.getClosestLightSourceInVicinity(center, 2, false));
    }

    @Test
    void parseMapLinesAssignsPositionsTypesAndSequentialIds()
    {
        ArrayList<MapTile> tiles = new ArrayList<>();
        int nextId = MapUtils.parseMapLine(fixture.map(), "SwGD.", 2, tiles, 10);
        assertEquals(15, nextId);
        TileTypes[] types = {TileTypes.STONEWALL, TileTypes.WOODFLOOR, TileTypes.GATECLOSED,
                TileTypes.WOODDOORCLOSED, TileTypes.GRASS};
        for (int x = 0; x < types.length; x++)
        {
            assertEquals(new Point(x, 2), tiles.get(x).getMapPosition());
            assertEquals(10 + x, tiles.get(x).getId());
            assertEquals(types[x], tiles.get(x).getType());
        }
        assertEquals(15, MapUtils.parseMapLine(fixture.map(), "", 3, tiles, nextId));
        assertEquals(new Point(5, 3), MapUtils.calculateMapSize(tiles));
    }

    @Test
    void exportsCurrentMapToJson(@TempDir Path tempDir) throws Exception
    {
        Path file = tempDir.resolve("fixture.json");
        MapUtils.exportCurrentMapAsJsonV2(file);
        var saved = MapJsonV2IO.readFromFile(file);
        assertEquals("test-fixture", saved.getMap().getName());
        assertEquals(64, saved.getMap().getTiles().size());
    }
}
