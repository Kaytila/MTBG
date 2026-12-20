package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.map.AutoMap;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.ui.components.game.AutoMapCanvas;
import net.ck.mtbg.ui.listeners.game.AutoMapCanvasMouseListener;

import javax.swing.*;
import java.awt.*;

@Log4j2
@Getter
@Setter
public class MapDialog extends AbstractDialog
{
    public MapDialog(JFrame owner, String title, boolean modal, Map map)
    {
        super(owner, title, modal);
        setSize(500, 500);

        AutoMap autoMap = null;
        boolean found = false;
        for (AutoMap m : Game.getCurrent().getAutomaps())
        {
            if (m.getName().equals(map.getName()))
            {
                logger.debug("automap already exists");
                found = true;
                autoMap = m;
                break;
            }
        }

        if (!(found))
        {
            autoMap = new AutoMap(map);
        }

        // Keep cached AutoMap instances in sync with current discovered state.
        autoMap.syncDiscoveredFrom(map);

        AutoMapCanvas autoMapCanvas = new AutoMapCanvas(autoMap);
        autoMapCanvas.addMouseListener(new AutoMapCanvasMouseListener(autoMapCanvas));
        autoMapCanvas.setPreferredSize(autoMapCanvas.getSize());
        contentPanel.add(new JScrollPane(autoMapCanvas), BorderLayout.CENTER);
        addButtons();
    }
}
