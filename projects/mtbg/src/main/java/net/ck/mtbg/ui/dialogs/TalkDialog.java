package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.ui.listeners.game.ChatInputFieldListener;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

@Getter
@Setter
public class TalkDialog extends AbstractDialog
{
    private JTextArea textArea;
    private JTextField textField;
    private LifeForm npc;

    public TalkDialog(JFrame owner, String title, boolean modal, LifeForm npc)
    {
        super(owner, title, modal);
        this.npc = npc;
        setSize(600, 450);

        textField = new JTextField();
        textArea = new JTextArea();
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setEditable(false);
        textField.addActionListener(new ChatInputFieldListener(this, textField, textArea, npc));
        contentPanel.add(textField, BorderLayout.NORTH);
        contentPanel.add(new JScrollPane(textArea), BorderLayout.CENTER);
        addButtons();
        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowOpened(WindowEvent event)
            {
                textField.requestFocusInWindow();
            }
        });
    }
}
