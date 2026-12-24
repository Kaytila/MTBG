package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.entities.entities.Player;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.save.SaveGame;
import net.ck.mtbg.backend.save.SaveGameJsonIO;
import net.ck.mtbg.backend.save.SaveGameService;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.backend.state.GameStateMachine;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.items.ItemFactory;
import net.ck.mtbg.items.Utility;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.communication.keyboard.framework.ActionFactory;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.EastAction;
import net.ck.mtbg.util.communication.keyboard.gameactions.MoveAction;
import net.ck.mtbg.util.utils.GameUtils;
import org.greenrobot.eventbus.EventBus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SaveGameServiceTest
{
    @TempDir
    Path directory;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @Test
    void startingMapInitializesStateBeforeFirstSave() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            GameStateMachine.getCurrent().setCurrentState(null);
            game.getCurrentTurn().setGameState(null);
            fixture.map().setGameState(GameState.WORLD);
            fixture.map().setName(GameConfiguration.startMap);

            GameUtils.setStartMap();

            assertTrue(EventBus.getDefault().isRegistered(GameStateMachine.getCurrent()));
            assertEquals(fixture.map().getGameState(), GameStateMachine.getCurrent().getCurrentState());
            assertEquals(fixture.map().getGameState(), game.getCurrentTurn().getGameState());
            Path file = directory.resolve("first-save.json");
            game.saveGame(file);
            assertEquals(fixture.map().getGameState(), SaveGameJsonIO.readFromFile(file).turn().gameState());
            game.loadGame(file);
            assertEquals(GameState.WORLD, GameStateMachine.getCurrent().getCurrentState());
        }
    }

    @Test
    void npcActionsRoundTripSchedulesQueuesAndMovementIntent() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            GameStateMachine.getCurrent().setCurrentState(GameState.WORLD);
            NPC npc = fixture.track(new NPC(12, new Point(3, 3)));
            npc.setType(net.ck.mtbg.backend.entities.entities.NPCType.WARRIOR2);
            fixture.map().mapTiles[3][3].setLifeForm(npc);
            fixture.map().mapTiles[3][3].setBlocked(true);
            Schedule schedule = new Schedule(npc);
            schedule.setActive(false);
            List<KeyboardActionType> types = List.of(KeyboardActionType.MOVE, KeyboardActionType.GET,
                    KeyboardActionType.DROP, KeyboardActionType.TALK, KeyboardActionType.OPEN,
                    KeyboardActionType.SEARCH, KeyboardActionType.LOOK, KeyboardActionType.ATTACK);
            for (KeyboardActionType type : types)
            {
                var action = ActionFactory.createAction(type);
                assertEquals(type, action.getType());
                action.setGetWhere(new Point(4, 5));
                ScheduleActivity activity = new ScheduleActivity();
                activity.setStartTime(game.getGameTime());
                activity.setAction(action);
                activity.setActive(type == KeyboardActionType.MOVE);
                schedule.add(activity);
                npc.getQueuedActions().addEntry(action);
            }
            npc.setSchedule(schedule);
            MoveAction movement = new MoveAction();
            movement.setGetWhere(new Point(6, 7));
            npc.setRunningAction(movement);
            Path file = directory.resolve("npc-actions.json");
            game.saveGame(file);
            game.loadGame(file);
            NPC restored = (NPC) game.getCurrentMap().mapTiles[3][3].getLifeForm();
            try
            {
                assertFalse(restored.getSchedule().isActive());
                assertEquals(types.size(), restored.getSchedule().getActivities().size());
                assertEquals(types.size(), restored.getQueuedActions().size());
                for (int i = 0; i < types.size(); i++)
                {
                    var activity = restored.getSchedule().getActivities().get(i);
                    assertEquals(types.get(i), activity.getAction().getType());
                    assertEquals(new Point(4, 5), activity.getAction().getGetWhere());
                    assertEquals(i == 0, activity.isActive());
                    var queued = restored.getQueuedActions().getActionList().get(i);
                    assertEquals(types.get(i), queued.getType());
                    assertEquals(new Point(4, 5), queued.getGetWhere());
                }
                assertInstanceOf(MoveAction.class, restored.getRunningAction());
                assertEquals(new Point(6, 7), restored.getRunningAction().getGetWhere());
            }
            finally
            {
                if (EventBus.getDefault().isRegistered(restored))
                {
                    EventBus.getDefault().unregister(restored);
                }
            }
        }
    }

    @Test
    void roundTripRestoresWorldEquipmentDialogueSchedulesAndTime() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            GameStateMachine.getCurrent().setCurrentState(GameState.WORLD);
            NPC npc = fixture.track(new NPC(12, new Point(3, 3)));
            npc.setType(net.ck.mtbg.backend.entities.entities.NPCType.WARRIOR2);
            npc.setHealth(23);
            npc.setArmorClass(7);
            npc.setMobasks(new java.util.Hashtable<>(java.util.Map.of("name", "Guard")));
            npc.setStatic(true);
            npc.setVictim(game.getCurrentPlayer());
            npc.getQueuedActions().addEntry(new EastAction());
            Schedule schedule = new Schedule(npc);
            ScheduleActivity activity = new ScheduleActivity();
            activity.setStartTime(game.getGameTime());
            activity.setAction(new EastAction());
            activity.setActive(true);
            schedule.add(activity);
            schedule.setActive(true);
            npc.setSchedule(schedule);
            fixture.map().mapTiles[3][3].setLifeForm(npc);
            fixture.map().mapTiles[3][3].setBlocked(true);
            fixture.map().mapTiles[4][4].setType(TileTypes.WOODDOOROPEN);
            fixture.map().mapTiles[4][4].setLock(0);
            net.ck.mtbg.map.Message message = new net.ck.mtbg.map.Message();
            message.setDescription("Welcome back");
            message.setRepeat(false);
            message.setMessageType(net.ck.mtbg.map.MessageTypes.values()[0]);
            fixture.map().mapTiles[4][4].setMessage(message);
            game.getCurrentPlayer().setHealth(85);
            game.getCurrentPlayer().setMaxHealth(140);
            game.getGameTime().setCurrentHour(13);
            Utility bag = ItemFactory.createUtility(1);
            bag.setInventory(new net.ck.mtbg.backend.entities.Inventory());
            bag.setCapacity(123.5);
            Weapon first = ItemFactory.createWeapon(1);
            Weapon second = ItemFactory.createWeapon(1);
            bag.getInventory().add(first);
            bag.getInventory().add(second);
            game.getCurrentPlayer().getInventory().add(bag);
            Path file = directory.resolve("save.json");
            SaveGameService.save(game, file, "test", "Round trip");
            SaveGame original = SaveGameJsonIO.readFromFile(file);

            npc.setHealth(1);
            game.getCurrentPlayer().setHealth(2);
            fixture.map().mapTiles[4][4].setType(TileTypes.GRASS);
            SaveGameService.load(game, file, "test");
            assertNotSame(fixture.map(), game.getCurrentMap());
            assertEquals(85, game.getCurrentPlayer().getHealth());
            assertEquals(140, game.getCurrentPlayer().getMaxHealth());
            assertEquals(13, game.getGameTime().getCurrentHour());
            Utility restoredBag = (Utility) game.getCurrentPlayer().getInventory().getInventory().stream()
                    .filter(item -> item instanceof Utility && ((Utility) item).getCapacity() == 123.5)
                    .findFirst().orElseThrow();
            assertEquals(2, restoredBag.getInventory().getInventory().size());
            assertNotSame(restoredBag.getInventory().get(0), restoredBag.getInventory().get(1));
            assertEquals(TileTypes.WOODDOOROPEN, game.getCurrentMap().mapTiles[4][4].getType());
            assertEquals(0, game.getCurrentMap().mapTiles[4][4].getLock());
            assertEquals("Welcome back", game.getCurrentMap().mapTiles[4][4].getMessage().getDescription());
            NPC restored = (NPC) game.getCurrentMap().mapTiles[3][3].getLifeForm();
            assertEquals(23, restored.getHealth());
            assertEquals(7, restored.getArmorClass());
            assertTrue(restored.isStatic());
            assertEquals("Guard", restored.getMobasks().get("name"));
            assertEquals(1, restored.getQueuedActions().size());
            assertTrue(restored.getSchedule().getActivities().get(0).isActive());
            assertSame(game.getCurrentPlayer(), restored.getVictim());
            assertTrue(EventBus.getDefault().isRegistered(restored));
            assertFalse(EventBus.getDefault().isRegistered(npc));
            assertEquals(original.characters().stream().filter(c -> c.entityId().equals(original.playerEntityId()))
                            .findFirst().orElseThrow().inventoryItemIds().size(),
                    game.getCurrentPlayer().getInventory().getInventory().size()
                            + game.getCurrentPlayer().getWearEquipment().size()
                            + (game.getCurrentPlayer().getWeapon() == null ? 0 : 1));
            SaveGameService.load(game, file, "test");
            assertFalse(EventBus.getDefault().isRegistered(restored));
            for (var entity : game.getCurrentMap().getLifeForms())
            {
                if (EventBus.getDefault().isRegistered(entity))
                {
                    EventBus.getDefault().unregister(entity);
                }
            }
        }
    }

    @Test
    void invalidSaveDoesNotChangeLiveWorldOrSubscriptions() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            Player player = game.getCurrentPlayer();
            GameStateMachine.getCurrent().setCurrentState(GameState.WORLD);
            Path file = directory.resolve("bad.json");
            SaveGameService.save(game, file, "test", "test");
            String valid = Files.readString(file);
            Files.writeString(file, valid.replace("\"currentMapId\" : \"test-fixture\"",
                    "\"currentMapId\" : \"missing\""));
            assertThrows(IOException.class, () -> SaveGameService.load(game, file, "test"));
            assertSame(fixture.map(), game.getCurrentMap());
            assertSame(player, game.getCurrentPlayer());
            Files.writeString(file, valid);
            assertThrows(IOException.class, () -> SaveGameService.load(game, file, "different-content"));
            assertSame(player, game.getCurrentPlayer());
            assertThrows(IOException.class, () -> SaveGameService.load(game, directory.resolve("missing"), "test"));
            Files.writeString(file, valid.replace("\"definitionId\" : \"weapon:1\"",
                    "\"definitionId\" : \"weapon:999999\""));
            assertThrows(IOException.class, () -> SaveGameService.load(game, file, "test"));
            assertSame(player, game.getCurrentPlayer());
            assertSame(fixture.map(), game.getCurrentMap());
        }
    }

    @Test
    void gamePathOverloadsUseJsonBackend() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Game game = Game.getCurrent();
            GameStateMachine.getCurrent().setCurrentState(GameState.WORLD);
            Path file = directory.resolve("game.json");
            game.getCurrentPlayer().setHealth(77);
            game.saveGame(file);
            assertEquals(SaveGameService.CONTENT_VERSION, SaveGameJsonIO.readFromFile(file).contentVersion());
            game.getCurrentPlayer().setHealth(1);
            game.loadGame(file);
            assertEquals(77, game.getCurrentPlayer().getHealth());
        }
    }

    @Test
    void failedSavePreservesPreviousFileAndDoesNotLeaveTemporaryFiles() throws IOException
    {
        try (TestGameFixture fixture = new TestGameFixture(8, 8))
        {
            Path file = directory.resolve("save.json");
            Files.writeString(file, "previous");
            boolean before = TimerManager.isMissileInFlight();
            try
            {
                TimerManager.setMissileInFlight(true);
                assertThrows(IllegalStateException.class,
                        () -> SaveGameService.save(Game.getCurrent(), file, "test", "test"));
                assertEquals("previous", Files.readString(file));
            }
            finally
            {
                TimerManager.setMissileInFlight(before);
            }
            try (var files = Files.list(directory))
            {
                assertEquals(1, files.count());
            }
        }
    }
}
