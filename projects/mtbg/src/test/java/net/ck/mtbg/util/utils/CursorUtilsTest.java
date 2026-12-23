package net.ck.mtbg.util.utils;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CursorUtilsTest
{
    private static final Point CANVAS = new Point(50, 80);
    private final List<Point> moves = new ArrayList<>();
    private final AtomicInteger recentered = new AtomicInteger();
    private Map originalMap;
    private Point originalPosition;
    private MapTile originalSelection;
    private Map map;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    private static Point relativeCenter(int mapX, int mapY)
    {
        Point ui = MapUtils.calculateUIPositionFromMapOffset(new Point(mapX, mapY));
        return new Point(ui.x * GameConfiguration.tileSize + GameConfiguration.tileSize / 2,
                ui.y * GameConfiguration.tileSize + GameConfiguration.tileSize / 2);
    }

    @BeforeEach
    void setUp()
    {
        Game game = Game.getCurrent();
        originalMap = game.getCurrentMap();
        originalPosition = game.getCurrentPlayer().getMapPosition();
        originalSelection = UIStateMachine.getCurrentSelectedTile();
        map = new Map();
        map.setSize(new Point(4, 4));
        map.mapTiles = new MapTile[4][4];
        for (int x = 0; x < 4; x++)
        {
            for (int y = 0; y < 4; y++)
            {
                map.mapTiles[x][y] = new MapTile(x, y);
                map.mapTiles[x][y].setMapPosition(new Point(x, y));
            }
        }
        game.setCurrentMap(map);
        game.getCurrentPlayer().setMapPosition(new Point(0, 0));
    }

    @AfterEach
    void tearDown()
    {
        Game.getCurrent().getCurrentPlayer().setMapPosition(originalPosition);
        Game.getCurrent().setCurrentMap(originalMap);
        UIStateMachine.setCurrentSelectedTile(originalSelection);
    }

    @Test
    void invalidCursorPositionRecentersWithOrWithoutPreviousSelection()
    {
        Point invalid = relativeCenter(-1, 0);
        assertNull(MapUtils.calculateMapTileUnderCursor(invalid));
        for (MapTile selected : new MapTile[]{null, map.mapTiles[2][2]})
        {
            UIStateMachine.setCurrentSelectedTile(selected);
            CursorUtils.moveCursorByOneTile(new WestAction(), invalid, () -> CANVAS,
                    moves::add, recentered::incrementAndGet);
            assertSame(selected, UIStateMachine.getCurrentSelectedTile());
        }
        assertEquals(2, recentered.get());
        assertTrue(moves.isEmpty());
    }

    @Test
    void movesOneTileInEachDirectionFromValidPosition()
    {
        record Step(AbstractKeyboardAction action, Point expected)
        {
        }
        for (Step step : List.of(
                new Step(new NorthAction(), new Point(1, 0)),
                new Step(new SouthAction(), new Point(1, 2)),
                new Step(new WestAction(), new Point(0, 1)),
                new Step(new EastAction(), new Point(2, 1))))
        {
            moves.clear();
            CursorUtils.moveCursorByOneTile(step.action(), relativeCenter(1, 1), () -> CANVAS,
                    moves::add, recentered::incrementAndGet);
            Point expected = relativeCenter(step.expected().x, step.expected().y);
            expected.translate(CANVAS.x, CANVAS.y);
            assertEquals(List.of(expected), moves, step.action().getType().toString());
        }
        assertEquals(0, recentered.get());
    }

    @Test
    void ignoresMovementOutwardAtEveryMapEdge()
    {
        record Step(Point position, AbstractKeyboardAction action)
        {
        }
        for (Step step : List.of(
                new Step(new Point(0, 0), new NorthAction()),
                new Step(new Point(0, 0), new WestAction()),
                new Step(new Point(3, 3), new SouthAction()),
                new Step(new Point(3, 3), new EastAction())))
        {
            CursorUtils.moveCursorByOneTile(step.action(), relativeCenter(step.position().x, step.position().y),
                    () -> CANVAS, moves::add, recentered::incrementAndGet);
            assertTrue(moves.isEmpty(), step.action().getType().toString());
            assertEquals(0, recentered.get());
        }
    }
}
