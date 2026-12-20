package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.map.Message;

import javax.swing.*;
import java.awt.*;

@Log4j2
@Getter
@Setter
public class MessageDialog extends AbstractDialog
{


    public MessageDialog(JFrame owner, String title, boolean modal, Message message1)
    {
        super(owner, title, modal);
        JTextArea text = new JTextArea(message1.getDescription());
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        contentPanel.add(new JScrollPane(text), BorderLayout.CENTER);
        addButtons();
    }


}
