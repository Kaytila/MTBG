package net.ck.mtbg.test;

import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.astar.AStar;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PathfindingTest
{
    private TestGameFixture fixture;
    private MapTile[][] oldSearchArea;
    private PriorityQueue<MapTile> oldOpenList;
    private Set<MapTile> oldClosedSet;
    private MapTile oldStart;
    private MapTile oldFinish;
    private Map oldPreviousMap;
    private int oldHvCost;
    private int oldDiagonalCost;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        oldSearchArea = AStar.getSearchArea();
        oldOpenList = AStar.getOpenList();
        oldClosedSet = AStar.getClosedSet();
        oldStart = AStar.getInitialNode();
        oldFinish = AStar.getFinalNode();
        oldPreviousMap = AStar.getPreviousMap();
        oldHvCost = AStar.getHvCost();
        oldDiagonalCost = AStar.getDiagonalCost();
        fixture = new TestGameFixture(6, 6);
    }

    @AfterEach
    void tearDown()
    {
        AStar.setSearchArea(oldSearchArea);
        AStar.setOpenList(oldOpenList);
        AStar.setClosedSet(oldClosedSet);
        AStar.setInitialNode(oldStart);
        AStar.setFinalNode(oldFinish);
        AStar.setPreviousMap(oldPreviousMap);
        AStar.setHvCost(oldHvCost);
        AStar.setDiagonalCost(oldDiagonalCost);
        fixture.close();
    }

    @Test
    void findsCardinalRouteAroundBlockedTiles()
    {
        Map map = fixture.map();
        map.mapTiles[2][1].setBlocked(true);
        List<MapTile> path = findPath(1, 1, 3, 1);
        assertEquals(new Point(1, 1), path.get(0).getMapPosition());
        assertEquals(new Point(3, 1), path.get(path.size() - 1).getMapPosition());
        for (int i = 1; i < path.size(); i++)
        {
            Point from = path.get(i - 1).getMapPosition();
            Point to = path.get(i).getMapPosition();
            assertEquals(1, Math.abs(from.x - to.x) + Math.abs(from.y - to.y));
            assertFalse(path.get(i).isBlocked());
        }
    }

    @Test
    void returnsEmptyWhenWallSeparatesDestination()
    {
        for (int y = 0; y < 6; y++)
        {
            fixture.map().mapTiles[2][y].setBlocked(true);
        }
        assertTrue(findPath(1, 1, 3, 1).isEmpty());
    }

    @Test
    void blockedOpenableDoorCanBePlannedThrough()
    {
        for (int y = 0; y < 6; y++)
        {
            fixture.map().mapTiles[2][y].setBlocked(true);
        }
        MapTile door = fixture.map().mapTiles[2][1];
        door.setType(TileTypes.WOODDOORCLOSED);
        assertTrue(findPath(1, 1, 3, 1).contains(door));
    }

    @Test
    void startAtDestinationReturnsSingleTile()
    {
        assertEquals(List.of(fixture.map().mapTiles[1][1]), findPath(1, 1, 1, 1));
    }

    private List<MapTile> findPath(int startX, int startY, int endX, int endY)
    {
        Map map = fixture.map();
        AStar.initialize(6, 6, map.mapTiles[startX][startY], map.mapTiles[endX][endY], map);
        return AStar.findPath();
    }
}
