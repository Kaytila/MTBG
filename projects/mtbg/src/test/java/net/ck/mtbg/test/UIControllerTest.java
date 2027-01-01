package net.ck.mtbg.test;

import net.ck.mtbg.backend.actions.PlayerAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.applications.MapEditorApplication;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.entities.skills.AbstractSpell;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.backend.time.IdleTimer;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.ui.components.mapeditor.MapEditorCanvas;
import net.ck.mtbg.ui.controllers.CharacterEditorController;
import net.ck.mtbg.ui.controllers.GameController;
import net.ck.mtbg.ui.controllers.MapEditorController;
import net.ck.mtbg.ui.state.UIState;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.graphics.AdvanceTurnEvent;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import net.ck.mtbg.util.ui.ControllerDelegator;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UIControllerTest
{
    private TestGameFixture fixture;
    private RecordingController controller;
    private GameController singleton;
    private boolean singletonRegistered;
    private UIState originalState;
    private boolean originalOpen;
    private boolean originalSelection;
    private boolean originalDialog;
    private boolean originalMouseOutside;
    private boolean originalMouseEmpty;
    private MapTile originalSelectedTile;
    private boolean originalMissile;
    private boolean originalHit;
    private IdleTimer originalIdle;
    private IdleTimer idle;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        originalState = UIStateMachine.getUiState();
        originalOpen = UIStateMachine.isUiOpen();
        originalSelection = UIStateMachine.isSelectTile();
        originalDialog = UIStateMachine.isDialogOpened();
        originalMouseOutside = UIStateMachine.isMouseOutsideOfGrid();
        originalMouseEmpty = UIStateMachine.isMouseOnEmptyGridField();
        originalSelectedTile = UIStateMachine.getCurrentSelectedTile();
        originalMissile = TimerManager.isMissileInFlight();
        originalHit = TimerManager.isHitMissInFlight();
        originalIdle = TimerManager.getIdleTimer();
        fixture = new TestGameFixture(8, 8);
        singleton = GameController.getCurrent();
        singletonRegistered = EventBus.getDefault().isRegistered(singleton);
        if (singletonRegistered)
        {
            EventBus.getDefault().unregister(singleton);
        }
        controller = new RecordingController();
        idle = new IdleTimer(60_000, event ->
        {
        });
        TimerManager.setIdleTimer(idle);
        TimerManager.setMissileInFlight(false);
        TimerManager.setHitMissInFlight(false);
        UIStateMachine.setUiState(UIState.OPENED);
        UIStateMachine.setSelectTile(false);
        UIStateMachine.setDialogOpened(false);
        UIStateMachine.setMouseOutsideOfGrid(false);
        UIStateMachine.setMouseOnEmptyGridField(false);
        UIStateMachine.setCurrentSelectedTile(null);
    }

    @AfterEach
    void tearDown()
    {
        idle.stop();
        TimerManager.setIdleTimer(originalIdle);
        TimerManager.setMissileInFlight(originalMissile);
        TimerManager.setHitMissInFlight(originalHit);
        EventBus.getDefault().unregister(controller);
        if (singletonRegistered)
        {
            EventBus.getDefault().register(singleton);
        }
        fixture.close();
        UIStateMachine.setUiState(originalState);
        UIStateMachine.setUiOpen(originalOpen);
        UIStateMachine.setSelectTile(originalSelection);
        UIStateMachine.setDialogOpened(originalDialog);
        UIStateMachine.setMouseOutsideOfGrid(originalMouseOutside);
        UIStateMachine.setMouseOnEmptyGridField(originalMouseEmpty);
        UIStateMachine.setCurrentSelectedTile(originalSelectedTile);
    }

    @Test
    void missileAndHitAnimationBlockInputAndTurnDispatch()
    {
        TurnEvents events = new TurnEvents();
        EventBus.getDefault().register(events);
        try
        {
            for (boolean missile : List.of(true, false))
            {
                TimerManager.setMissileInFlight(missile);
                TimerManager.setHitMissInFlight(!missile);
                SearchAction action = new SearchAction();
                controller.onMessageEvent(action);
                controller.runActualAction(action);
                controller.createMovement();
                assertNull(controller.getCurrentAction());
                assertTrue(controller.actions.isEmpty());
                assertTrue(events.actions.isEmpty());
                assertFalse(action.isHaveNPCAction());
            }
        }
        finally
        {
            EventBus.getDefault().unregister(events);
        }
    }

    @Test
    void searchDispatchesImmediatelyAndRetainsSelectedAction()
    {
        SearchAction action = new SearchAction();
        action.setHaveNPCAction(true);
        controller.onMessageEvent(action);
        assertSame(action, controller.getCurrentAction());
        assertFalse(action.isHaveNPCAction());
        assertEquals(List.of(action), controller.actions);
    }

    @Test
    void pendingActionAndOpenDialogBlockOtherKeyboardActions()
    {
        SearchAction pending = new SearchAction();
        controller.setCurrentAction(pending);
        controller.onMessageEvent(new SearchAction());
        assertSame(pending, controller.getCurrentAction());
        assertTrue(controller.actions.isEmpty());

        controller.setCurrentAction(null);
        UIStateMachine.setDialogOpened(true);
        controller.onMessageEvent(new SearchAction());
        assertNull(controller.getCurrentAction());
        assertTrue(controller.actions.isEmpty());
    }

    @Test
    void spaceAndEnterSetNpcTurnFlagWhenNoSelectionIsActive()
    {
        SpaceAction space = new SpaceAction();
        controller.onMessageEvent(space);
        assertTrue(space.isHaveNPCAction());
        assertEquals(List.of(space), controller.actions);

        EnterAction enter = new EnterAction();
        ControllerDelegator.handleKeyBoardActionENTER(controller, enter);
        assertTrue(enter.isHaveNPCAction());
        UIStateMachine.setSelectTile(true);
        EnterAction duringSelection = new EnterAction();
        ControllerDelegator.handleKeyBoardActionENTER(controller, duringSelection);
        assertFalse(duringSelection.isHaveNPCAction());
    }

    @Test
    void selectionGuardsPreserveCurrentActionAndSelection()
    {
        SearchAction pending = new SearchAction();
        controller.setCurrentAction(pending);
        UIStateMachine.setSelectTile(true);
        for (AbstractKeyboardAction action : List.of(new SearchAction(), new MoveAction(), new DropAction(),
                new SpellbookAction(), new CastAction()))
        {
            switch (action.getType())
            {
                case SEARCH -> ControllerDelegator.handleKeyBoardActionSEARCH(controller, action);
                case MOVE -> ControllerDelegator.handleKeyBoardActionMOVE(controller, action);
                case DROP -> ControllerDelegator.handleKeyBoardActionDROP(controller, action);
                case SPELLBOOK -> ControllerDelegator.handleKeyBoardActionSPELLBOOK(controller, action);
                case CAST -> ControllerDelegator.handleKeyBoardActionCAST(controller, action);
                default -> fail("Unexpected action " + action.getType());
            }
            assertSame(pending, controller.getCurrentAction());
            assertTrue(UIStateMachine.isSelectTile());
        }
        assertTrue(controller.actions.isEmpty());
    }

    @Test
    void selectionBlocksDialogCommandsThroughKeyboardDispatch()
    {
        SearchAction pending = new SearchAction();
        controller.setCurrentAction(pending);
        UIStateMachine.setSelectTile(true);
        for (AbstractKeyboardAction action : List.of(new OptionsAction(), new MapAction(), new InventoryAction(),
                new ZStatsAction(), new EQAction(), new SpellbookAction(), new SkillTreeAction(), new DropAction(),
                new CastAction()))
        {
            controller.onMessageEvent(action);
            assertSame(pending, controller.getCurrentAction(), action.getType().toString());
            assertTrue(UIStateMachine.isSelectTile());
            assertFalse(UIStateMachine.isDialogOpened());
        }
        assertTrue(controller.actions.isEmpty());
    }

    @Test
    void selectingOpenAndSpellTargetsSetsActionData()
    {
        MapTile tile = fixture.map().mapTiles[4][5];
        OpenAction open = new OpenAction();
        controller.setCurrentAction(open);
        UIStateMachine.setSelectTile(true);
        ControllerDelegator.handleMouseReleasedActionOPEN(controller, tile);
        assertFalse(UIStateMachine.isSelectTile());
        assertTrue(open.isHaveNPCAction());
        assertEquals(new Point(4, 5), open.getGetWhere());
        assertSame(tile, open.getMapTile());

        AbstractSpell spell = new AbstractSpell();
        controller.setCurrentSpellInHand(spell);
        for (AbstractKeyboardAction action : List.of(new SpellbookAction(), new CastAction()))
        {
            controller.setCurrentAction(action);
            UIStateMachine.setSelectTile(true);
            if (action instanceof CastAction)
            {
                ControllerDelegator.handleMouseReleasedActionCAST(controller, tile);
            }
            else
            {
                ControllerDelegator.handleMouseReleasedActionSPELLBOOK(controller, tile);
            }
            assertFalse(UIStateMachine.isSelectTile());
            assertTrue(action.isHaveNPCAction());
            assertSame(spell, action.getCurrentSpell());
            assertEquals(new Point(4, 5), action.getGetWhere());
        }
    }

    @Test
    void spellSelectionCanBeConfirmedByMatchingKeyOrEnter()
    {
        MapTile target = fixture.map().mapTiles[4][5];
        AbstractSpell spell = new AbstractSpell();
        spell.setId(2);
        spell.setName("Heal");
        NPC npc = fixture.track(new NPC());
        npc.setMaxHealth(100);
        npc.setHealth(50);
        target.setLifeForm(npc);
        controller.setCurrentSpellInHand(spell);

        for (boolean spellbook : List.of(false, true))
        {
            for (boolean enter : List.of(false, true))
            {
                AbstractKeyboardAction pending = spellbook ? new SpellbookAction() : new CastAction();
                controller.setCurrentAction(pending);
                UIStateMachine.setCurrentSelectedTile(target);
                UIStateMachine.setSelectTile(true);
                controller.actions.clear();
                AbstractKeyboardAction key = enter ? new EnterAction()
                        : (spellbook ? new SpellbookAction() : new CastAction());

                controller.onMessageEvent(key);

                assertEquals(List.of(pending), controller.actions);
                assertFalse(UIStateMachine.isSelectTile());
                assertTrue(pending.isHaveNPCAction());
                assertSame(spell, pending.getCurrentSpell());
                assertEquals(new Point(4, 5), pending.getGetWhere());
                int previousHealth = npc.getHealth();
                Game.getCurrent().getCurrentPlayer().doAction(new PlayerAction(pending));
                assertEquals(previousHealth + 5, npc.getHealth());
            }
        }
    }

    @Test
    void invalidKeyboardSpellTargetsRemainInSelectionWithoutDispatch()
    {
        AbstractSpell spell = new AbstractSpell();
        controller.setCurrentSpellInHand(spell);
        CastAction pending = new CastAction();
        controller.setCurrentAction(pending);
        UIStateMachine.setSelectTile(true);

        UIStateMachine.setCurrentSelectedTile(null);
        controller.onMessageEvent(new EnterAction());
        assertTrue(controller.actions.isEmpty());
        assertTrue(UIStateMachine.isSelectTile());
        assertSame(pending, controller.getCurrentAction());

        MapTile target = fixture.map().mapTiles[4][5];
        target.setHidden(true);
        UIStateMachine.setCurrentSelectedTile(target);
        controller.onMessageEvent(new CastAction());
        assertTrue(controller.actions.isEmpty());
        assertTrue(UIStateMachine.isSelectTile());

        target.setHidden(false);
        controller.setCurrentSpellInHand(null);
        controller.onMessageEvent(new EnterAction());
        assertTrue(controller.actions.isEmpty());
        assertTrue(UIStateMachine.isSelectTile());
        assertSame(pending, controller.getCurrentAction());
    }

    @Test
    void wrongSpellConfirmationKeyDoesNotChangePendingAction()
    {
        controller.setCurrentSpellInHand(new AbstractSpell());
        controller.setCurrentAction(new CastAction());
        UIStateMachine.setCurrentSelectedTile(fixture.map().mapTiles[4][5]);
        UIStateMachine.setSelectTile(true);
        controller.onMessageEvent(new SpellbookAction());
        assertTrue(controller.actions.isEmpty());
        assertTrue(UIStateMachine.isSelectTile());
    }

    @Test
    void talkOnEmptyTileDoesNotOpenDialog()
    {
        controller.setCurrentAction(new TalkAction());
        UIStateMachine.setSelectTile(true);
        ControllerDelegator.handleMouseReleasedActionTALK(controller, fixture.map().mapTiles[2][2]);
        assertFalse(UIStateMachine.isDialogOpened());
        assertTrue(UIStateMachine.isSelectTile());
        assertEquals(net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType.NULL,
                controller.getCurrentAction().getType());
    }

    @Test
    void attackRangeUsesEquippedWeaponOrDefault()
    {
        Game.getCurrent().getCurrentPlayer().setWeapon(null);
        assertEquals(1, controller.getAttackRange());
        Weapon weapon = new Weapon();
        weapon.setType(WeaponTypes.RANGED);
        weapon.setRange(6);
        Game.getCurrent().getCurrentPlayer().setWeapon(weapon);
        assertEquals(6, controller.getAttackRange());
    }

    @Test
    void gameWindowFocusTransitionsUpdateStateAndIdleTimer()
    {
        controller.windowActivated(null);
        assertEquals(UIState.ACTIVATED, UIStateMachine.getUiState());
        assertTrue(idle.isRunning());
        controller.windowDeactivated(null);
        assertEquals(UIState.DEACTIVATED, UIStateMachine.getUiState());
        assertFalse(idle.isRunning());
        controller.windowDeiconified(null);
        assertEquals(UIState.DEICONIFIED, UIStateMachine.getUiState());
        assertTrue(idle.isRunning());
        controller.windowIconified(null);
        assertEquals(UIState.ICONIFIED, UIStateMachine.getUiState());
        assertFalse(idle.isRunning());
        UIStateMachine.setSelectTile(true);
        controller.windowActivated(null);
        assertFalse(idle.isRunning());
        controller.windowClosed(null);
        assertEquals(UIState.CLOSED, UIStateMachine.getUiState());
        assertFalse(UIStateMachine.isSelectTile());
    }

    @Test
    void openingCharacterEditorChangesUiState()
    {
        new CharacterEditorController().windowOpened(null);
        assertEquals(UIState.CHARACTEREDITOR, UIStateMachine.getUiState());
    }

    @Test
    void mapEditorResizesCanvasAndResetsScrollAfterLoading() throws Exception
    {
        MapEditorApplication application = MapEditorApplication.getCurrent();
        Map original = application.getMap();
        try
        {
            application.setMap(fixture.map());
            SwingUtilities.invokeAndWait(() ->
            {
                MapEditorController editor = new MapEditorController();
                JPanel panel = new JPanel();
                MapEditorCanvas canvas = new MapEditorCanvas();
                editor.setLeftPanel(panel);
                editor.setMapEditorCanvas(canvas);
                editor.setSplitPane(new JSplitPane());
                editor.setScrollPositionX(4);
                editor.setScrollPositionY(5);
                editor.updateUIAfterLoadingMap();
                Dimension size = new Dimension(8 * GameConfiguration.tileSize + GameConfiguration.editorScrollbarSize,
                        8 * GameConfiguration.tileSize + GameConfiguration.editorScrollbarSize);
                assertEquals(size, panel.getPreferredSize());
                assertEquals(size, panel.getMinimumSize());
                assertEquals(size, canvas.getPreferredSize());
                assertEquals(0, editor.getScrollPositionX());
                assertEquals(0, editor.getScrollPositionY());
                editor.incrementScrollPositionY();
                assertEquals(1, editor.getScrollPositionY());
                editor.decrementScrollPositionY();
                assertEquals(0, editor.getScrollPositionY());
                editor.calculateMaxMapSize();
            });
        }
        finally
        {
            application.setMap(original);
        }
    }

    private static class RecordingController extends GameController
    {
        final List<AbstractKeyboardAction> actions = new ArrayList<>();

        @Override
        public void runActions(AbstractKeyboardAction action)
        {
            actions.add(action);
        }

        void runActualAction(AbstractKeyboardAction action)
        {
            super.runActions(action);
        }
    }

    public static class TurnEvents
    {
        final List<AdvanceTurnEvent> actions = new ArrayList<>();

        @Subscribe
        public void onTurn(AdvanceTurnEvent event)
        {
            actions.add(event);
        }
    }
}
