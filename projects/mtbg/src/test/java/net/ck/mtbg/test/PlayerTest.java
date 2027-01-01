package net.ck.mtbg.test;

import net.ck.mtbg.backend.actions.PlayerAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.*;
import net.ck.mtbg.backend.entities.skills.AbstractSpell;
import net.ck.mtbg.backend.state.ItemManager;
import net.ck.mtbg.items.FurnitureItem;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.communication.graphics.AdvanceTurnEvent;
import net.ck.mtbg.util.communication.graphics.AnimatedRepresentationChanged;
import net.ck.mtbg.util.communication.graphics.PlayerPositionChanged;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

public class PlayerTest
{
    private TestGameFixture fixture;
    private Player player;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        fixture = new TestGameFixture(8, 8);
        player = Game.getCurrent().getCurrentPlayer();
    }

    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    @Test
    void constructorInitializesPlayerIdentityAndStartingAbilities()
    {
        assertTrue(player.isPlayer());
        assertEquals(NPCType.PLAYER, player.getType());
        assertTrue(player.isLightSource());
        assertEquals(4, player.getLightRange());
        assertEquals(10, player.getAttributes().get(AttributeTypes.STRENGTH).getValue());
        assertEquals(20, player.getAttributes().get(AttributeTypes.DEXTERITY).getValue());
        assertEquals(10, player.getAttributes().get(AttributeTypes.INTELLIGENCE).getValue());
        assertEquals(10, player.getAttributes().get(AttributeTypes.CONSTITUTION).getValue());
        assertEquals(List.of("Fireball", "Heal", "Resurrection"),
                player.getSpells().stream().map(AbstractSpell::getName).toList());
        assertEquals(3, player.getSkills().size());
        assertNotNull(player.getQueuedActions());
        assertTrue(player.getQueuedActions().isEmpty());
    }

    @Test
    void movesInAllDirectionsAndUpdatesTileOccupancy()
    {
        placePlayer(3, 3);
        List<Supplier<AbstractKeyboardAction>> directions = List.of(
                NorthAction::new, EastAction::new, SouthAction::new, WestAction::new);
        Point[] destinations = {new Point(3, 2), new Point(4, 2), new Point(4, 3), new Point(3, 3)};

        for (int i = 0; i < directions.size(); i++)
        {
            Point from = new Point(player.getMapPosition());
            PlayerAction action = new PlayerAction(directions.get(i).get());
            player.doAction(action);
            assertTrue(action.isSuccess());
            assertEquals(destinations[i], player.getMapPosition());
            assertNull(fixture.map().mapTiles[from.x][from.y].getLifeForm());
            assertFalse(fixture.map().mapTiles[from.x][from.y].isBlocked());
            assertSame(player, fixture.map().mapTiles[destinations[i].x][destinations[i].y].getLifeForm());
            assertTrue(fixture.map().mapTiles[destinations[i].x][destinations[i].y].isBlocked());
        }
    }

    @Test
    void blockedTilesAndAllMapEdgesPreventMovement()
    {
        Point[] starts = {new Point(0, 0), new Point(7, 0), new Point(7, 7), new Point(0, 7)};
        List<Supplier<AbstractKeyboardAction>> directions = List.of(
                NorthAction::new, EastAction::new, SouthAction::new, WestAction::new);
        for (int i = 0; i < starts.length; i++)
        {
            placePlayer(starts[i].x, starts[i].y);
            PlayerAction action = new PlayerAction(directions.get(i).get());
            player.doAction(action);
            assertFalse(action.isSuccess());
            assertEquals(starts[i], player.getMapPosition());
            assertSame(player, fixture.map().mapTiles[starts[i].x][starts[i].y].getLifeForm());
        }

        Point[] blockedTiles = {new Point(3, 2), new Point(4, 3), new Point(3, 4), new Point(2, 3)};
        for (int i = 0; i < directions.size(); i++)
        {
            placePlayer(3, 3);
            Point target = blockedTiles[i];
            fixture.map().mapTiles[target.x][target.y].setBlocked(true);
            PlayerAction blocked = new PlayerAction(directions.get(i).get());
            player.doAction(blocked);
            assertFalse(blocked.isSuccess());
            assertEquals(new Point(3, 3), player.getMapPosition());
            assertSame(player, fixture.map().mapTiles[3][3].getLifeForm());
            fixture.map().mapTiles[target.x][target.y].setBlocked(false);
        }
    }

    @Test
    void mapWrappingFlagDoesNotAllowOutOfBoundsMovement()
    {
        fixture.map().setWrapping(true);
        placePlayer(0, 0);
        for (AbstractKeyboardAction direction : List.of(new NorthAction(), new WestAction()))
        {
            PlayerAction action = new PlayerAction(direction);
            player.doAction(action);
            assertFalse(action.isSuccess());
            assertEquals(new Point(0, 0), player.getMapPosition());
            assertSame(player, fixture.map().mapTiles[0][0].getLifeForm());
        }
    }

    @Test
    void opensAndClosesEachDoorType()
    {
        TileTypes[][] doors = {
                {TileTypes.WOODDOORCLOSED, TileTypes.WOODDOOROPEN},
                {TileTypes.STONEDOORCLOSED, TileTypes.STONEDOOROPEN},
                {TileTypes.GATECLOSED, TileTypes.GATEOPEN}
        };
        MapTile tile = fixture.map().mapTiles[1][0];
        for (TileTypes[] pair : doors)
        {
            tile.setType(pair[0]);
            PlayerAction open = actionForTile(new OpenAction(), tile);
            player.doAction(open);
            assertTrue(open.isSuccess());
            assertEquals(pair[1], tile.getType());
            PlayerAction close = actionForTile(new OpenAction(), tile);
            player.doAction(close);
            assertTrue(close.isSuccess());
            assertEquals(pair[0], tile.getType());
        }
    }

    @Test
    void lockedAndNonDoorTilesCannotBeOpened()
    {
        MapTile tile = fixture.map().mapTiles[1][0];
        tile.setType(TileTypes.WOODDOORCLOSED);
        tile.setLock(1);
        PlayerAction locked = actionForTile(new OpenAction(), tile);
        player.doAction(locked);
        assertFalse(locked.isSuccess());
        assertEquals(TileTypes.WOODDOORCLOSED, tile.getType());

        tile.setLock(null);
        tile.setType(TileTypes.GRASS);
        PlayerAction nonDoor = actionForTile(new OpenAction(), tile);
        player.doAction(nonDoor);
        assertFalse(nonDoor.isSuccess());
        assertEquals(TileTypes.GRASS, tile.getType());
    }

    @Test
    void jimmyUnlocksLockedDoorAndRejectsOpenOrNonDoorTiles()
    {
        MapTile tile = fixture.map().mapTiles[1][0];
        tile.setType(TileTypes.STONEDOORCLOSED);
        tile.setLock(7);
        PlayerAction unlock = actionForTile(new JimmyAction(), tile);
        player.doAction(unlock);
        assertTrue(unlock.isSuccess());
        assertNull(tile.getLock());

        tile.setType(TileTypes.STONEDOOROPEN);
        tile.setLock(7);
        PlayerAction openDoor = actionForTile(new JimmyAction(), tile);
        player.doAction(openDoor);
        assertFalse(openDoor.isSuccess());
        assertEquals(7, tile.getLock());

        tile.setType(TileTypes.GRASS);
        tile.setLock(null);
        PlayerAction nonDoor = actionForTile(new JimmyAction(), tile);
        player.doAction(nonDoor);
        assertFalse(nonDoor.isSuccess());
        assertNull(tile.getLock());
    }

    @Test
    void jimmyWithNoTargetDoesNotChangeTheMap()
    {
        PlayerAction action = new PlayerAction(new JimmyAction());
        player.doAction(action);
        assertFalse(action.isSuccess());
        assertSame(player, fixture.map().mapTiles[0][0].getLifeForm());
    }

    @Test
    void wieldingRequiresInventoryAndAnEmptyWeaponSlot()
    {
        Weapon first = new Weapon(ItemManager.getWeaponList().get(2));
        Weapon second = new Weapon(ItemManager.getWeaponList().get(2));
        player.setWeapon(null);
        assertFalse(player.wieldWeapon(first));
        player.getInventory().add(first);
        player.getInventory().add(second);
        assertTrue(player.wieldWeapon(first));
        assertSame(first, player.getWeapon());
        assertFalse(player.getInventory().contains(first));
        assertFalse(player.wieldWeapon(second));
        assertTrue(player.getInventory().contains(second));
    }

    @Test
    void spellSelectionStaysBetweenLevelsOneAndEight()
    {
        assertEquals(1, player.getSelectedSpellLevel());
        assertFalse(player.decreaseLevel());
        for (int level = 2; level <= 8; level++)
        {
            assertTrue(player.increaseLevel());
            assertEquals(level, player.getSelectedSpellLevel());
        }
        assertFalse(player.increaseLevel());
        for (int level = 7; level >= 1; level--)
        {
            assertTrue(player.decreaseLevel());
            assertEquals(level, player.getSelectedSpellLevel());
        }
        assertFalse(player.decreaseLevel());
    }

    @Test
    void moveToPlansRouteWithoutMovingUntilActionsAreExecuted()
    {
        placePlayer(1, 1);
        assertTrue(player.moveTo(fixture.map().mapTiles[3][1]));
        assertEquals(new Point(1, 1), player.getMapPosition());
        assertEquals(2, player.getQueuedActions().size());
        assertEquals(KeyboardActionType.EAST, player.getQueuedActions().poll().getType());
        assertEquals(KeyboardActionType.EAST, player.getQueuedActions().poll().getType());
        assertTrue(player.getQueuedActions().isEmpty());
    }

    @Test
    void moveToPlansEachCardinalDirection()
    {
        Point[] targets = {new Point(3, 2), new Point(4, 3), new Point(3, 4), new Point(2, 3)};
        KeyboardActionType[] types = {KeyboardActionType.NORTH, KeyboardActionType.EAST,
                KeyboardActionType.SOUTH, KeyboardActionType.WEST};
        placePlayer(3, 3);
        for (int i = 0; i < targets.length; i++)
        {
            assertTrue(player.moveTo(fixture.map().mapTiles[targets[i].x][targets[i].y]));
            assertEquals(1, player.getQueuedActions().size());
            assertEquals(types[i], player.getQueuedActions().poll().getType());
            assertEquals(new Point(3, 3), player.getMapPosition());
        }
    }

    @Test
    void moveActionPlansRouteWithoutMovingImmediately()
    {
        placePlayer(1, 1);
        MoveAction move = new MoveAction();
        move.setGetWhere(new Point(1, 3));
        player.doAction(new PlayerAction(move));
        assertEquals(new Point(1, 1), player.getMapPosition());
        assertEquals(2, player.getQueuedActions().size());
        assertEquals(KeyboardActionType.SOUTH, player.getQueuedActions().poll().getType());
        assertEquals(KeyboardActionType.SOUTH, player.getQueuedActions().poll().getType());
    }

    @Test
    void queuedStepExecutesBeforeIncomingActionAndPublishesTurn()
    {
        placePlayer(3, 3);
        player.getQueuedActions().addEntry(new EastAction());
        TurnEvents events = new TurnEvents();
        boolean wasRunning = Game.getCurrent().isRunning();
        Game.getCurrent().setRunning(false);
        EventBus.getDefault().register(events);
        try
        {
            player.doAction(new PlayerAction(new NorthAction()));
            assertEquals(new Point(4, 3), player.getMapPosition());
            assertTrue(player.getQueuedActions().isEmpty());
            assertEquals(1, events.actions.size());
            assertEquals(KeyboardActionType.EAST, events.actions.get(0).getType());
            assertTrue(events.actions.get(0).isSuccess());
        }
        finally
        {
            EventBus.getDefault().unregister(events);
            Game.getCurrent().setRunning(wasRunning);
        }
    }

    @Test
    void moveToClearsPreviousPlanForInvalidOrUnreachableTarget()
    {
        placePlayer(1, 1);
        player.getQueuedActions().addEntry(new EastAction());
        assertFalse(player.moveTo(null));
        assertTrue(player.getQueuedActions().isEmpty());
        for (int y = 0; y < 8; y++)
        {
            fixture.map().mapTiles[2][y].setBlocked(true);
        }
        player.getQueuedActions().addEntry(new EastAction());
        assertFalse(player.moveTo(fixture.map().mapTiles[3][1]));
        assertTrue(player.getQueuedActions().isEmpty());
        assertEquals(new Point(1, 1), player.getMapPosition());
    }

    @Test
    void castingDamageHealingAndResurrectionAffectsTarget()
    {
        NPC npc = fixture.track(new NPC());
        npc.setMaxHealth(100);
        npc.setMapPosition(new Point(1, 1));
        fixture.map().mapTiles[1][1].setLifeForm(npc);
        int startingHealth = npc.getHealth();
        cast(1, new Point(1, 1));
        assertEquals(startingHealth - 5, npc.getHealth());
        assertTrue(npc.isHostile());
        assertSame(player, npc.getVictim());
        cast(2, new Point(1, 1));
        assertEquals(startingHealth, npc.getHealth());
        npc.setState(LifeFormState.DEAD);
        cast(3, new Point(1, 1));
        assertEquals(LifeFormState.ALIVE, npc.getState());
    }

    @Test
    void castingOnEmptyTileOrUnknownSpellLeavesTargetUnchanged()
    {
        NPC npc = fixture.track(new NPC());
        npc.setMapPosition(new Point(1, 1));
        fixture.map().mapTiles[1][1].setLifeForm(npc);
        int health = npc.getHealth();
        for (int id : List.of(1, 2, 3))
        {
            cast(id, new Point(2, 1));
        }
        cast(999, new Point(1, 1));
        assertEquals(health, npc.getHealth());
        assertFalse(npc.isHostile());
        assertSame(npc, fixture.map().mapTiles[1][1].getLifeForm());
    }

    @Test
    void spellbookActionCastsSelectedSpell()
    {
        NPC npc = fixture.track(new NPC());
        npc.setMapPosition(new Point(1, 1));
        npc.setMaxHealth(100);
        npc.setHealth(50);
        fixture.map().mapTiles[1][1].setLifeForm(npc);
        AbstractSpell heal = new AbstractSpell();
        heal.setId(2);
        heal.setName("Heal");
        SpellbookAction spellbook = new SpellbookAction();
        spellbook.setCurrentSpell(heal);
        spellbook.setGetWhere(new Point(1, 1));
        player.doAction(new PlayerAction(spellbook));
        assertEquals(55, npc.getHealth());
    }

    @Test
    void damageReducesHealthAndPublishesAnimationEvent()
    {
        AnimationEvents events = new AnimationEvents();
        EventBus.getDefault().register(events);
        try
        {
            player.decreaseHealth(7);
            assertEquals(93, player.getHealth());
            assertEquals(List.of(player), events.players);
        }
        finally
        {
            EventBus.getDefault().unregister(events);
        }
    }

    @Test
    void lookingAtFurnitureTogglesItsLight()
    {
        MapTile tile = fixture.map().mapTiles[1][0];
        FurnitureItem furniture = new FurnitureItem();
        tile.setFurniture(furniture);
        tile.setLock(1);
        player.look(tile);
        assertTrue(furniture.isBurning());
        player.look(tile);
        assertFalse(furniture.isBurning());
    }

    @Test
    void lookActionOnSignpostMovesPlayerToItsDestination()
    {
        MapTile sign = fixture.map().mapTiles[1][0];
        sign.setType(TileTypes.SIGNPOST);
        sign.setTargetCoordinates(new Point(3, 3));
        LookAction look = new LookAction();
        look.setGetWhere(new Point(1, 0));
        player.doAction(new PlayerAction(look));
        assertEquals(new Point(3, 3), player.getMapPosition());
        assertNull(fixture.map().mapTiles[0][0].getLifeForm());
        assertSame(player, fixture.map().mapTiles[3][3].getLifeForm());
    }

    @Test
    void getAndDropActionsTransferSelectedItem()
    {
        MapTile tile = fixture.map().mapTiles[1][0];
        Weapon item = new Weapon(ItemManager.getWeaponList().get(2));
        tile.getInventory().add(item);
        player.doAction(new PlayerAction(new GetAction(new Point(1, 0))));
        assertTrue(player.getInventory().contains(item));
        assertFalse(tile.getInventory().contains(item));

        DropAction drop = new DropAction();
        drop.setGetWhere(new Point(1, 0));
        drop.setAffectedItem(item);
        player.doAction(new PlayerAction(drop));
        assertFalse(player.getInventory().contains(item));
        assertTrue(tile.getInventory().contains(item));
    }

    @Test
    void pushAndYankMoveFurnitureAndUpdateTileBlocking()
    {
        placePlayer(3, 3);
        MapTile source = fixture.map().mapTiles[4][3];
        MapTile pushed = fixture.map().mapTiles[5][3];
        MapTile pulled = fixture.map().mapTiles[2][3];
        FurnitureItem furniture = new FurnitureItem();
        source.setFurniture(furniture);

        PushAction push = new PushAction();
        push.setGetWhere(new Point(4, 3));
        player.doAction(new PlayerAction(push));
        assertNull(source.getFurniture());
        assertFalse(source.isBlocked());
        assertSame(furniture, pushed.getFurniture());
        assertTrue(pushed.isBlocked());

        source.setFurniture(furniture);
        pushed.setFurniture(null);
        YankAction yank = new YankAction();
        yank.setGetWhere(new Point(4, 3));
        player.doAction(new PlayerAction(yank));
        assertNull(source.getFurniture());
        assertFalse(source.isBlocked());
        assertSame(furniture, pulled.getFurniture());
        assertTrue(pulled.isBlocked());
    }

    @Test
    void pushAndYankLeaveFurnitureInPlaceWhenDestinationIsBlocked()
    {
        placePlayer(3, 3);
        MapTile source = fixture.map().mapTiles[4][3];
        FurnitureItem furniture = new FurnitureItem();
        source.setFurniture(furniture);
        fixture.map().mapTiles[5][3].setBlocked(true);
        fixture.map().mapTiles[2][3].setBlocked(true);
        PushAction push = new PushAction();
        push.setGetWhere(new Point(4, 3));
        YankAction yank = new YankAction();
        yank.setGetWhere(new Point(4, 3));
        player.doAction(new PlayerAction(push));
        player.doAction(new PlayerAction(yank));
        assertSame(furniture, source.getFurniture());
        assertNull(fixture.map().mapTiles[5][3].getFurniture());
        assertNull(fixture.map().mapTiles[2][3].getFurniture());
    }

    @Test
    void talkReturnsAnswersOnlyForKnownQuestions()
    {
        NPC npc = fixture.track(new NPC());
        assertNull(player.talk(npc, "hello"));
        npc.getMobasks().put("hello", "Hello!");
        assertEquals("Hello!", player.talk(npc, "hello"));
        assertNull(player.talk(npc, "unknown"));
    }

    @Test
    void talkAndSearchActionsPreserveNearbyNpcAndInventory()
    {
        NPC npc = fixture.track(new NPC());
        npc.setMapPosition(new Point(1, 0));
        npc.getMobasks().put("hello", "Hello!");
        fixture.map().mapTiles[1][0].setLifeForm(npc);
        int size = player.getInventory().getSize();
        TalkAction talk = new TalkAction();
        talk.setGetWhere(new Point(1, 0));
        player.doAction(new PlayerAction(talk));
        player.doAction(new PlayerAction(new SearchAction()));
        assertSame(npc, fixture.map().mapTiles[1][0].getLifeForm());
        assertEquals(size, player.getInventory().getSize());
    }

    @Test
    void enteringTileWithoutExitLeavesPlayerOnCurrentMap()
    {
        PlayerAction action = new PlayerAction(new EnterAction());
        player.doAction(action);
        assertFalse(action.isSuccess());
        assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
        assertEquals(new Point(0, 0), player.getMapPosition());
    }

    @Test
    void missingExitDestinationDoesNotChangeMapOrPosition()
    {
        MapTile tile = fixture.map().mapTiles[0][0];
        tile.setTargetMap("missing map");
        tile.setTargetCoordinates(new Point(1, 1));
        assertFalse(player.switchMap());
        PlayerAction enter = new PlayerAction(new EnterAction());
        player.doAction(enter);
        assertFalse(enter.isSuccess());
        assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
        assertSame(player, tile.getLifeForm());
        assertEquals(new Point(0, 0), player.getMapPosition());
    }

    @Test
    void blockedExitDestinationDoesNotMovePlayer()
    {
        Map destination = createDestinationMap();
        MapTile exit = fixture.map().mapTiles[0][0];
        exit.setTargetMap("destination");
        exit.setTargetCoordinates(new Point(1, 1));
        destination.mapTiles[1][1].setBlocked(true);
        assertFalse(player.switchMap());
        PlayerAction enter = new PlayerAction(new EnterAction());
        player.doAction(enter);
        assertFalse(enter.isSuccess());
        assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
        assertSame(player, exit.getLifeForm());
        assertTrue(exit.isBlocked());
        assertEquals(new Point(0, 0), player.getMapPosition());
    }

    @Test
    void outOfBoundsExitDestinationsAreRejected()
    {
        Map destination = createDestinationMap();
        MapTile exit = fixture.map().mapTiles[0][0];
        exit.setTargetMap("destination");
        for (Point target : List.of(new Point(-1, 0), new Point(0, -1), new Point(2, 1), new Point(1, 2)))
        {
            exit.setTargetCoordinates(target);
            assertFalse(player.switchMap(), target.toString());
            PlayerAction enter = new PlayerAction(new EnterAction());
            player.doAction(enter);
            assertFalse(enter.isSuccess(), target.toString());
            assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
            assertSame(player, exit.getLifeForm());
            assertTrue(exit.isBlocked());
            assertTrue(fixture.map().getLifeForms().contains(player));
            assertEquals(new Point(0, 0), player.getMapPosition());
            assertNull(destination.mapTiles[1][1].getLifeForm());
            assertFalse(destination.mapTiles[1][1].isBlocked());
        }
    }

    @Test
    void successfulMapSwitchUpdatesPositionOccupancyAndStateEvents()
    {
        Map destination = createDestinationMap();
        destination.setGameState(net.ck.mtbg.backend.state.GameState.COMBAT);
        MapTile exit = fixture.map().mapTiles[0][0];
        exit.setTargetMap("destination");
        exit.setTargetCoordinates(new Point(1, 1));
        PositionEvents events = new PositionEvents();
        EventBus.getDefault().register(events);
        try
        {
            assertTrue(player.switchMap());
            assertSame(destination, Game.getCurrent().getCurrentMap());
            assertEquals(new Point(1, 1), player.getMapPosition());
            assertSame(player, destination.mapTiles[1][1].getLifeForm());
            assertFalse(fixture.map().getLifeForms().contains(player));
            assertNull(exit.getLifeForm());
            assertFalse(exit.isBlocked());
            assertEquals(net.ck.mtbg.backend.state.GameState.COMBAT,
                    net.ck.mtbg.backend.state.GameStateMachine.getCurrent().getCurrentState());
            assertEquals(List.of(new Point(1, 1)), events.positions);
        }
        finally
        {
            EventBus.getDefault().unregister(events);
        }
    }

    @Test
    void npcRejectsOutOfBoundsExitDestinationsWithoutChangingMaps()
    {
        Map destination = createDestinationMap();
        NPC npc = fixture.track(new NPC(12, new Point(2, 2)));
        MapTile exit = fixture.map().mapTiles[2][2];
        exit.setLifeForm(npc);
        exit.setBlocked(true);
        exit.setTargetMap("destination");
        fixture.map().getLifeForms().add(npc);
        for (Point target : List.of(new Point(-1, 0), new Point(0, -1), new Point(2, 1), new Point(1, 2)))
        {
            exit.setTargetCoordinates(target);
            assertFalse(npc.switchMap(), target.toString());
            assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
            assertEquals(new Point(2, 2), npc.getMapPosition());
            assertSame(npc, exit.getLifeForm());
            assertTrue(exit.isBlocked());
            assertTrue(fixture.map().getLifeForms().contains(npc));
            assertFalse(destination.getLifeForms().contains(npc));
        }
    }

    @Test
    void npcCanSwitchToChildMapWithoutChangingPlayerCurrentMap()
    {
        Map child = createDestinationMap();
        Game.getCurrent().getMaps().remove(child);
        fixture.map().setChildMaps(new ArrayList<>(List.of(child)));
        NPC npc = fixture.track(new NPC(13, new Point(2, 2)));
        MapTile exit = fixture.map().mapTiles[2][2];
        exit.setLifeForm(npc);
        exit.setBlocked(true);
        exit.setTargetMap("destination");
        exit.setTargetCoordinates(new Point(1, 1));
        fixture.map().getLifeForms().add(npc);

        assertTrue(npc.switchMap());
        assertSame(fixture.map(), Game.getCurrent().getCurrentMap());
        assertEquals(new Point(1, 1), npc.getMapPosition());
        assertSame(npc, child.mapTiles[1][1].getLifeForm());
        assertFalse(fixture.map().getLifeForms().contains(npc));
        assertTrue(child.getLifeForms().contains(npc));
    }

    private Map createDestinationMap()
    {
        Map destination = new Map();
        destination.setName("destination");
        destination.setSize(new Point(2, 2));
        destination.mapTiles = new MapTile[2][2];
        for (int x = 0; x < 2; x++)
        {
            for (int y = 0; y < 2; y++)
            {
                MapTile tile = new MapTile(x, y);
                tile.setMapPosition(new Point(x, y));
                tile.setType(TileTypes.GRASS);
                destination.mapTiles[x][y] = tile;
            }
        }
        Game.getCurrent().getMaps().add(destination);
        return destination;
    }

    @Test
    void movePublishesPlayerPositionChange()
    {
        PositionEvents events = new PositionEvents();
        EventBus.getDefault().register(events);
        try
        {
            player.doAction(new PlayerAction(new EastAction()));
            assertEquals(List.of(new Point(1, 0)), events.positions);
        }
        finally
        {
            EventBus.getDefault().unregister(events);
        }
    }

    @Test
    void moveToCurrentTileSucceedsWithoutQueuedSteps()
    {
        assertTrue(player.moveTo(fixture.map().mapTiles[0][0]));
        assertTrue(player.getQueuedActions().isEmpty());
        assertEquals(new Point(0, 0), player.getMapPosition());
    }

    private void placePlayer(int x, int y)
    {
        Map map = fixture.map();
        Point old = player.getMapPosition();
        MapTile previous = map.mapTiles[old.x][old.y];
        if (previous.getLifeForm() == player)
        {
            previous.setLifeForm(null);
            previous.setBlocked(false);
        }
        player.setMapPosition(new Point(x, y));
        map.mapTiles[x][y].setLifeForm(player);
        map.mapTiles[x][y].setBlocked(true);
    }

    private PlayerAction actionForTile(AbstractKeyboardAction action, MapTile tile)
    {
        action.setMapTile(tile);
        return new PlayerAction(action);
    }

    private void cast(int spellId, Point target)
    {
        AbstractSpell spell = new AbstractSpell();
        spell.setId(spellId);
        spell.setName("test spell");
        CastAction cast = new CastAction();
        cast.setCurrentSpell(spell);
        cast.setGetWhere(target);
        player.doAction(new PlayerAction(cast));
    }

    public static class PositionEvents
    {
        final List<Point> positions = new ArrayList<>();

        @Subscribe
        public void onPositionChanged(PlayerPositionChanged event)
        {
            positions.add(new Point(Game.getCurrent().getCurrentPlayer().getMapPosition()));
        }
    }

    public static class TurnEvents
    {
        final List<PlayerAction> actions = new ArrayList<>();

        @Subscribe
        public void onTurn(AdvanceTurnEvent event)
        {
            actions.add(event.getAction());
        }
    }

    public static class AnimationEvents
    {
        final List<LifeForm> players = new ArrayList<>();

        @Subscribe
        public void onAnimation(AnimatedRepresentationChanged event)
        {
            players.add(event.getPlayer());
        }
    }
}
