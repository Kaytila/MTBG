package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.MapEditorApplication;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.items.Utility;
import net.ck.mtbg.map.Message;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.components.game.FantasyPanel;
import net.ck.mtbg.ui.components.game.MapCanvas;
import net.ck.mtbg.ui.components.mapeditor.MapEditorCanvas;
import net.ck.mtbg.ui.controllers.GameController;
import net.ck.mtbg.ui.controllers.MapEditorController;
import net.ck.mtbg.ui.dialogs.AbstractDialog;
import net.ck.mtbg.ui.dialogs.ContainerDialog;
import net.ck.mtbg.ui.dialogs.DialogFactory;
import net.ck.mtbg.ui.dialogs.InventoryDialog;
import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.keyboard.gameactions.DropAction;
import net.ck.mtbg.util.communication.keyboard.gameactions.SpellbookAction;
import net.ck.mtbg.util.ui.WindowBuilder;
import net.ck.mtbg.util.utils.ImageManager;
import net.ck.mtbg.util.utils.ImageUtils;
import org.greenrobot.eventbus.EventBus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class DialogFrameworkTest
{
    private UIState originalState;
    private boolean originalOpen;
    private boolean originalDialog;
    private boolean originalSelection;

    @BeforeAll
    static void startGame()
    {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Requires a graphical display");
        RunGame.startGame(false);
    }

    private static JButton findButton(Container container, String label)
    {
        for (Component component : container.getComponents())
        {
            if (component instanceof JButton button && label.equals(button.getText()))
            {
                return button;
            }
            if (component instanceof Container nested)
            {
                JButton button = findButton(nested, label);
                if (button != null)
                {
                    return button;
                }
            }
        }
        return null;
    }

    @BeforeEach
    void saveState()
    {
        originalState = UIStateMachine.getUiState();
        originalOpen = UIStateMachine.isUiOpen();
        originalDialog = UIStateMachine.isDialogOpened();
        originalSelection = UIStateMachine.isSelectTile();
        UIStateMachine.setUiState(UIState.OPENED);
        UIStateMachine.setDialogOpened(false);
        UIStateMachine.setSelectTile(false);
    }

    @AfterEach
    void restoreState()
    {
        UIStateMachine.setUiState(originalState);
        UIStateMachine.setUiOpen(originalOpen);
        UIStateMachine.setDialogOpened(originalDialog);
        UIStateMachine.setSelectTile(originalSelection);
    }

    @Test
    void shellLaysOutButtonsAndEscapeClosesDialog() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            AbstractDialog dialog = new AbstractDialog(null, "Test", false);
            try
            {
                dialog.addButtons();
                dialog.showDialog();
                assertInstanceOf(FantasyPanel.class, dialog.getContentPane());
                assertTrue(UIStateMachine.isDialogOpened());
                assertFalse(dialog.okButton.getBounds().intersects(dialog.cancelButton.getBounds()));
                assertTrue(dialog.okButton.getWidth() > 0);
                assertTrue(dialog.cancelButton.getWidth() > 0);
                Action escape = dialog.getRootPane().getActionMap().get(AbstractDialog.dispatchWindowClosingActionMapKey);
                escape.actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, "escape"));
                assertFalse(dialog.isDisplayable());
                assertFalse(UIStateMachine.isDialogOpened());
            }
            finally
            {
                dialog.dispose();
            }
        });
    }

    @Test
    void modalShowReturnsOnlyAfterClose() throws Exception
    {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() ->
        {
            AbstractDialog dialog = new AbstractDialog(null, "Modal", true);
            Timer timer = new Timer(100, event ->
            {
                try
                {
                    assertTrue(dialog.isModal());
                    assertTrue(dialog.isShowing());
                    assertTrue(UIStateMachine.isDialogOpened());
                }
                catch (Throwable ex)
                {
                    failure.set(ex);
                }
                finally
                {
                    dialog.dispose();
                }
            });
            timer.setRepeats(false);
            timer.start();
            try
            {
                dialog.showDialog();
                assertFalse(dialog.isDisplayable());
                assertFalse(UIStateMachine.isDialogOpened());
            }
            finally
            {
                timer.stop();
                dialog.dispose();
            }
        });
        if (failure.get() != null)
        {
            throw new AssertionError("Modal dialog assertions failed", failure.get());
        }
    }

    @Test
    void factoryCreatesModelessMessageAndRejectsAnotherDialog() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            Message message = new Message();
            message.setDescription("A message");
            AbstractDialog dialog = DialogFactory.createDialog(null, "Message", false, null, message, null);
            try
            {
                assertNotNull(dialog);
                assertFalse(dialog.isModal());
                assertTrue(dialog.isShowing());
                assertInstanceOf(FantasyPanel.class, dialog.getContentPane());
                assertNull(DialogFactory.createDialog(null, "Message", false, null, message, null));
                dialog.okButton.doClick();
                assertFalse(UIStateMachine.isDialogOpened());
            }
            finally
            {
                dialog.dispose();
            }
        });
    }

    @Test
    void containerIsOwnedByInventoryAndClosingItKeepsParentRegistered() throws Exception
    {
        try (TestGameFixture fixture = new TestGameFixture(4, 4))
        {
            SwingUtilities.invokeAndWait(() ->
            {
                InventoryDialog parent = new InventoryDialog(null, "Inventory", false, null);
                ContainerDialog child = new ContainerDialog(parent, "Contents", false,
                        net.ck.mtbg.backend.applications.Game.getCurrent().getCurrentPlayer().getInventory());
                try
                {
                    parent.showDialog();
                    child.showDialog();
                    assertSame(parent, child.getOwner());
                    assertInstanceOf(FantasyPanel.class, child.getContentPane());
                    child.cancelButton.doClick();
                    assertTrue(parent.isShowing());
                    assertTrue(UIStateMachine.isDialogOpened());
                    parent.dispatchEvent(new WindowEvent(parent, WindowEvent.WINDOW_CLOSING));
                    assertFalse(UIStateMachine.isDialogOpened());
                }
                finally
                {
                    child.dispose();
                    parent.dispose();
                }
            });
        }
    }

    @Test
    void modalContainerReturnsToItsStillOpenParent() throws Exception
    {
        try (TestGameFixture fixture = new TestGameFixture(4, 4))
        {
            AtomicReference<Throwable> failure = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() ->
            {
                InventoryDialog parent = new InventoryDialog(null, "Inventory", false, null);
                ContainerDialog child = new ContainerDialog(parent, "Contents", true,
                        net.ck.mtbg.backend.applications.Game.getCurrent().getCurrentPlayer().getInventory());
                Timer timer = new Timer(100, event ->
                {
                    try
                    {
                        assertTrue(child.isShowing());
                        assertTrue(child.isModal());
                        assertSame(parent, child.getOwner());
                        assertTrue(UIStateMachine.isDialogOpened());
                    }
                    catch (Throwable ex)
                    {
                        failure.set(ex);
                    }
                    finally
                    {
                        child.cancelButton.doClick();
                    }
                });
                timer.setRepeats(false);
                try
                {
                    parent.showDialog();
                    timer.start();
                    child.showDialog();
                    assertFalse(child.isDisplayable());
                    assertTrue(parent.isShowing());
                    assertTrue(UIStateMachine.isDialogOpened());
                }
                finally
                {
                    timer.stop();
                    child.dispose();
                    parent.dispose();
                }
            });
            if (failure.get() != null)
            {
                throw new AssertionError("Modal container assertions failed", failure.get());
            }
        }
    }

    @Test
    void dropInventoryCanOpenDuringSelectionAndCancelClearsSelection() throws Exception
    {
        try (TestGameFixture fixture = new TestGameFixture(4, 4))
        {
            SwingUtilities.invokeAndWait(() ->
            {
                GameController controller = GameController.getCurrent();
                var previousAction = controller.getCurrentAction();
                var previousItem = controller.getCurrentItemInHand();
                DropAction action = new DropAction();
                controller.setCurrentAction(action);
                controller.setCurrentItemInHand(null);
                UIStateMachine.setSelectTile(true);
                AbstractDialog dialog = null;
                try
                {
                    dialog = DialogFactory.createDialog(null, "Inventory", false, action, null, null);
                    assertNotNull(dialog);
                    assertTrue(UIStateMachine.isDialogOpened());
                    dialog.cancelButton.doClick();
                    assertFalse(UIStateMachine.isSelectTile());
                    assertNull(controller.getCurrentAction());
                    assertFalse(UIStateMachine.isDialogOpened());
                }

                finally
                {
                    if (dialog != null)
                    {
                        dialog.dispose();
                    }
                    controller.setCurrentAction(previousAction);
                    controller.setCurrentItemInHand(previousItem);
                }
            });
        }
    }

    @Test
    void closingDropInventoryAfterChoosingItemKeepsTileSelection() throws Exception
    {
        try (TestGameFixture fixture = new TestGameFixture(4, 4))
        {
            SwingUtilities.invokeAndWait(() ->
            {
                GameController controller = GameController.getCurrent();
                var previousAction = controller.getCurrentAction();
                var previousItem = controller.getCurrentItemInHand();
                DropAction action = new DropAction();
                controller.setCurrentAction(action);
                controller.setCurrentItemInHand(new Utility());
                UIStateMachine.setSelectTile(true);
                AbstractDialog dialog = null;
                try
                {
                    dialog = DialogFactory.createDialog(null, "Inventory", false, action, null, null);
                    assertNotNull(dialog);
                    dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING));
                    assertTrue(UIStateMachine.isSelectTile());
                    assertSame(action, controller.getCurrentAction());
                    assertFalse(UIStateMachine.isDialogOpened());
                }
                finally
                {
                    if (dialog != null)
                    {
                        dialog.dispose();
                    }
                    controller.setCurrentAction(previousAction);
                    controller.setCurrentItemInHand(previousItem);
                }
            });
        }
    }

    @Test
    void titleBarCloseUsesTheNormalClosePath() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            AbstractDialog dialog = new AbstractDialog(null, "Test", false);
            try
            {
                dialog.showDialog();
                JButton close = findButton(dialog.getContentPane(), "X");
                assertNotNull(close);
                close.doClick();
                assertFalse(dialog.isDisplayable());
                assertFalse(UIStateMachine.isDialogOpened());
            }
            finally
            {
                dialog.dispose();
            }
        });
    }

    @Test
    void allFactoryDialogsRetainTheSharedShellAndCanClose() throws Exception
    {
        try (TestGameFixture fixture = new TestGameFixture(4, 4))
        {
            SwingUtilities.invokeAndWait(() ->
            {
                MapEditorApplication editor = MapEditorApplication.getCurrent();
                var previousMap = editor.getMap();
                MapEditorController controller = MapEditorController.getCurrent();
                MapEditorCanvas previousCanvas = controller.getMapEditorCanvas();
                var previousImages = ImageManager.getAttributeImages();
                var previousTileImages = ImageUtils.getTileTypeImages();
                MapCanvas previousGrid = WindowBuilder.getGridCanvas();
                MapCanvas grid = null;
                NPC npc = new NPC();
                try
                {
                    Hashtable<AttributeTypes, BufferedImage> images = new Hashtable<>();
                    for (AttributeTypes type : AttributeTypes.values())
                    {
                        images.put(type, new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB));
                    }
                    ImageManager.setAttributeImages(images);
                    Hashtable<TileTypes, ArrayList<BufferedImage>> tileImages = new Hashtable<>();
                    tileImages.put(TileTypes.GRASS, new ArrayList<>(List.of(
                            new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB))));
                    ImageUtils.setTileTypeImages(tileImages);
                    grid = new MapCanvas();
                    WindowBuilder.setGridCanvas(grid);
                    editor.setMap(fixture.map());
                    MapEditorCanvas canvas = new MapEditorCanvas();
                    canvas.setSelectedTile(fixture.map().mapTiles[1][1]);
                    canvas.getSelectedTile().setLifeForm(npc);
                    controller.setMapEditorCanvas(canvas);
                    Message message = new Message();
                    message.setDescription("Message text");
                    for (String title : List.of("Z-Stats", "Inventory", "Equipment", "Spellbook", "Message",
                            "Talk", "Skilltree", "Options", "Map", "Edit Map", "Edit NPC"))
                    {
                        AbstractDialog dialog = null;
                        try
                        {
                            try
                            {
                                dialog = DialogFactory.createDialog(null, title, false,
                                        new SpellbookAction(), message, npc);
                            }
                            catch (RuntimeException ex)
                            {
                                throw new AssertionError("Failed to open " + title, ex);
                            }
                            assertNotNull(dialog, title);
                            assertInstanceOf(FantasyPanel.class, dialog.getContentPane(), title);
                            assertTrue(dialog.isShowing(), title);
                            assertTrue(dialog.okButton.getWidth() > 0, title);
                            if ("Spellbook".equals(title))
                            {
                                JButton next = findButton(dialog.getContentPane(), ">");
                                JButton previous = findButton(dialog.getContentPane(), "<");
                                assertNotNull(next);
                                assertNotNull(previous);
                                int level = net.ck.mtbg.backend.applications.Game.getCurrent()
                                        .getCurrentPlayer().getSelectedSpellLevel();
                                next.doClick();
                                assertEquals(level + 1, net.ck.mtbg.backend.applications.Game.getCurrent()
                                        .getCurrentPlayer().getSelectedSpellLevel());
                                previous.doClick();
                                assertEquals(level, net.ck.mtbg.backend.applications.Game.getCurrent()
                                        .getCurrentPlayer().getSelectedSpellLevel());
                            }
                            BufferedImage image = new BufferedImage(dialog.getWidth(), dialog.getHeight(),
                                    BufferedImage.TYPE_INT_ARGB);
                            Graphics2D graphics = image.createGraphics();
                            try
                            {
                                dialog.paint(graphics);
                            }
                            finally
                            {
                                graphics.dispose();
                            }
                            dialog.cancelButton.doClick();
                            assertFalse(UIStateMachine.isDialogOpened(), title);
                        }
                        finally
                        {
                            if (dialog != null)
                            {
                                dialog.dispose();
                            }
                        }
                    }
                }
                finally
                {
                    editor.setMap(previousMap);
                    controller.setMapEditorCanvas(previousCanvas);
                    ImageManager.setAttributeImages(previousImages);
                    ImageUtils.setTileTypeImages(previousTileImages);
                    WindowBuilder.setGridCanvas(previousGrid);
                    if (grid != null && EventBus.getDefault().isRegistered(grid))
                    {
                        EventBus.getDefault().unregister(grid);
                    }
                }
            });
        }
    }
}
