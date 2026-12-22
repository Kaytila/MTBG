package net.ck.mtbg.test;

import net.ck.mtbg.backend.actions.PlayerAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.communication.keyboard.gameactions.NorthAction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldWrapTest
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
        fixture.map().setWrapping(true);
    }

    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    @Test
    void northEdgeCurrentlyDoesNotWrap()
    {
        Game.getCurrent().getCurrentPlayer().doAction(new PlayerAction(new NorthAction()));
        assertEquals(new Point(0, 0), Game.getCurrent().getCurrentPlayer().getMapPosition());
    }

}
