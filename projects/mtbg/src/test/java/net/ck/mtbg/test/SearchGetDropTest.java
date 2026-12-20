package net.ck.mtbg.test;

import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.state.ItemManager;
import net.ck.mtbg.items.Armor;
import net.ck.mtbg.items.ArmorPositions;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.run.RunGame;
import org.junit.jupiter.api.*;

import java.awt.*;

import static org.junit.jupiter.api.Assertions.*;

@Log4j2
public class SearchGetDropTest
{
    private TestGameFixture fixture;

    @BeforeAll
    public static void setUpBeforeClass()
    {
        logger.info("GameTest: setupBeforeClass begin");
        System.setProperty("mtbg.testMode", "true");
        RunGame.startGame(false);

        logger.info("GameTest: setupBeforeClass end");
    }

    @AfterAll
    public static void tearDownAfterClass()
    {
        logger.info("GameTest - shutting down everything hopefully");
        Game.getCurrent().setRunning(false);
    }

    @BeforeEach
    public void setUp()
    {
        fixture = new TestGameFixture(8, 8);
    }

    @AfterEach
    public void tearDown()
    {
        fixture.close();
    }

    @Test
    public void testSearch()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        var tile = fixture.map().mapTiles[0][0];
        Weapon item = new Weapon(ItemManager.getWeaponList().get(2));
        tile.getInventory().add(item);
        int inventorySize = player.getInventory().getSize();
        player.search();
        assertEquals(inventorySize, player.getInventory().getSize());
        assertTrue(tile.getInventory().contains(item));
    }

    @Test
    public void testGet()
    {
        Weapon club1 = new Weapon(ItemManager.getWeaponList().get(2));
        Game.getCurrent().getCurrentMap().mapTiles[4][2].getInventory().add(club1);

        assertNotNull(Game.getCurrent().getCurrentMap().mapTiles[4][2].getInventory(),
                "Tile-Inventar sollte nicht null sein");
        assertTrue(Game.getCurrent().getCurrentMap().mapTiles[4][2].getInventory().getSize() > 0,
                "Tile-Inventar sollte Gegenstand enthalten");
        assertEquals(club1, Game.getCurrent().getCurrentMap().mapTiles[4][2].getInventory().get(0),
                "Erster Gegenstand im Tile-Inventar sollte club1 sein");

        assertTrue(Game.getCurrent().getCurrentPlayer().getItem(Game.getCurrent().getCurrentMap().mapTiles[4][2]));

        assertNotNull(Game.getCurrent().getCurrentMap().mapTiles[4][2].getInventory(),
                "Tile-Inventar sollte nach Aufheben nicht null sein");
        assertEquals(0, Game.getCurrent().getCurrentMap().mapTiles[4][2].getInventory().getSize(),
                "Tile-Inventar sollte nach Aufheben leer sein");
        assertTrue(Game.getCurrent().getCurrentPlayer().getInventory().contains(club1),
                "Spieler-Inventar sollte club1 nach Aufheben enthalten");
    }

    @Test
    public void testDrop()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        var tile = Game.getCurrent().getCurrentMap().mapTiles[4][2];

        // Use a dedicated copy so this test does not depend on shared global item instances.
        Weapon droppedItem = new Weapon(ItemManager.getWeaponList().get(2));
        player.getInventory().add(droppedItem);

        assertTrue(player.dropItem(droppedItem, tile), "dropItem() sollte true liefern");
        assertFalse(player.getInventory().contains(droppedItem),
                "Gegenstand sollte nach Drop nicht mehr im Spieler-Inventar sein");
        assertTrue(tile.getInventory().contains(droppedItem),
                "Gegenstand sollte nach Drop im Tile-Inventar liegen");
    }

    @Test
    public void pickupUsesTopItemAndLeavesOtherItems()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        var tile = fixture.map().mapTiles[4][2];
        Weapon first = new Weapon(ItemManager.getWeaponList().get(2));
        Weapon last = new Weapon(ItemManager.getWeaponList().get(2));
        tile.getInventory().add(first);
        tile.getInventory().add(last);

        assertTrue(player.getItem(tile));
        assertSame(first, tile.getInventory().get(0));
        assertEquals(1, tile.getInventory().getSize());
        assertTrue(player.getInventory().contains(last));
    }

    @Test
    public void failedTransfersLeaveInventoriesUnchanged()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        var tile = fixture.map().mapTiles[4][2];
        Weapon item = new Weapon(ItemManager.getWeaponList().get(2));
        int initialSize = player.getInventory().getSize();

        assertFalse(player.getItem(tile));
        assertFalse(player.dropItem(item, tile));
        assertFalse(player.dropItem(null, tile));
        assertFalse(player.dropItem(item, null));
        assertEquals(initialSize, player.getInventory().getSize());
        assertTrue(tile.getInventory().isEmpty());
    }

    @Test
    public void armorCanBeEquippedOnlyInEmptySlotAndRemoved()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        ArmorPositions slot = ArmorPositions.BACKPACK;
        assertNull(player.getWearEquipment().get(slot));
        Armor first = new Armor();
        first.setPosition(slot);
        Armor second = new Armor();
        second.setPosition(slot);
        player.getInventory().add(first);
        player.getInventory().add(second);

        assertTrue(player.wearItem(first));
        assertSame(first, player.getWearEquipment().get(slot));
        assertFalse(player.getInventory().contains(first));
        assertFalse(player.wearItem(second));
        assertTrue(player.getInventory().contains(second));
        assertTrue(player.removeItem(slot));
        assertTrue(player.getInventory().contains(first));
        assertFalse(player.removeItem(slot));
    }

    @Test
    public void lookingForItemsAtMapEdgeDoesNotAccessOutsideMap()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        Point[] edges = {
                new Point(0, 0), new Point(7, 0), new Point(0, 7), new Point(7, 7),
                new Point(0, 4), new Point(7, 4), new Point(4, 0), new Point(4, 7)
        };
        for (Point position : edges)
        {
            player.setMapPosition(position);
            assertNull(player.lookAroundForItems(), "Position " + position);
        }
    }

    @Test
    public void lookingForItemsFindsEveryDirectionAtMapEdges()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        Point[][] cases = {
                {new Point(7, 7), new Point(7, 6)},
                {new Point(0, 7), new Point(1, 7)},
                {new Point(7, 0), new Point(7, 1)},
                {new Point(7, 7), new Point(6, 7)}
        };
        for (Point[] test : cases)
        {
            player.setMapPosition(test[0]);
            var inventory = fixture.map().mapTiles[test[1].x][test[1].y].getInventory();
            Weapon item = new Weapon(ItemManager.getWeaponList().get(2));
            inventory.add(item);
            var action = player.lookAroundForItems();
            assertNotNull(action, "Position " + test[0]);
            assertEquals(test[1], action.getGetWhere());
            assertTrue(inventory.contains(item));
            inventory.remove(item);
        }
    }

    @Test
    public void lookingForItemsPreservesDirectionalPriority()
    {
        var player = Game.getCurrent().getCurrentPlayer();
        player.setMapPosition(new Point(3, 3));
        Point[] neighbors = {new Point(3, 2), new Point(4, 3), new Point(3, 4), new Point(2, 3)};
        for (Point neighbor : neighbors)
        {
            fixture.map().mapTiles[neighbor.x][neighbor.y].getInventory()
                    .add(new Weapon(ItemManager.getWeaponList().get(2)));
        }
        for (Point neighbor : neighbors)
        {
            var action = player.lookAroundForItems();
            assertNotNull(action);
            assertEquals(neighbor, action.getGetWhere());
            fixture.map().mapTiles[neighbor.x][neighbor.y].getInventory().getInventory().clear();
        }
        assertNull(player.lookAroundForItems());
    }

}
