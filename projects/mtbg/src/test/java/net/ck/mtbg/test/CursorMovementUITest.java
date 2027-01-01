package net.ck.mtbg.test;

import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.components.game.MapCanvas;
import net.ck.mtbg.ui.controllers.GameController;
import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import net.ck.mtbg.util.ui.WindowBuilder;
import net.ck.mtbg.util.utils.MapUtils;
import org.greenrobot.eventbus.EventBus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CursorMovementUITest
{
    private TestGameFixture fixture;
    private JFrame frame;
    private MapCanvas canvas;
    private MapCanvas originalCanvas;
    private GameController controller;
    private Robot robot;
    private Point originalMouse;
    private UIState originalState;
    private boolean originalOpen;
    private boolean originalDialog;
    private boolean originalSelection;
    private boolean originalOutside;
    private boolean originalEmpty;
    private boolean originalMissile;
    private boolean originalHit;
    private MapTile originalSelectedTile;

    @BeforeAll
    static void startGame() throws AWTException
    {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Requires a graphical display");
        Robot probe = new Robot();
        Point original = MouseInfo.getPointerInfo().getLocation();
        probe.mouseMove(10, 10);
        probe.waitForIdle();
        boolean pointerAvailable = MouseInfo.getPointerInfo().getLocation().equals(new Point(10, 10));
        probe.mouseMove(original.x, original.y);
        assumeTrue(pointerAvailable, "Mouse movement is unavailable in this desktop session");
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp() throws Exception
    {
        robot = new Robot();
        originalMouse = MouseInfo.getPointerInfo().getLocation();
        originalState = UIStateMachine.getUiState();
        originalOpen = UIStateMachine.isUiOpen();
        originalDialog = UIStateMachine.isDialogOpened();
        originalSelection = UIStateMachine.isSelectTile();
        originalOutside = UIStateMachine.isMouseOutsideOfGrid();
        originalEmpty = UIStateMachine.isMouseOnEmptyGridField();
        originalSelectedTile = UIStateMachine.getCurrentSelectedTile();
        originalMissile = TimerManager.isMissileInFlight();
        originalHit = TimerManager.isHitMissInFlight();
        originalCanvas = WindowBuilder.getGridCanvas();
        fixture = new TestGameFixture(4, 4);
        SwingUtilities.invokeAndWait(() ->
        {
            controller = new GameController();
            canvas = new MapCanvas()
            {
                @Override
                public void paintComponent(Graphics graphics)
                {
                    // This test exercises cursor movement, not map rendering.
                }
            };
            WindowBuilder.setGridCanvas(canvas);
            frame = new JFrame("Cursor movement test");
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.add(canvas);
            frame.setSize(GameConfiguration.numberOfTiles * GameConfiguration.tileSize,
                    GameConfiguration.numberOfTiles * GameConfiguration.tileSize);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            TimerManager.setMissileInFlight(false);
            TimerManager.setHitMissInFlight(false);
            UIStateMachine.setUiState(UIState.OPENED);
            UIStateMachine.setDialogOpened(false);
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setMouseOutsideOfGrid(false);
            UIStateMachine.setMouseOnEmptyGridField(false);
        });
        robot.waitForIdle();
    }

    @AfterEach
    void tearDown() throws Exception
    {
        try
        {
            SwingUtilities.invokeAndWait(() ->
            {
                if (frame != null)
                {
                    frame.dispose();
                }
                if (canvas != null && EventBus.getDefault().isRegistered(canvas))
                {
                    EventBus.getDefault().unregister(canvas);
                }
                if (controller != null && EventBus.getDefault().isRegistered(controller))
                {
                    EventBus.getDefault().unregister(controller);
                }
                WindowBuilder.setGridCanvas(originalCanvas);
            });
        }
        finally
        {
            if (fixture != null)
            {
                fixture.close();
            }
            UIStateMachine.setUiState(originalState);
            UIStateMachine.setUiOpen(originalOpen);
            UIStateMachine.setDialogOpened(originalDialog);
            UIStateMachine.setSelectTile(originalSelection);
            UIStateMachine.setMouseOutsideOfGrid(originalOutside);
            UIStateMachine.setMouseOnEmptyGridField(originalEmpty);
            UIStateMachine.setCurrentSelectedTile(originalSelectedTile);
            TimerManager.setMissileInFlight(originalMissile);
            TimerManager.setHitMissInFlight(originalHit);
            if (originalMouse != null)
            {
                robot.mouseMove(originalMouse.x, originalMouse.y);
            }
        }
    }

    @Test
    void keyboardRecoversFromEmptyMapRegionWithoutSelectedTile() throws Exception
    {
        UIStateMachine.setCurrentSelectedTile(null);
        assertInvalidStartingTile();
        controller.setCurrentAction(new GetAction());

        press(new WestAction());

        assertNear(screenCenter(0, 0), mousePosition());
        assertTrue(UIStateMachine.isSelectTile());
        assertInstanceOf(GetAction.class, controller.getCurrentAction());
    }

    @Test
    void keyboardRecentersOnPlayerEvenWhenAnotherTileWasSelected() throws Exception
    {
        UIStateMachine.setCurrentSelectedTile(fixture.map().mapTiles[2][2]);
        assertInvalidStartingTile();
        controller.setCurrentAction(new GetAction());

        press(new EastAction());

        assertNear(screenCenter(0, 0), mousePosition());
        assertTrue(UIStateMachine.isSelectTile());
    }

    @Test
    void directionalKeysMoveOneTileAndStopAtEachMapBoundary() throws Exception
    {
        record Step(Point from, AbstractKeyboardAction action, Point expected)
        {
        }
        List<Step> steps = List.of(
                new Step(new Point(1, 1), new NorthAction(), new Point(1, 0)),
                new Step(new Point(1, 1), new SouthAction(), new Point(1, 2)),
                new Step(new Point(1, 1), new WestAction(), new Point(0, 1)),
                new Step(new Point(1, 1), new EastAction(), new Point(2, 1)),
                new Step(new Point(0, 0), new NorthAction(), new Point(0, 0)),
                new Step(new Point(0, 0), new WestAction(), new Point(0, 0)),
                new Step(new Point(3, 3), new SouthAction(), new Point(3, 3)),
                new Step(new Point(3, 3), new EastAction(), new Point(3, 3)));
        controller.setCurrentAction(new GetAction());
        for (Step step : steps)
        {
            moveMouse(screenCenter(step.from().x, step.from().y));
            press(step.action());
            assertNear(screenCenter(step.expected().x, step.expected().y), mousePosition(),
                    step.action().getType().toString());
            assertTrue(UIStateMachine.isSelectTile());
        }
    }

    private void assertInvalidStartingTile()
    {
        Point player = screenCenter(0, 0);
        moveMouse(new Point(player.x - GameConfiguration.tileSize, player.y));
        Point relative = new Point(mousePosition());
        Point canvasLocation = canvas.getLocationOnScreen();
        relative.translate(-canvasLocation.x, -canvasLocation.y);
        assertNull(MapUtils.calculateMapTileUnderCursor(relative));
    }

    private Point screenCenter(int x, int y)
    {
        Point ui = MapUtils.calculateUIPositionFromMapOffset(new Point(x, y));
        Point origin = canvas.getLocationOnScreen();
        return new Point(origin.x + ui.x * GameConfiguration.tileSize + GameConfiguration.tileSize / 2,
                origin.y + ui.y * GameConfiguration.tileSize + GameConfiguration.tileSize / 2);
    }

    private void moveMouse(Point point)
    {
        robot.mouseMove(point.x, point.y);
        robot.waitForIdle();
        assertEquals(point, mousePosition(), "Could not position mouse for test");
    }

    private void press(AbstractKeyboardAction action) throws Exception
    {
        SwingUtilities.invokeAndWait(() -> controller.onMessageEvent(action));
        robot.waitForIdle();
        robot.delay(25);
        robot.waitForIdle();
    }

    private Point mousePosition()
    {
        return MouseInfo.getPointerInfo().getLocation();
    }

    private void assertNear(Point expected, Point actual)
    {
        assertNear(expected, actual, "");
    }

    private void assertNear(Point expected, Point actual, String message)
    {
        int tolerance = GameConfiguration.tileSize;
        assertTrue(Math.abs(expected.x - actual.x) <= tolerance
                        && Math.abs(expected.y - actual.y) <= tolerance,
                () -> message + " expected near " + expected + " but was " + actual);
    }
}
