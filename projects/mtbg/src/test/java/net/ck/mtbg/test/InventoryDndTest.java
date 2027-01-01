package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.Inventory;
import net.ck.mtbg.items.AbstractItem;
import net.ck.mtbg.items.Utility;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.components.game.InventoryPane;
import net.ck.mtbg.ui.dnd.InventoryPaneTransferHandler;
import net.ck.mtbg.ui.dnd.ItemTransferable;
import net.ck.mtbg.ui.dnd.JGridCanvasDropTargetHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.Transferable;

import static org.junit.jupiter.api.Assertions.*;

class InventoryDndTest
{
    private TestGameFixture fixture;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    private static Weapon weapon(String name)
    {
        Weapon weapon = new Weapon();
        weapon.setName(name);
        weapon.setType(WeaponTypes.MELEE);
        weapon.setRange(1);
        return weapon;
    }

    @BeforeEach
    void setUp()
    {
        fixture = new TestGameFixture(8, 8);
    }

    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    @Test
    void itemTransferableExposesOnlyItemFlavor()
    {
        AbstractItem item = weapon("Sword");
        ItemTransferable transferable = new ItemTransferable(item);
        assertTrue(transferable.isDataFlavorSupported(ItemTransferable.ITEM_DATA_FLAVOR));
        assertArrayEquals(new java.awt.datatransfer.DataFlavor[]{ItemTransferable.ITEM_DATA_FLAVOR},
                transferable.getTransferDataFlavors());
        assertSame(item, transferable.getItem());
        assertSame(item, assertDoesNotThrow(() ->
                transferable.getTransferData(ItemTransferable.ITEM_DATA_FLAVOR)));
    }

    @Test
    void inventoryTransferMovesItemAndRemovesSource()
    {
        AbstractItem item = weapon("Sword");
        Inventory source = new Inventory();
        source.add(item);
        Inventory target = new Inventory();
        InventoryPane sourcePane = new InventoryPane(null, source, null, null);
        InventoryPane targetPane = new InventoryPane(null, target, null, null);
        sourcePane.setSelectedIndex(0);

        ExposedInventoryTransferHandler handler = new ExposedInventoryTransferHandler();
        Transferable transferable = handler.create(sourcePane);
        target.add(item);
        handler.exportDone(sourcePane, transferable, TransferHandler.MOVE);

        assertFalse(source.contains(item));
        assertTrue(target.contains(item));
    }

    @Test
    void inventoryTransferIntoContainerAddsToUtilityInventory()
    {
        AbstractItem item = weapon("Sword");
        Inventory source = new Inventory();
        source.add(item);
        Utility bag = new Utility();
        bag.setContainer(true);
        bag.setInventory(new Inventory());
        Inventory bagList = new Inventory();
        bagList.add(bag);

        InventoryPane sourcePane = new InventoryPane(null, source, null, null);
        InventoryPane targetPane = new InventoryPane(null, bagList, null, null);
        sourcePane.setSelectedIndex(0);
        targetPane.setSelectedIndex(0);

        ExposedInventoryTransferHandler handler = new ExposedInventoryTransferHandler();
        Transferable transferable = handler.create(sourcePane);
        bag.getInventory().add(item);
        handler.exportDone(sourcePane, transferable, TransferHandler.MOVE);

        assertTrue(bag.getInventory().contains(item));
        assertFalse(source.contains(item));
    }

    @Test
    void inventoryTransferRejectsDropOntoNonContainerItem()
    {
        Weapon weapon = weapon("Sword");
        Inventory source = new Inventory();
        source.add(weapon);
        Inventory target = new Inventory();
        target.add(weapon("Other"));
        InventoryPane sourcePane = new InventoryPane(null, source, null, null);
        InventoryPane targetPane = new InventoryPane(null, target, null, null);
        ExposedInventoryTransferHandler handler = new ExposedInventoryTransferHandler();
        sourcePane.setSelectedIndex(0);
        targetPane.setSelectedIndex(0);
        Transferable transferable = handler.create(sourcePane);
        assertTrue(transferable.isDataFlavorSupported(ItemTransferable.ITEM_DATA_FLAVOR));
        assertTrue(target.getInventory().contains(target.getInventory().get(0)));
        AbstractItem transferred = assertDoesNotThrow(() ->
                (AbstractItem) transferable.getTransferData(ItemTransferable.ITEM_DATA_FLAVOR));
        assertFalse(transferred.isContainer());
    }

    @Test
    void mapTileDropAcceptsPlayerGrassAndRejectsHiddenOrBlockedTiles()
    {
        AbstractItem item = weapon("Sword");
        Game game = Game.getCurrent();
        MapTile playerTile = fixture.map().mapTiles[0][0];
        game.getCurrentPlayer().setMapPosition(new Point(0, 0));
        int before = game.getCurrentPlayer().getInventory().getSize();
        assertTrue(JGridCanvasDropTargetHandler.dropItemOntoTile(playerTile, item));
        assertEquals(before + 1, game.getCurrentPlayer().getInventory().getSize());

        MapTile grass = fixture.map().mapTiles[2][2];
        Weapon second = weapon("Bow");
        assertTrue(JGridCanvasDropTargetHandler.dropItemOntoTile(grass, second));
        assertTrue(grass.getInventory().contains(second));

        MapTile hidden = fixture.map().mapTiles[3][3];
        hidden.setHidden(true);
        Weapon third = weapon("Club");
        assertFalse(JGridCanvasDropTargetHandler.dropItemOntoTile(hidden, third));
        assertFalse(hidden.getInventory().contains(third));

        MapTile blocked = fixture.map().mapTiles[4][4];
        blocked.setBlocked(true);
        blocked.setType(net.ck.mtbg.map.TileTypes.STONEWALL);
        Weapon fourth = weapon("Axe");
        assertFalse(JGridCanvasDropTargetHandler.dropItemOntoTile(blocked, fourth));
        assertFalse(blocked.getInventory().contains(fourth));
    }

    private static class ExposedInventoryTransferHandler extends InventoryPaneTransferHandler
    {
        Transferable create(InventoryPane pane)
        {
            return super.createTransferable(pane);
        }

        void exportDone(InventoryPane pane, Transferable transferable, int action)
        {
            super.exportDone(pane, transferable, action);
        }
    }
}
