package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.save.SaveGameService;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.backend.state.GameStateMachine;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.backend.time.IdleTimer;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.controllers.GameController;
import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.keyboard.gameactions.LookAction;
import net.ck.mtbg.util.utils.CursorUtils;
import org.greenrobot.eventbus.EventBus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SaveLoadUITest
{
    @TempDir
    Path directory;
    private TestGameFixture fixture;
    private RecordingController controller;
    private UIState originalState;
    private boolean originalOpen;
    private IdleTimer originalIdle;
    private Cursor originalCursor;

    @BeforeAll
    static void bootstrap()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        originalState = UIStateMachine.getUiState();
        originalOpen = UIStateMachine.isUiOpen();
        originalIdle = TimerManager.getIdleTimer();
        originalCursor = CursorUtils.getCursor();
        fixture = new TestGameFixture(8, 8);
        GameStateMachine.getCurrent().setCurrentState(GameState.WORLD);
        UIStateMachine.setUiState(UIState.OPENED);
        UIStateMachine.setDialogOpened(false);
        UIStateMachine.setSelectTile(false);
        UIStateMachine.setCurrentSelectedTile(null);
        TimerManager.setIdleTimer(new IdleTimer(60_000, event ->
        {
        }));
        controller = new RecordingController();
    }

    @AfterEach
    void tearDown()
    {
        TimerManager.getIdleTimer().stop();
        TimerManager.setIdleTimer(originalIdle);
        EventBus.getDefault().unregister(controller);
        fixture.close();
        UIStateMachine.setUiState(originalState);
        UIStateMachine.setUiOpen(originalOpen);
        UIStateMachine.setDialogOpened(false);
        UIStateMachine.setSelectTile(false);
        UIStateMachine.setCurrentSelectedTile(null);
        CursorUtils.setCursor(originalCursor);
    }

    @Test
    void savingAndLoadingReportsSuccessAndClearsStaleTargeting() throws Exception
    {
        Path file = directory.resolve("game.json");
        Game game = Game.getCurrent();
        game.getCurrentPlayer().setHealth(77);
        TimerManager.getIdleTimer().start();
        assertTrue(controller.saveGame(file));
        assertTrue(TimerManager.getIdleTimer().isRunning());
        assertFalse(controller.error);
        assertTrue(controller.message.contains("saved to"));
        assertTrue(Files.exists(file));

        game.getCurrentPlayer().setHealth(1);
        controller.setCurrentAction(new LookAction());
        controller.setCurrentItemInHand(game.getCurrentPlayer().getWeapon());
        controller.setCurrentSpellInHand(new net.ck.mtbg.backend.entities.skills.AbstractSpell());
        controller.setMousePressed(true);
        controller.setMovementForSelectTile(true);
        UIStateMachine.setSelectTile(true);
        UIStateMachine.setCurrentSelectedTile(fixture.map().mapTiles[2][2]);
        assertTrue(controller.loadGame(file));
        assertEquals(77, game.getCurrentPlayer().getHealth());
        assertNull(controller.getCurrentAction());
        assertNull(controller.getCurrentItemInHand());
        assertNull(controller.getCurrentSpellInHand());
        assertFalse(controller.isMousePressed());
        assertFalse(controller.isMovementForSelectTile());
        assertFalse(UIStateMachine.isSelectTile());
        assertNull(UIStateMachine.getCurrentSelectedTile());
        assertEquals(Cursor.DEFAULT_CURSOR, CursorUtils.getCursor().getType());
        assertTrue(TimerManager.getIdleTimer().isRunning());
        assertFalse(UIStateMachine.isDialogOpened());
        assertTrue(controller.message.contains("loaded from"));
    }

    @Test
    void failedLoadKeepsWorldAndSelectionAndRestoresIdleTimer()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        var tile = fixture.map().mapTiles[2][2];
        UIStateMachine.setCurrentSelectedTile(tile);
        TimerManager.getIdleTimer().start();
        assertFalse(controller.loadGame(directory.resolve("missing.json")));
        assertTrue(controller.error);
        assertTrue(controller.message.contains("Could not load game"));
        assertSame(player, Game.getCurrent().getCurrentPlayer());
        assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
        assertSame(tile, UIStateMachine.getCurrentSelectedTile());
        assertTrue(TimerManager.getIdleTimer().isRunning());
        assertFalse(UIStateMachine.isDialogOpened());
    }

    @Test
    void busySaveReportsFailureInsteadOfSilentlyIgnoringClick()
    {
        boolean original = TimerManager.isMissileInFlight();
        try
        {
            TimerManager.setMissileInFlight(true);
            assertFalse(controller.saveGame(directory.resolve("game.json")));
            assertTrue(controller.error);
            assertFalse(Files.exists(directory.resolve("game.json")));
        }
        finally
        {
            TimerManager.setMissileInFlight(original);
        }
    }

    @Test
    void openDialogPreventsReplacingItsInventoryModel()
    {
        UIStateMachine.setDialogOpened(true);
        assertFalse(controller.loadGame(directory.resolve("game.json")));
        assertTrue(controller.error);
        assertTrue(controller.message.startsWith("Close the open dialog"));
        assertTrue(UIStateMachine.isDialogOpened());
    }

    @Test
    void titleLoadOnlyOpensGameAfterSuccessfulRestoration() throws Exception
    {
        UIStateMachine.setUiState(UIState.TITLE);
        Path file = directory.resolve("game.json");
        Game.getCurrent().saveGame(file);
        controller.loadGameFromTitle(directory.resolve("missing.json"));
        assertFalse(controller.opened);
        controller.loadGameFromTitle(file);
        assertTrue(controller.opened);
        assertFalse(TimerManager.getIdleTimer().isRunning());
    }

    @Test
    void buttonsRouteToDefaultSlotEvenWhenInputIsBlocked()
    {
        RoutingController routing = new RoutingController();
        boolean original = TimerManager.isHitMissInFlight();
        try
        {
            TimerManager.setHitMissInFlight(true);
            routing.actionPerformed(new ActionEvent(this, 0, "Save"));
            assertEquals(SaveGameService.DEFAULT_PATH, routing.saved);
            routing.actionPerformed(new ActionEvent(this, 0, "Load"));
            assertEquals(SaveGameService.DEFAULT_PATH, routing.loaded);
        }
        finally
        {
            TimerManager.setHitMissInFlight(original);
            EventBus.getDefault().unregister(routing);
        }
    }

    private static class RecordingController extends GameController
    {
        String message;
        boolean error;
        boolean opened;

        @Override
        protected void showSaveLoadMessage(String message, boolean error)
        {
            this.message = message;
            this.error = error;
            assertFalse(TimerManager.getIdleTimer().isRunning());
        }

        @Override
        protected void openLoadedGame()
        {
            opened = true;
        }
    }

    private static class RoutingController extends GameController
    {
        Path saved;
        Path loaded;

        @Override
        public boolean saveGame(Path path)
        {
            saved = path;
            return true;
        }

        @Override
        public boolean loadGame(Path path)
        {
            loaded = path;
            return true;
        }
    }
}
