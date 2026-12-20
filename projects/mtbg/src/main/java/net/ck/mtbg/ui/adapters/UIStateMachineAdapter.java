package net.ck.mtbg.ui.adapters;

import net.ck.mtbg.application.port.UIStatePort;
import net.ck.mtbg.backend.state.GameMode;
import net.ck.mtbg.ui.state.UIStateMachine;

public final class UIStateMachineAdapter implements UIStatePort
{
    @Override
    public GameMode getMode()
    {
        return UIStateMachine.getGameMode();
    }

    @Override
    public void setMode(GameMode mode)
    {
        UIStateMachine.setGameMode(mode);
    }

    @Override
    public boolean isUiActive()
    {
        return UIStateMachine.isUiActive();
    }
}
