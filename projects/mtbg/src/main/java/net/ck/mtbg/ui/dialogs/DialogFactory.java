package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.map.Message;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;

import javax.swing.*;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/**
 * Creates and shows dialogs on the Swing event dispatch thread. Modal calls return after closing.
 * New dialogs are blocked during tile selection except for the inventory used to choose a drop item.
 */
@Log4j2
@Getter
@Setter
public class DialogFactory
{
    public static AbstractDialog createDialog(JFrame owner, String title, boolean modal, AbstractKeyboardAction action, Message message, LifeForm npc)
    {
        if (!SwingUtilities.isEventDispatchThread())
        {
            FutureTask<AbstractDialog> task = new FutureTask<>(() -> createDialog(owner, title, modal, action, message, npc));
            try
            {
                SwingUtilities.invokeAndWait(task);
                return task.get();
            }
            catch (InterruptedException ex)
            {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while opening dialog", ex);
            }
            catch (InvocationTargetException ex)
            {
                throw new IllegalStateException("Could not open dialog", ex.getCause());
            }
            catch (ExecutionException ex)
            {
                if (ex.getCause() instanceof RuntimeException runtime)
                {
                    throw runtime;
                }
                if (ex.getCause() instanceof Error error)
                {
                    throw error;
                }
                throw new IllegalStateException("Could not open dialog", ex.getCause());
            }
        }
        //redundant but just to be sure
        if (UIStateMachine.isDialogOpened() == true)
        {
            return null;
        }

        //redundant but just to be sure
        if (UIStateMachine.isSelectTile() && !("Inventory".equals(title)
                && action != null && action.getType() == KeyboardActionType.DROP))
        {
            return null;
        }


        UIStateMachine.setDialogOpened(true);
        try
        {
            AbstractDialog dialog = createDialogForTitle(owner, title, modal, action, message, npc);
            UIStateMachine.setDialogOpened(false);
            dialog.showDialog();
            return dialog;
        }
        catch (RuntimeException | Error ex)
        {
            UIStateMachine.setDialogOpened(false);
            throw ex;
        }
    }

    private static AbstractDialog createDialogForTitle(JFrame owner, String title, boolean modal, AbstractKeyboardAction action, Message message, LifeForm npc)
    {
        switch (title)
        {
            case "Z-Stats":
            {
                //dialog.addButtons();
                return new StatsDialog(owner, title, modal);
            }
            case "Inventory":
            {
                //dialog.addButtons();
                return new InventoryDialog(owner, title, modal, action);
            }

            case "Equipment":
            {
                return new EQDialog(owner, title, modal);
            }

            case "Spellbook":
            {
                return new SpellDialog(owner, title, modal, action);
            }

            case "Message":
            {
                return new MessageDialog(owner, title, modal, message);
            }

            case "Talk":
            {
                return new TalkDialog(owner, title, modal, npc);
            }

            case "Skilltree":
            {
                return new Skilldialog(owner, title, modal, action);
            }

            case "Options":
            {
                return new OptionsDialog(owner, title, modal);
            }

            case "Map":
            {
                return new MapDialog(owner, title, modal, Game.getCurrent().getCurrentMap());
            }

            case "Edit Map":
            {
                return new MapEditDialog(owner, title, modal);
            }

            case "Edit NPC":
            {
                return new NPCEditDialog(owner, title, modal);
            }

            default:
            {
                throw new IllegalArgumentException("not expected value during Dialog Creation: " + title);
            }
        }
    }
}
