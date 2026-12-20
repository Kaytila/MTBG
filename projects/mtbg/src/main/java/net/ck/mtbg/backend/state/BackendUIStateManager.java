package net.ck.mtbg.backend.state;

import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;

/**
 * Compatibility facade for state owned by UIStateMachine.
 */
public final class BackendUIStateManager
{
    private BackendUIStateManager()
    {
    }

    public static boolean isUIActive()
    {
        return UIStateMachine.isUiActive();
    }

    public static GameMode getGameMode()
    {
        return UIStateMachine.getGameMode();
    }

    public static void setGameMode(GameMode mode)
    {
        UIStateMachine.setGameMode(mode);
    }

    public static boolean isIdleTimerAllowed()
    {
        return UIStateMachine.isIdleTimerAllowed();
    }

    public static void applyUiState(UIState state)
    {
        UIStateMachine.setUiState(state);
    }
}
