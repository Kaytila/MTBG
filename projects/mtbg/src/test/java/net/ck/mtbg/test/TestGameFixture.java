package net.ck.mtbg.test;

import net.ck.mtbg.backend.actions.PlayerAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.entities.entities.Player;
import net.ck.mtbg.backend.game.Turn;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.backend.state.GameStateMachine;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import org.greenrobot.eventbus.EventBus;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

final class TestGameFixture implements AutoCloseable
{
    private final Game game = Game.getCurrent();
    private final ArrayList<Map> originalMaps = game.getMaps();
    private final Map originalMap = game.getCurrentMap();
    private final Player originalPlayer = game.getCurrentPlayer();
    private final GameTime originalTime = game.getGameTime();
    private final int originalTurnNumber = game.getTurnNumber();
    private final Turn originalTurn = game.getCurrentTurn();
    private final ArrayList<Turn> originalTurns = game.getTurns();
    private final boolean originalPlayerMovedTwice = game.isPlayerMovedTwice();
    private final boolean originalNextTurn = game.isNextTurn();
    private final boolean originalNpcAction = game.isNpcAction();
    private final Point originalPlayerPositionAtTurnStart = game.getPlayerMapPositionAtTurnStart();
    private final PlayerAction originalPlayerAction = game.getPlayerAction();
    private final GameState originalState = GameStateMachine.getCurrent().getCurrentState();
    private final ArrayList<NPC> npcs = new ArrayList<>();
    private final Map map;

    TestGameFixture(int width, int height)
    {
        map = new Map();
        map.setName("test-fixture");
        map.setSize(new Point(width, height));
        map.mapTiles = new MapTile[width][height];
        for (int x = 0; x < width; x++)
        {
            for (int y = 0; y < height; y++)
            {
                MapTile tile = new MapTile(x, y);
                tile.setMapPosition(new Point(x, y));
                tile.setType(TileTypes.GRASS);
                tile.setBlocked(false);
                map.mapTiles[x][y] = tile;
            }
        }
        game.setMaps(new ArrayList<>(List.of(map)));
        game.setCurrentMap(map);
        game.setCurrentPlayer(new Player(0));
        game.getCurrentPlayer().setHealth(100);
        game.addPlayers(new Point(0, 0));
        game.setGameTime(new GameTime());
        game.setTurns(new ArrayList<>(originalTurns));
        Turn turn = new Turn(originalTurn.getTurnNumber());
        turn.setGameState(originalTurn.getGameState());
        game.setCurrentTurn(turn);
    }

    Map map()
    {
        return map;
    }

    NPC track(NPC npc)
    {
        npcs.add(npc);
        return npc;
    }

    @Override
    public void close()
    {
        for (var lifeForm : map.getLifeForms())
        {
            if (lifeForm != game.getCurrentPlayer() && EventBus.getDefault().isRegistered(lifeForm))
            {
                EventBus.getDefault().unregister(lifeForm);
            }
            for (NPC npc : npcs)
            {
                if (EventBus.getDefault().isRegistered(npc))
                {
                    EventBus.getDefault().unregister(npc);
                }
            }
        }
        game.setMaps(originalMaps);
        game.setCurrentMap(originalMap);
        game.setCurrentPlayer(originalPlayer);
        game.setGameTime(originalTime);
        game.setTurnNumber(originalTurnNumber);
        game.setCurrentTurn(originalTurn);
        game.setTurns(originalTurns);
        game.setPlayerMovedTwice(originalPlayerMovedTwice);
        game.setNextTurn(originalNextTurn);
        game.setNpcAction(originalNpcAction);
        game.setPlayerMapPositionAtTurnStart(originalPlayerPositionAtTurnStart);
        game.setPlayerAction(originalPlayerAction);
        GameStateMachine.getCurrent().setCurrentState(originalState);
    }
}
