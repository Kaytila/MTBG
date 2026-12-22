package net.ck.mtbg.test;

import net.ck.mtbg.backend.state.BackendUIStateManager;
import net.ck.mtbg.backend.state.GameMode;
import net.ck.mtbg.backend.time.IdleTimer;
import net.ck.mtbg.ui.adapters.UIStateMachineAdapter;
import net.ck.mtbg.ui.dialogs.DialogFactory;
import net.ck.mtbg.ui.highlighting.HighlightTimer;
import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UIStateMachineTest
{
    private UIState originalState;
    private boolean originalOpen;
    private boolean originalDialog;
    private boolean originalSelection;

    @BeforeEach
    void saveState()
    {
        originalState = UIStateMachine.getUiState();
        originalOpen = UIStateMachine.isUiOpen();
        originalDialog = UIStateMachine.isDialogOpened();
        originalSelection = UIStateMachine.isSelectTile();
        UIStateMachine.setUiState(UIState.CLOSED);
    }

    @AfterEach
    void resetState()
    {
        UIStateMachine.setUiState(originalState);
        UIStateMachine.setUiOpen(originalOpen);
        UIStateMachine.setDialogOpened(originalDialog);
        UIStateMachine.setSelectTile(originalSelection);
    }

    @Test
    void backendAndAdapterDeriveStateFromUiStateMachine()
    {
        UIStateMachineAdapter adapter = new UIStateMachineAdapter();
        for (UIState state : UIState.values())
        {
            UIStateMachine.setUiState(state);
            boolean active = state == UIState.OPENED || state == UIState.ACTIVATED || state == UIState.DEICONIFIED;
            GameMode expected = switch (state)
            {
                case OPENED, ACTIVATED, DEICONIFIED -> GameMode.GAMEPLAY;
                case DEACTIVATED, ICONIFIED -> GameMode.UI_PAUSED;
                case CLOSED -> GameMode.CLOSED;
                case CUTSCENE -> GameMode.CUTSCENE;
                case OVERLAY -> GameMode.OVERLAY;
                case TITLE, CHARACTEREDITOR, CREDITS, OPTIONS -> GameMode.TITLE;
            };
            assertEquals(active, UIStateMachine.isUiActive(), state.toString());
            assertEquals(active, BackendUIStateManager.isUIActive(), state.toString());
            assertEquals(expected, BackendUIStateManager.getGameMode(), state.toString());
            assertEquals(expected, adapter.getMode(), state.toString());
        }
    }

    @Test
    void dialogAndSelectionBlockIdleActionsAcrossFocusChanges()
    {
        UIStateMachine.setUiState(UIState.OPENED);
        assertTrue(BackendUIStateManager.isIdleTimerAllowed());

        UIStateMachine.setSelectTile(true);
        assertFalse(BackendUIStateManager.isIdleTimerAllowed());
        UIStateMachine.setSelectTile(false);

        UIStateMachine.setDialogOpened(true);
        UIStateMachine.setUiState(UIState.DEACTIVATED);
        assertEquals(GameMode.DIALOG, BackendUIStateManager.getGameMode());
        UIStateMachine.setUiState(UIState.ACTIVATED);
        assertEquals(GameMode.DIALOG, BackendUIStateManager.getGameMode());
        assertFalse(BackendUIStateManager.isIdleTimerAllowed());
        UIStateMachine.setUiState(UIState.ICONIFIED);
        assertEquals(GameMode.UI_PAUSED, BackendUIStateManager.getGameMode());
        UIStateMachine.setUiState(UIState.DEICONIFIED);
        assertEquals(GameMode.DIALOG, BackendUIStateManager.getGameMode());
        UIStateMachine.setDialogOpened(false);
        assertTrue(BackendUIStateManager.isIdleTimerAllowed());
    }

    @Test
    void modeAdapterAndClosingStateAreConsistent()
    {
        UIStateMachineAdapter adapter = new UIStateMachineAdapter();
        adapter.setMode(GameMode.DIALOG);
        assertEquals(GameMode.DIALOG, adapter.getMode());
        adapter.setMode(GameMode.GAMEPLAY);
        assertEquals(GameMode.GAMEPLAY, adapter.getMode());
        assertFalse(UIStateMachine.isDialogOpened());

        UIStateMachine.setUiOpen(true);
        UIStateMachine.setSelectTile(true);
        adapter.setMode(GameMode.CLOSED);
        assertFalse(UIStateMachine.isUiOpen());
        assertFalse(UIStateMachine.isSelectTile());
        assertEquals(GameMode.CLOSED, adapter.getMode());
    }

    @Test
    void failedDialogCreationClearsDialogState()
    {
        UIStateMachine.setUiState(UIState.OPENED);
        assertThrows(IllegalArgumentException.class,
                () -> DialogFactory.createDialog(null, "unknown", false, null, null, null));
        assertFalse(UIStateMachine.isDialogOpened());
        assertEquals(GameMode.GAMEPLAY, BackendUIStateManager.getGameMode());
    }

    @Test
    void nestedDialogRegistrationsDoNotClearEachOther()
    {
        UIStateMachine.setUiState(UIState.OPENED);
        Object parent = new Object();
        Object child = new Object();
        UIStateMachine.registerDialog(parent);
        UIStateMachine.registerDialog(parent);
        UIStateMachine.registerDialog(child);
        UIStateMachine.setDialogOpened(false);
        UIStateMachine.unregisterDialog(child);
        assertTrue(UIStateMachine.isDialogOpened());
        assertEquals(GameMode.DIALOG, UIStateMachine.getGameMode());
        UIStateMachine.unregisterDialog(parent);
        assertFalse(UIStateMachine.isDialogOpened());
        assertEquals(GameMode.GAMEPLAY, UIStateMachine.getGameMode());
    }

    @Test
    void closingUiClearsRegisteredDialogs()
    {
        UIStateMachine.registerDialog(new Object());
        UIStateMachine.setUiState(UIState.CLOSED);
        UIStateMachine.setUiState(UIState.OPENED);
        assertFalse(UIStateMachine.isDialogOpened());
    }

    @Test
    void pausedTimersDoNotStart()
    {
        IdleTimer idle = new IdleTimer(1000, e ->
        {
        });
        HighlightTimer highlight = new HighlightTimer(1000, e ->
        {
        });
        idle.setPaused(true);
        highlight.setPaused(true);
        try
        {
            idle.start();
            highlight.start();
            assertFalse(idle.isRunning());
            assertFalse(highlight.isRunning());
        }
        finally
        {
            idle.stop();
            highlight.stop();
        }
    }
}
