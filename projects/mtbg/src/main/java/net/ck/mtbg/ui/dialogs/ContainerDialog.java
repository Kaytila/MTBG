package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.entities.Inventory;
import net.ck.mtbg.ui.components.game.InventoryPane;
import net.ck.mtbg.ui.renderers.game.InventoryPaneListCellRenderer;

import javax.swing.*;
import java.awt.*;

@Log4j2
@Getter
@Setter
public class ContainerDialog extends AbstractDialog
{

    /**
     * Might be that I can reuse the full inventory dialog again
     * <a href="https://stackoverflow.com/questions/8976874/show-two-dialogs-on-top-of-each-other-using-java-swing">
     * https://stackoverflow.com/questions/8976874/show-two-dialogs-on-top-of-each-other-using-java-swing</a>
     *
     * @param owner     - the owning inventory dialog
     * @param title     - the title string for the dialog
     * @param modal     - modal or not
     * @param inventory - whats the inventory in question
     */
    public ContainerDialog(AbstractDialog owner, String title, boolean modal, Inventory inventory)
    {
        super(owner, title, modal);
        Frame frame = JOptionPane.getFrameForComponent(owner);
        InventoryPane invP = new InventoryPane(frame, inventory, this, null);
        contentPanel.add(invP.initializeScrollPane(), BorderLayout.CENTER);

        InventoryPaneListCellRenderer listCellRenderer = new InventoryPaneListCellRenderer();
        invP.setCellRenderer(listCellRenderer);

        addButtons();
    }
}
