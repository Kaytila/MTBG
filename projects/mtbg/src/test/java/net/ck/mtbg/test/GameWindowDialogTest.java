package net.ck.mtbg.test;

import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.backend.time.IdleTimer;
import net.ck.mtbg.map.Message;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.components.game.FantasyPanel;
import net.ck.mtbg.ui.components.game.JWeatherCanvas;
import net.ck.mtbg.ui.components.game.MapCanvas;
import net.ck.mtbg.ui.controllers.GameController;
import net.ck.mtbg.ui.dialogs.AbstractDialog;
import net.ck.mtbg.ui.dialogs.DialogFactory;
import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.ui.WindowBuilder;
import net.ck.mtbg.util.utils.ImageUtils;
import net.ck.mtbg.util.utils.WeatherUtils;
import net.ck.mtbg.weather.Weather;
import net.ck.mtbg.weather.WeatherTypes;
import org.greenrobot.eventbus.EventBus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class GameWindowDialogTest
{
    @BeforeAll
    static void startGame()
    {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Requires a graphical display");
        RunGame.startGame(false);
    }

    @Test
    void modalDialogOpensOverRealGameWindowAndReturnsControl() throws Exception
    {
        UIState oldState = UIStateMachine.getUiState();
        boolean oldOpen = UIStateMachine.isUiOpen();
        boolean oldDialog = UIStateMachine.isDialogOpened();
        boolean oldSelection = UIStateMachine.isSelectTile();
        boolean oldMouseOutside = UIStateMachine.isMouseOutsideOfGrid();
        boolean oldMouseEmpty = UIStateMachine.isMouseOnEmptyGridField();
        boolean oldMissile = TimerManager.isMissileInFlight();
        boolean oldHit = TimerManager.isHitMissInFlight();
        IdleTimer oldTimer = TimerManager.getIdleTimer();
        IdleTimer timer = new IdleTimer(60_000, event ->
        {
        });
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicReference<Throwable> uncaught = new AtomicReference<>();
        AtomicReference<Thread.UncaughtExceptionHandler> previousHandler = new AtomicReference<>();
        try (TestGameFixture fixture = new TestGameFixture(4, 4))
        {
            SwingUtilities.invokeAndWait(() ->
            {
                Thread thread = Thread.currentThread();
                previousHandler.set(thread.getUncaughtExceptionHandler());
                thread.setUncaughtExceptionHandler((source, exception) -> uncaught.compareAndSet(null, exception));
                var previousFrame = WindowBuilder.getFrame();
                var previousGrid = WindowBuilder.getGridCanvas();
                var previousWeather = WindowBuilder.getWeatherCanvas();
                var previousText = WindowBuilder.getTextArea();
                var previousInput = WindowBuilder.getTextField();
                var previousUndo = WindowBuilder.getUndoButton();
                var previousStop = WindowBuilder.getStopMusicButton();
                var previousStart = WindowBuilder.getStartMusicButton();
                var previousIncrease = WindowBuilder.getIncreaseVolumeButton();
                var previousDecrease = WindowBuilder.getDecreaseVolumeButton();
                var previousLoad = WindowBuilder.getLoadButton();
                var previousSave = WindowBuilder.getSaveButton();
                var previousEffects = WindowBuilder.getEffectsOverlay();
                var previousLayer = WindowBuilder.getLayeredPane();
                var previousImages = ImageUtils.getTileTypeImages();
                var previousWeatherImages = WeatherUtils.getTypes();
                GameController controller = GameController.getCurrent();
                var previousAction = controller.getCurrentAction();
                boolean controllerRegistered = EventBus.getDefault().isRegistered(controller);
                JFrame frame = null;
                MapCanvas grid = null;
                JWeatherCanvas weather = null;
                try
                {
                    Hashtable<TileTypes, ArrayList<BufferedImage>> images = new Hashtable<>();
                    images.put(TileTypes.GRASS, new ArrayList<>(List.of(
                            new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB))));
                    ImageUtils.setTileTypeImages(images);
                    Hashtable<WeatherTypes, BufferedImage> weatherImages = new Hashtable<>();
                    weatherImages.put(WeatherTypes.NONE, new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB));
                    WeatherUtils.setTypes(weatherImages);
                    Weather mapWeather = new Weather();
                    mapWeather.setType(WeatherTypes.NONE);
                    fixture.map().setWeather(mapWeather);
                    TimerManager.setIdleTimer(timer);
                    TimerManager.setMissileInFlight(false);
                    TimerManager.setHitMissInFlight(false);
                    controller.setCurrentAction(null);
                    if (!controllerRegistered)
                    {
                        EventBus.getDefault().register(controller);
                    }
                    UIStateMachine.setUiState(UIState.OPENED);
                    UIStateMachine.setUiOpen(true);
                    UIStateMachine.setDialogOpened(false);
                    UIStateMachine.setSelectTile(false);
                    UIStateMachine.setMouseOutsideOfGrid(false);
                    UIStateMachine.setMouseOnEmptyGridField(false);
                    WindowBuilder.buildGameWindow();
                    frame = WindowBuilder.getFrame();
                    grid = WindowBuilder.getGridCanvas();
                    weather = WindowBuilder.getWeatherCanvas();
                    assertTrue(frame.isShowing());
                    assertTrue(grid.isShowing());
                    BufferedImage gameImage = new BufferedImage(frame.getWidth(), frame.getHeight(),
                            BufferedImage.TYPE_INT_ARGB);
                    Graphics2D graphics = gameImage.createGraphics();
                    try
                    {
                        frame.paint(graphics);
                    }
                    finally
                    {
                        graphics.dispose();
                    }

                    JFrame owner = frame;
                    Message message = new Message();
                    message.setDescription("Dialog displayed over the running game window.");
                    Timer closer = new Timer(250, event ->
                    {
                        try
                        {
                            Window[] owned = owner.getOwnedWindows();
                            assertEquals(1, owned.length);
                            assertInstanceOf(AbstractDialog.class, owned[0]);
                            AbstractDialog dialog = (AbstractDialog) owned[0];
                            assertTrue(dialog.isShowing());
                            assertTrue(dialog.isModal());
                            assertSame(owner, dialog.getOwner());
                            assertInstanceOf(FantasyPanel.class, dialog.getContentPane());
                            assertTrue(UIStateMachine.isDialogOpened());
                            assertFalse(UIStateMachine.isIdleTimerAllowed());
                        }
                        catch (Throwable ex)
                        {
                            failure.set(ex);
                        }
                        finally
                        {
                            for (Window child : owner.getOwnedWindows())
                            {
                                child.dispose();
                            }
                        }
                    });
                    closer.setRepeats(false);
                    closer.start();
                    try
                    {
                        AbstractDialog dialog = DialogFactory.createDialog(owner, "Message", true,
                                null, message, null);
                        assertNotNull(dialog);
                        assertFalse(dialog.isDisplayable());
                        assertTrue(owner.isShowing());
                        assertFalse(UIStateMachine.isDialogOpened());
                    }
                    finally
                    {
                        closer.stop();
                    }

                    AtomicBoolean inventoryShown = new AtomicBoolean();
                    Timer closeInventory = new Timer(250, event ->
                    {
                        try
                        {
                            for (Window child : owner.getOwnedWindows())
                            {
                                if (child.isShowing() && child instanceof AbstractDialog dialog
                                        && "Inventory".equals(dialog.getTitle()))
                                {
                                    inventoryShown.set(true);
                                    assertTrue(dialog.isModal());
                                    assertSame(owner, dialog.getOwner());
                                    assertTrue(UIStateMachine.isDialogOpened());
                                    dialog.cancelButton.doClick();
                                    return;
                                }
                            }
                            failure.set(new AssertionError("Inventory dialog did not open"));
                        }
                        catch (Throwable ex)
                        {
                            failure.set(ex);
                        }
                        finally
                        {
                            for (Window child : owner.getOwnedWindows())
                            {
                                if (child.isShowing())
                                {
                                    child.dispose();
                                }
                            }
                        }
                    });
                    closeInventory.setRepeats(false);
                    closeInventory.start();
                    try
                    {
                        Action inventoryAction = grid.getActionMap().get("inventory");
                        assertNotNull(inventoryAction);
                        inventoryAction.actionPerformed(new ActionEvent(grid, ActionEvent.ACTION_PERFORMED, "inventory"));
                        assertTrue(inventoryShown.get(), "Inventory action must open its dialog");
                        assertTrue(owner.isShowing());
                        assertFalse(UIStateMachine.isDialogOpened());
                    }
                    finally
                    {
                        closeInventory.stop();
                    }
                }
                finally
                {
                    if (frame == null)
                    {
                        frame = WindowBuilder.getFrame();
                        grid = WindowBuilder.getGridCanvas();
                        weather = WindowBuilder.getWeatherCanvas();
                    }
                    if (frame != null && frame != previousFrame)
                    {
                        frame.removeWindowListener(net.ck.mtbg.ui.controllers.GameController.getCurrent());
                        frame.dispose();
                    }
                    if (grid != null && grid != previousGrid && EventBus.getDefault().isRegistered(grid))
                    {
                        EventBus.getDefault().unregister(grid);
                    }
                    if (weather != null && weather != previousWeather && EventBus.getDefault().isRegistered(weather))
                    {
                        EventBus.getDefault().unregister(weather);
                    }
                    WindowBuilder.setFrame(previousFrame);
                    WindowBuilder.setGridCanvas(previousGrid);
                    WindowBuilder.setWeatherCanvas(previousWeather);
                    WindowBuilder.setTextArea(previousText);
                    WindowBuilder.setTextField(previousInput);
                    WindowBuilder.setUndoButton(previousUndo);
                    WindowBuilder.setStopMusicButton(previousStop);
                    WindowBuilder.setStartMusicButton(previousStart);
                    WindowBuilder.setIncreaseVolumeButton(previousIncrease);
                    WindowBuilder.setDecreaseVolumeButton(previousDecrease);
                    WindowBuilder.setLoadButton(previousLoad);
                    WindowBuilder.setSaveButton(previousSave);
                    WindowBuilder.setEffectsOverlay(previousEffects);
                    WindowBuilder.setLayeredPane(previousLayer);
                    ImageUtils.setTileTypeImages(previousImages);
                    WeatherUtils.setTypes(previousWeatherImages);
                    controller.setCurrentAction(previousAction);
                    if (!controllerRegistered && EventBus.getDefault().isRegistered(controller))
                    {
                        EventBus.getDefault().unregister(controller);
                    }
                }
            });
            SwingUtilities.invokeAndWait(() -> Thread.currentThread().setUncaughtExceptionHandler(previousHandler.get()));
            if (failure.get() != null)
            {
                throw new AssertionError("Game window dialog assertions failed", failure.get());
            }
            if (uncaught.get() != null)
            {
                throw new AssertionError("Unexpected Swing event dispatch exception", uncaught.get());
            }
        }
        finally
        {
            if (previousHandler.get() != null)
            {
                SwingUtilities.invokeAndWait(() -> Thread.currentThread().setUncaughtExceptionHandler(previousHandler.get()));
            }
            timer.stop();
            TimerManager.setIdleTimer(oldTimer);
            UIStateMachine.setUiState(oldState);
            UIStateMachine.setUiOpen(oldOpen);
            UIStateMachine.setDialogOpened(oldDialog);
            UIStateMachine.setSelectTile(oldSelection);
            UIStateMachine.setMouseOutsideOfGrid(oldMouseOutside);
            UIStateMachine.setMouseOnEmptyGridField(oldMouseEmpty);
            TimerManager.setMissileInFlight(oldMissile);
            TimerManager.setHitMissInFlight(oldHit);
        }
    }
}
