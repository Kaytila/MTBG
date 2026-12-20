package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.ui.components.game.StatsPane;
import net.ck.mtbg.ui.renderers.game.StatsPaneListCellRenderer;

import javax.swing.*;
import java.awt.*;

@Log4j2
@Getter
@Setter
public class StatsDialog extends AbstractDialog
{
    private StatsPane statsPane;

    public StatsDialog(JFrame owner, String title, boolean modal)
    {
        super(owner, title, modal);
        statsPane = new StatsPane();
        contentPanel.add(statsPane.initializeScrollPane(), BorderLayout.CENTER);
        statsPane.setVisible(true);

        StatsPaneListCellRenderer listCellRenderer = new StatsPaneListCellRenderer(statsPane);
        statsPane.setCellRenderer(listCellRenderer);

        addButtons();
    }
}
