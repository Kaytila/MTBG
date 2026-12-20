package net.ck.mtbg.ui.dialogs;

import net.ck.mtbg.backend.entities.entities.NPCProperty;
import net.ck.mtbg.ui.components.mapeditor.LabeledEntryField;
import net.ck.mtbg.ui.components.mapeditor.LabeledEntryFieldFactory;
import net.ck.mtbg.ui.controllers.MapEditorController;

import javax.swing.*;
import java.awt.*;

public class NPCEditDialog extends AbstractDialog
{
    public NPCEditDialog(JFrame owner, String title, boolean modal)
    {
        super(owner, title, modal);
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        for (NPCProperty property : MapEditorController.getCurrent().getMapEditorCanvas().getSelectedTile().getLifeForm().getProperties())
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
