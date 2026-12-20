package net.ck.mtbg.ui.state;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.state.GameMode;
import net.ck.mtbg.map.MapTile;

import java.awt.*;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;

/**
 * In order to make Controller more of what it is - listener and action caller
 * it shall be stateless - the state needs to go here into State machine.
 */
@Getter
@Setter
@Log4j2
public class UIStateMachine
{
    private static final Set<Object> openDialogs = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * select Tile is being used whenever - the game shall pause - the cursor shall switch to cross-hairs.
     * this is always used for two-step actions.
     */
    private static boolean selectTile;

    /**
     * is a Dialog open?
     */
    private static boolean dialogOpened;
    /**
     * is the UI open? has it finished opening?
     */
    @Getter
    @Setter
    private static volatile boolean uiOpen;

    /**
     * when the mouse is in the grid, store the mouse position
     * no need to request it from the Toolkit again and again.
     */
    @Getter
    @Setter
    private static Point currentMousePosition;

    /**
     * store always what tile is currently selected or would be selected.
     * this applies to all 2-step actions.
     */
    @Getter
    @Setter
    private static MapTile currentSelectedTile;
    /**
     * what state is the ui in?
     * opened, deactivated ...
     */
    private static volatile UIState uiState = UIState.CLOSED;

    /**
     * is the animation running whether an attackc has hit or not?
     */
    @Getter
    @Setter
    private static boolean hitAnimationRunning;


    /**
     * is the mouse outside of the grid?
     * used for centering on player to make the mouse ways shorter
     */
    @Getter
    @Setter
    private static boolean mouseOutsideOfGrid;

    /**
     * what is the last mouse position to be able to jump back
     */
    @Getter
    @Setter
    private static Point lastMousePosition;


    /**
     * is the mouse on an empty grid field meaning that it is a black field because it is the edge of the map
     */
    @Getter
    @Setter
    private static boolean mouseOnEmptyGridField;

    public static UIState getUiState()
    {
        return uiState;
    }

    public static synchronized void setUiState(UIState state)
    {
        uiState = Objects.requireNonNull(state, "state");
        if (state == UIState.CLOSED)
        {
            uiOpen = false;
            dialogOpened = false;
            openDialogs.clear();
            selectTile = false;
        }
    }

    public static synchronized boolean isSelectTile()
    {
        return selectTile;
    }

    public static synchronized void setSelectTile(boolean select)
    {
        selectTile = select;
    }

    public static synchronized boolean isDialogOpened()
    {
        return dialogOpened || !openDialogs.isEmpty();
    }

    public static synchronized void setDialogOpened(boolean open)
    {
        dialogOpened = open;
    }

    public static synchronized void registerDialog(Object dialog)
    {
        openDialogs.add(Objects.requireNonNull(dialog, "dialog"));
    }

    public static synchronized void unregisterDialog(Object dialog)
    {
        openDialogs.remove(Objects.requireNonNull(dialog, "dialog"));
    }

    public static boolean isUiActive()
    {
        UIState state = uiState;
        return state == UIState.OPENED || state == UIState.ACTIVATED || state == UIState.DEICONIFIED;
    }

    public static synchronized GameMode getGameMode()
    {
        UIState state = uiState;
        if (state == UIState.CLOSED)
        {
            return GameMode.CLOSED;
        }
        if (state == UIState.ICONIFIED)
        {
            return GameMode.UI_PAUSED;
        }
        if (isDialogOpened())
        {
            return GameMode.DIALOG;
        }
        switch (state)
        {
            case OPENED:
            case ACTIVATED:
            case DEICONIFIED:
                return GameMode.GAMEPLAY;
            case OVERLAY:
                return GameMode.OVERLAY;
            case CUTSCENE:
                return GameMode.CUTSCENE;
            case DEACTIVATED:
                return GameMode.UI_PAUSED;
            case TITLE:
            case CHARACTEREDITOR:
            case CREDITS:
            case OPTIONS:
                return GameMode.TITLE;
            default:
                throw new IllegalStateException("Unhandled UI state: " + state);
        }
    }

    public static synchronized void setGameMode(GameMode mode)
    {
        switch (Objects.requireNonNull(mode, "mode"))
        {
            case GAMEPLAY:
                setDialogOpened(false);
                setUiState(UIState.OPENED);
                break;
            case DIALOG:
                setUiState(UIState.OPENED);
                setDialogOpened(true);
                break;
            case OVERLAY:
                setUiState(UIState.OVERLAY);
                break;
            case CUTSCENE:
                setUiState(UIState.CUTSCENE);
                break;
            case UI_PAUSED:
                setUiState(UIState.ICONIFIED);
                break;
            case TITLE:
                setUiState(UIState.TITLE);
                break;
            case CLOSED:
                setUiState(UIState.CLOSED);
                break;
        }
    }

    public static synchronized boolean isIdleTimerAllowed()
    {
        return getGameMode() == GameMode.GAMEPLAY && !selectTile;
    }
}
