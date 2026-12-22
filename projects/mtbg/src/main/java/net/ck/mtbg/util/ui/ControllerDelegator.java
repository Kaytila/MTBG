package net.ck.mtbg.util.ui;

import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.ui.controllers.GameController;
import net.ck.mtbg.ui.dialogs.DialogFactory;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;
import net.ck.mtbg.util.utils.CursorUtils;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.util.utils.NPCUtils;

import java.awt.*;
import java.awt.event.WindowEvent;

@Log4j2
public class ControllerDelegator
{
    public static void handleKeyboardActionPUSH(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }

            //logger.info("select tile is active, dont do anything");
            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);

            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            //logger.info("get");
            TimerManager.getIdleTimer().stop();
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);
            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }
    }

    public static void handleKeyBoardActionGET(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            //logger.info("select tile is active, dont do anything");
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            //TODO this needs to be done in every keyboard command if selectTile is active
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }
            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            Point screenPosition = MapUtils.calculateUIPositionFromMapOffset(tile.getMapPosition());
            gameController.getCurrentAction().setTargetCoordinates(new Point(screenPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2), screenPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)));
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            //logger.info("get");
            TimerManager.getIdleTimer().stop();
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }
    }

    /**
     * takes care of look action, both initial pressing of L and pressing L a second time
     *
     * @param gameController the controller class
     * @param action         keyboard action
     */
    public static void handleKeyBoardActionLOOK(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile == null)
            {
                logger.debug("null tile");
                return;
            }
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }
            //logger.info("select tile is active, dont do anything");
            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            Point screenPosition = MapUtils.calculateUIPositionFromMapOffset(tile.getMapPosition());
            gameController.getCurrentAction().setTargetCoordinates(new Point(screenPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2), screenPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)));
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());

        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            //logger.info("get");
            TimerManager.getIdleTimer().stop();
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }
    }

    public static void handleKeyBoardActionTALK(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }

            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(false);
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Talk", true, gameController.getCurrentAction(), null, tile.getLifeForm());
            logger.info("talk: {}", "");
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            TimerManager.getIdleTimer().stop();
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }
    }

    public static void handleKeyBoardActionMOVE(
            GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile())
        {
            logger.info("Tile selection is already active");
            return;
        }

        if (UIStateMachine.isMouseOutsideOfGrid())
        {
            CursorUtils.centerCursorOnPlayer();
        }

        action.setHaveNPCAction(false);
        TimerManager.getIdleTimer().stop();
        gameController.setCurrentAction(action);
        UIStateMachine.setSelectTile(true);

        Point mouse = MouseInfo.getPointerInfo().getLocation();
        Point relativeMouse = CursorUtils.calculateRelativeMousePosition(mouse);
        UIStateMachine.setCurrentSelectedTile(
                MapUtils.calculateMapTileUnderCursor(relativeMouse));
        WindowBuilder.getGridCanvas().paint(
                relativeMouse.x - 10, relativeMouse.y - 10,
                GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);
        CursorUtils.calculateCursorFromGridPosition(
                Game.getCurrent().getCurrentPlayer(), mouse);
    }

    public static void handleKeyBoardActionATTACK(GameController gameController, AbstractKeyboardAction action)
    {
        //second time a is pressed
        //action is already set
        if (UIStateMachine.isSelectTile() == true)
        {
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }
            logger.info("select tile is active, allow attack");
            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            Point screenPosition = MapUtils.calculateUIPositionFromMapOffset(tile.getMapPosition());
            gameController.getCurrentAction().setTargetCoordinates(new Point(screenPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2), screenPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)));
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            var player = Game.getCurrent().getCurrentPlayer();
            var weapon = player.getWeapon();

            Point canvas = WindowBuilder.getGridCanvas().getLocationOnScreen();
            Point playerCenter = NPCUtils.calculatePlayerPosition();
            Point playerScreen = new Point(
                    canvas.x + playerCenter.x,
                    canvas.y + playerCenter.y);

            Point mouse = MouseInfo.getPointerInfo().getLocation();
            if (UIStateMachine.isMouseOutsideOfGrid()
                    || weapon == null
                    || weapon.getType() != WeaponTypes.RANGED)
            {
                CursorUtils.moveMouse(playerScreen);
                UIStateMachine.setMouseOutsideOfGrid(false);
                mouse = playerScreen;
            }

            action.setHaveNPCAction(false);
            TimerManager.getIdleTimer().stop();

            if (weapon != null && weapon.getType() == WeaponTypes.RANGED)
            {
                action.setOldMousePosition(mouse);
                action.setSourceCoordinates(playerCenter);
            }

            gameController.setCurrentAction(action);
            UIStateMachine.setSelectTile(true);

            mouse = CursorUtils.limitMouseMovementToRange(gameController.getAttackRange(), mouse);
            Point relativeMouse = CursorUtils.calculateRelativeMousePosition(mouse);
            MapTile tile = MapUtils.calculateMapTileUnderCursor(relativeMouse);

            if (tile == null)
            {
                CursorUtils.moveMouse(playerScreen);
                mouse = playerScreen;
                relativeMouse = CursorUtils.calculateRelativeMousePosition(mouse);
                tile = MapUtils.calculateMapTileUnderCursor(relativeMouse);
            }

            UIStateMachine.setCurrentMousePosition(mouse);
            UIStateMachine.setCurrentSelectedTile(tile);
            WindowBuilder.getGridCanvas().paint();
            CursorUtils.calculateCursorFromGridPosition(player, mouse);
        }
    }

    public static void handleKeyBoardActionSEARCH(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {

        }
        else
        {
            action.setHaveNPCAction(false);
            gameController.setCurrentAction(action);
        }
    }

    public static void handleKeyBoardActionESC(GameController gameController, AbstractKeyboardAction action)
    {
        //logger.info("ESC Pressed");
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("selection is true");
            UIStateMachine.setSelectTile(false);
            gameController.setMovementForSelectTile(false);
            TimerManager.getIdleTimer().start();
            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(null);
        }
        else
        {
            logger.info("stopping game");
            WindowBuilder.getFrame().dispatchEvent(new WindowEvent(WindowBuilder.getFrame(), WindowEvent.WINDOW_CLOSING));
            Game.getCurrent().stopGame();
        }
    }

    public static void handleKeyBoardActionENTER(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            if (isSelectingSpellTarget(gameController))
            {
                confirmSpellTarget(gameController);
            }
            else
            {
                logger.info("handleKeyBoardActionENTER - select tile is active, dont do anything");
            }
        }
        else
        {
            action.setHaveNPCAction(true);
        }
    }

    public static void handleKeyBoardActionDROP(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionDROP - select tile is active, dont do anything");
        }
        else
        {
            TimerManager.getIdleTimer().stop();
            action.setHaveNPCAction(false);
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
            gameController.setCurrentItemInHand(null);
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Inventory", true, action, null, null);
        }
    }

    public static void handleKeyBoardActionSPELLBOOK(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            if (gameController.getCurrentAction() != null
                    && gameController.getCurrentAction().getType() == KeyboardActionType.SPELLBOOK)
            {
                confirmSpellTarget(gameController);
            }
            else
            {
                logger.info("handleKeyBoardActionSPELLBOOK - select tile is active, dont do anything");
            }
        }
        else
        {
            action.setHaveNPCAction(false);
            logger.info("spellbook as separate event type, lets not add this to the action queue");
            TimerManager.getIdleTimer().stop();
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Spellbook", true, action, null, null);
            logger.info("spellbook dialog done");

            if (GameController.getCurrent().getCurrentSpellInHand() != null)
            {
                logger.debug(() -> "spell is in hand, do something with it");
                logger.debug("test");
                UIStateMachine.setSelectTile(true);
                UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
                WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

                CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
                gameController.setCurrentAction(action);
            }
            else
            {
                logger.debug("@Simon - current spell in hand is null! that is not possible");
            }
        }
    }

    public static void handleKeyBoardActionCAST(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            if (gameController.getCurrentAction() != null
                    && gameController.getCurrentAction().getType() == KeyboardActionType.CAST)
            {
                confirmSpellTarget(gameController);
            }
            else
            {
                logger.info("handleKeyBoardActionCAST - select tile is active, dont do anything");
            }
        }
        else
        {
            if (gameController.getCurrentSpellInHand() == null)
            {
                logger.debug("no spell ready");
                TimerManager.getIdleTimer().stop();
                TimerManager.getIdleTimer().start();
            }
            else
            {
                action.setHaveNPCAction(false);

                TimerManager.getIdleTimer().stop();
                UIStateMachine.setSelectTile(true);
                UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
                WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

                CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
                gameController.setCurrentAction(action);
            }
        }
    }

    public static boolean isSelectingSpellTarget(GameController gameController)
    {
        AbstractKeyboardAction current = gameController.getCurrentAction();
        return UIStateMachine.isSelectTile() && current != null
                && (current.getType() == KeyboardActionType.CAST || current.getType() == KeyboardActionType.SPELLBOOK);
    }

    private static void confirmSpellTarget(GameController gameController)
    {
        MapTile tile = UIStateMachine.getCurrentSelectedTile();
        if (tile == null || tile.getMapPosition() == null
                || MapUtils.getMapTileByCoordinatesAsPoint(tile.getMapPosition()) != tile || tile.isHidden())
        {
            logger.debug("Cannot cast on an invalid or hidden tile");
            return;
        }
        if (gameController.getCurrentSpellInHand() == null)
        {
            logger.warn("Cannot cast without a selected spell");
            return;
        }
        AbstractKeyboardAction current = gameController.getCurrentAction();
        if (current.getType() == KeyboardActionType.CAST)
        {
            handleMouseReleasedActionCAST(gameController, tile);
        }
        else
        {
            handleMouseReleasedActionSPELLBOOK(gameController, tile);
        }
        TimerManager.getIdleTimer().stop();
        gameController.runActions(current);
    }


    public static void handleKeyBoardActionMOVEMENT(GameController gameController, AbstractKeyboardAction action)
    {

    }

    public static void handleKeyBoardActionZSTATS(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionZSTATS - select tile is active, dont do anything");
        }
        else
        {
            action.setHaveNPCAction(false);

            logger.info("zstats as separate event type, lets not add this to the action queue");
            TimerManager.getIdleTimer().stop();
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Z-Stats", true, action, null, null);
            logger.info("stats: {}", Game.getCurrent().getCurrentPlayer().getAttributes());
        }
    }

    public static void handleKeyBoardActionINVENTORY(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionINVENTORY - select tile is active, dont do anything");
        }
        else
        {
            TimerManager.getIdleTimer().stop();
            action.setHaveNPCAction(false);
            logger.info("inventory as separate event type, lets not add this to the action queue");

            DialogFactory.createDialog(WindowBuilder.getFrame(), "Inventory", true, action, null, null);
            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        }
    }

    public static void handleKeyBoardActionYANK(GameController gameController, AbstractKeyboardAction action)
    {
        TimerManager.getIdleTimer().stop();
        //CursorUtils.centerCursorOnPlayer();
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.debug("do the yank");
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }

            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            //logger.info("get");
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }
    }

    public static void handleKeyBoardActionEQ(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionEQ - select tile is active, dont do anything");
        }
        else
        {
            TimerManager.getIdleTimer().stop();
            action.setHaveNPCAction(false);
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Equipment", true, action, null, null);
        }
    }

    public static void handleKeyBoardActionSPACE(GameController gameController, AbstractKeyboardAction action)
    {
        action.setHaveNPCAction(true);
    }

    public static void handleKeyBoardActionOPTIONS(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionOPTIONS - select tile is active, dont do anything");
        }
        else
        {
            TimerManager.getIdleTimer().stop();
            action.setHaveNPCAction(false);
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Options", true, null, null, null);
        }
    }

    public static void handleMouseReleasedActionPUSH(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
    }

    public static void handleMouseReleasedActionYank(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
    }

    public static void handleMouseReleasedActionGET(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
    }

    public static void handleMouseReleasedActionLOOK(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
    }

    public static void handleMouseReleasedActionDROP(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
        gameController.getCurrentAction().setAffectedItem(gameController.getCurrentItemInHand());
    }


    public static void handleMouseReleasedActionTALK(GameController gameController, MapTile tile)
    {
        boolean found = false;
        gameController.getCurrentAction().setHaveNPCAction(false);
        LifeForm npc = null;
        if (tile.getLifeForm() != null)
        {
            found = true;
            npc = tile.getLifeForm();
        }

        if (found)
        {
            logger.info("found the npc");
            UIStateMachine.setSelectTile(false);

            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            if (UIStateMachine.isDialogOpened() == true)
            {
                return;
            }
            else
            {
                DialogFactory.createDialog(WindowBuilder.getFrame(), "Talk", true, gameController.getCurrentAction(), null, npc);
                logger.info("talk: {}", "");
                TimerManager.getIdleTimer().stop();
            }
        }
        else
        {
            logger.info("no NPC here!");
            gameController.setCurrentAction(new AbstractKeyboardAction());
        }
    }

    public static void handleMouseReleasedActionMOVE(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(false);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
    }

    public static void handleMouseReleasedActionATTACK(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
        Point screenPosition = MapUtils.calculateUIPositionFromMapOffset(tile.getMapPosition());
        gameController.getCurrentAction().setTargetCoordinates(new Point(screenPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2), screenPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)));
    }

    public static void handleMouseReleasedActionSPELLBOOK(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
        gameController.getCurrentAction().setCurrentSpell(gameController.getCurrentSpellInHand());
        logger.debug("calling click event");
    }

    public static void handleMouseReleasedActionCAST(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
        gameController.getCurrentAction().setCurrentSpell(gameController.getCurrentSpellInHand());
        logger.debug("calling click event");
    }

    public static void handleKeyBoardActionSKILLTREE(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionSKILLTREE - select tile is active, dont do anything");
        }
        else
        {
            action.setHaveNPCAction(false);
            logger.info("skilltree as separate event type, lets not add this to the action queue");
            TimerManager.getIdleTimer().stop();
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Skilltree", true, action, null, null);
            logger.info("skilltree dialog done");

            if (GameController.getCurrent().getCurrentSpellInHand() != null)
            {
                logger.debug(() -> "spell is in hand, do something with it");
                logger.debug("test");
                UIStateMachine.setSelectTile(true);
                UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
                WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);

                CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
                gameController.setCurrentAction(action);
            }
            else
            {
                logger.debug("no skill selected, but then again, should it?");
            }
        }

    }

    public static void handleKeyBoardActionOPEN(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }
            //logger.info("select tile is active, dont do anything");
            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);
            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            Point screenPosition = MapUtils.calculateUIPositionFromMapOffset(tile.getMapPosition());
            gameController.getCurrentAction().setTargetCoordinates(new Point(screenPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2), screenPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)));
            action.setMapTile(tile);
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            //logger.info("get");
            TimerManager.getIdleTimer().stop();
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);
            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }
    }

    public static void handleMouseReleasedActionOPEN(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
        gameController.getCurrentAction().setMapTile(tile);
        logger.debug("calling click event");
    }

    public static void handleKeyBoardActionMAP(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            logger.info("handleKeyBoardActionMAP - select tile is active, dont do anything");
        }
        else
        {
            TimerManager.getIdleTimer().stop();
            action.setHaveNPCAction(false);
            DialogFactory.createDialog(WindowBuilder.getFrame(), "Map", true, null, null, null);
        }
    }

    public static void handleKeyBoardActionJIMMY(GameController gameController, AbstractKeyboardAction action)
    {
        if (UIStateMachine.isSelectTile() == true)
        {
            MapTile tile = MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()));
            if (tile.isHidden())
            {
                logger.debug("hidden tile");
                return;
            }

            //logger.info("select tile is active, dont do anything");
            UIStateMachine.setSelectTile(false);
            gameController.getCurrentAction().setHaveNPCAction(true);

            gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
            TimerManager.getIdleTimer().stop();
            gameController.runActions(gameController.getCurrentAction());
        }
        else
        {
            if (UIStateMachine.isMouseOutsideOfGrid() == true)
            {
                CursorUtils.centerCursorOnPlayer();
            }
            action.setHaveNPCAction(false);
            //logger.info("get");
            TimerManager.getIdleTimer().stop();
            UIStateMachine.setSelectTile(true);
            UIStateMachine.setCurrentSelectedTile(MapUtils.calculateMapTileUnderCursor(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation())));
            WindowBuilder.getGridCanvas().paint(CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).x - 10, CursorUtils.calculateRelativeMousePosition(MouseInfo.getPointerInfo().getLocation()).y - 10, GameConfiguration.tileSize + 20, GameConfiguration.tileSize + 20);
            CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
            gameController.setCurrentAction(action);
        }

    }

    public static void handleMouseReleasedActionJIMMY(GameController gameController, MapTile tile)
    {
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
        gameController.getCurrentAction().setGetWhere(new Point(tile.getX(), tile.getY()));
        gameController.getCurrentAction().setMapTile(tile);
    }

    public static void handleKeyBoardActionYELL(GameController gameController, AbstractKeyboardAction action)
    {
        gameController.setCurrentAction(action);
        UIStateMachine.setSelectTile(false);
        gameController.getCurrentAction().setHaveNPCAction(true);
        CursorUtils.calculateCursorFromGridPosition(Game.getCurrent().getCurrentPlayer(), MouseInfo.getPointerInfo().getLocation());
    }
}
