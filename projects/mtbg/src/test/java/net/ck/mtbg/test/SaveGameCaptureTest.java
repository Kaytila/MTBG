package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.save.SaveGame;
import net.ck.mtbg.backend.save.SaveGameCapture;
import net.ck.mtbg.backend.save.SaveGameJsonIO;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.items.FurnitureItem;
import net.ck.mtbg.items.Utility;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.communication.keyboard.gameactions.EastAction;
import net.ck.mtbg.util.communication.keyboard.gameactions.MoveAction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SaveGameCaptureTest
{
    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @Test
    void capturesLiveWorldAndRoundTripsWithoutMutatingIt() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            NPC npc = fixture.track(new NPC(12, new Point(3, 3)));
            fixture.map().mapTiles[3][3].setLifeForm(npc);
            npc.setVictim(game.getCurrentPlayer());
            npc.getQueuedActions().addEntry(new EastAction());
            MoveAction move = new MoveAction();
            move.setGetWhere(new Point(5, 5));
            npc.setRunningAction(move);
            Schedule schedule = new Schedule(npc);
            ScheduleActivity activity = new ScheduleActivity();
            activity.setStartTime(game.getGameTime());
            activity.setAction(move);
            activity.setActive(true);
            schedule.add(activity);
            schedule.setActive(true);
            npc.setSchedule(schedule);
            Utility bag = new Utility();
            bag.setId(8);
            Weapon first = new Weapon();
            first.setId(9);
            Weapon second = new Weapon();
            second.setId(9);
            bag.getInventory().add(first);
            bag.getInventory().add(second);
            game.getCurrentPlayer().getInventory().add(bag);
            FurnitureItem light = new FurnitureItem();
            light.setId(4);
            light.setBurning(true);
            fixture.map().mapTiles[4][4].setFurniture(light);
            fixture.map().mapTiles[4][4].setType(TileTypes.WOODDOOROPEN);
            fixture.map().mapTiles[4][4].setDiscovered(true);
            fixture.map().mapTiles[4][4].setLock(0);

            SaveGame save = SaveGameCapture.capture(game, "content-1", "Live snapshot");
            assertEquals(save, SaveGameJsonIO.fromJson(SaveGameJsonIO.toJson(save)));
            assertEquals(2, save.characters().size());
            assertEquals(64, save.maps().get(0).tileChanges().size());
            SaveGame.ItemSaveData savedBag = save.items().stream()
                    .filter(item -> item.definitionId().equals("utility:8")).findFirst().orElseThrow();
            assertEquals(2, savedBag.containedItemIds().size());
            assertNotEquals(savedBag.containedItemIds().get(0), savedBag.containedItemIds().get(1));
            assertTrue(save.items().stream().filter(item -> item.definitionId().equals("furniture:4"))
                    .findFirst().orElseThrow().state().flags().get("burning"));
            assertEquals(1, npc.getQueuedActions().size());
            SaveGame.CharacterSaveData savedNpc = save.characters().stream()
                    .filter(character -> character.definitionId().equals("npc:12")).findFirst().orElseThrow();
            assertEquals(new SaveGame.PositionData(5, 5), savedNpc.behaviour().movementIntent().target());
            assertEquals(1, savedNpc.behaviour().queuedActions().size());
            assertTrue(savedNpc.behaviour().schedule().activities().get(0).active());
            assertEquals(save.playerEntityId(), savedNpc.behaviour().victimEntityId());
            assertSame(npc, fixture.map().mapTiles[3][3].getLifeForm());

            light.setBurning(false);
            npc.setHealth(1);
            assertTrue(save.items().stream().filter(item -> item.definitionId().equals("furniture:4"))
                    .findFirst().orElseThrow().state().flags().get("burning"));
            assertNotEquals(1, save.characters().stream().filter(character -> character.definitionId().equals("npc:12"))
                    .findFirst().orElseThrow().health());
        }
    }

    @Test
    void capturesInactiveChildMapAndRejectsDuplicateMapNames()
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            net.ck.mtbg.map.Map child = new net.ck.mtbg.map.Map();
            child.setName("child");
            child.mapTiles = new net.ck.mtbg.map.MapTile[0][0];
            fixture.map().setChildMaps(new java.util.ArrayList<>(java.util.List.of(child)));
            SaveGame save = SaveGameCapture.capture(Game.getCurrent(), "1", "test");
            assertEquals(2, save.maps().size());
            assertEquals("child", save.maps().get(1).mapId());
            child.setName(fixture.map().getName());
            assertThrows(IllegalStateException.class,
                    () -> SaveGameCapture.capture(Game.getCurrent(), "1", "test"));
        }
    }

    @Test
    void rejectsCyclesAndUnrepresentablePlayerQueue()
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            game.getCurrentPlayer().getQueuedActions().addEntry(new EastAction());
            assertThrows(IllegalStateException.class, () -> SaveGameCapture.capture(game, "1", "test"));
            game.getCurrentPlayer().getQueuedActions().clear();
            Utility bag = new Utility();
            bag.getInventory().add(bag);
            game.getCurrentPlayer().getInventory().add(bag);
            assertThrows(IllegalStateException.class, () -> SaveGameCapture.capture(game, "1", "test"));
        }
    }

    @Test
    void rejectsAnimationInProgress()
    {
        boolean original = TimerManager.isMissileInFlight();
        try
        {
            TimerManager.setMissileInFlight(true);
            assertThrows(IllegalStateException.class,
                    () -> SaveGameCapture.capture(Game.getCurrent(), "1", "test"));
        }
        finally
        {
            TimerManager.setMissileInFlight(original);
        }
    }
}
