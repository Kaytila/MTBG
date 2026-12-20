package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.ui.components.game.SpellbookPane;
import net.ck.mtbg.ui.listeners.game.LeftSpellBookPagePanelMouseListener;
import net.ck.mtbg.ui.listeners.game.RightSpellBookPageMouseListener;
import net.ck.mtbg.ui.renderers.game.SpellbookListCellRenderer;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;

import javax.swing.*;
import java.awt.*;

@Log4j2
@Getter
@Setter
public class SpellDialog extends AbstractDialog
{

    public SpellDialog(JFrame owner, String title, boolean modal, AbstractKeyboardAction action)
    {
        super(owner, title, modal);
        final SpellbookPane spellbookPane = new SpellbookPane(owner, this, action);
        JButton leftPagePanel = new JButton("<");
        LeftSpellBookPagePanelMouseListener leftPage = new LeftSpellBookPagePanelMouseListener(spellbookPane);
        leftPagePanel.addActionListener(leftPage);
        contentPanel.add(leftPagePanel, BorderLayout.WEST);
        JButton rightPagePanel = new JButton(">");
        RightSpellBookPageMouseListener rightPage = new RightSpellBookPageMouseListener(spellbookPane);
        rightPagePanel.addActionListener(rightPage);
        contentPanel.add(rightPagePanel, BorderLayout.EAST);

        SpellbookListCellRenderer listCellRenderer = new SpellbookListCellRenderer();
        spellbookPane.setCellRenderer(listCellRenderer);
        contentPanel.add(new JScrollPane(spellbookPane), BorderLayout.CENTER);

        addButtons();
    }

    private void printDebugData(JTable table)
    {
        int numRows = table.getRowCount();
        int numCols = table.getColumnCount();
        javax.swing.table.TableModel model = table.getModel();

        System.out.println("Value of data: ");
        for (int i = 0; i < numRows; i++)
        {
            System.out.print("    row " + i + ":");
            for (int j = 0; j < numCols; j++)
            {
                System.out.print("  " + model.getValueAt(i, j));
            }
            System.out.println();
        }
        System.out.println("--------------------------");
    }

}
