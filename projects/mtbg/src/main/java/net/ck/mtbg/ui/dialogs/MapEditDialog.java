package net.ck.mtbg.ui.dialogs;

import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.applications.MapEditorApplication;
import net.ck.mtbg.map.MapProperty;
import net.ck.mtbg.ui.components.mapeditor.LabeledEntryField;
import net.ck.mtbg.ui.components.mapeditor.LabeledEntryFieldFactory;

import javax.swing.*;
import java.awt.*;

@Log4j2
public class MapEditDialog extends AbstractDialog
{
    public MapEditDialog(JFrame owner, String title, boolean modal)
    {
        super(owner, title, modal);
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        for (MapProperty property : MapEditorApplication.getCurrent().getMap().getProperties())
        {
            LabeledEntryField field = LabeledEntryFieldFactory.createDefault(property);
            if (field != null)
            {
                content.add(field);
            }
        }
        contentPanel.add(new JScrollPane(content), BorderLayout.CENTER);
        JLabel notice = new JLabel("Changes are not saved.");
        notice.setForeground(new Color(235, 222, 190));
        contentPanel.add(notice, BorderLayout.NORTH);
        addButtons();
    }
}
