package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.ui.buttons.general.CancelButton;
import net.ck.mtbg.ui.buttons.general.OKButton;
import net.ck.mtbg.ui.components.game.FantasyPanel;
import net.ck.mtbg.ui.state.UIStateMachine;
import net.ck.mtbg.util.ui.WindowBuilder;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

@Log4j2
@Getter
@Setter
public class AbstractDialog extends JDialog
{

    public static final String dispatchWindowClosingActionMapKey = "WINDOW_CLOSING";
    protected static final KeyStroke escapeStroke = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);

    protected final JPanel contentPanel = new JPanel(new BorderLayout(12, 12));
    public CancelButton cancelButton;
    public OKButton okButton;
    protected JRootPane root;


    public AbstractDialog(Window owner, String title, boolean modal)
    {
        super(owner, title, modal ? ModalityType.APPLICATION_MODAL : ModalityType.MODELESS);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosed(WindowEvent event)
            {
                Window parent = getOwner();
                if (parent != null && parent.isShowing())
                {
                    if (parent == WindowBuilder.getFrame() && UIStateMachine.isUiOpen()
                            && WindowBuilder.getGridCanvas() != null)
                    {
                        WindowBuilder.getGridCanvas().requestFocusInWindow();
                    }
                    else
                    {
                        parent.requestFocus();
                    }
                    parent.repaint();
                }
            }
        });
        JPanel frame = new FantasyPanel();
        frame.setLayout(new BorderLayout(12, 12));
        frame.setBorder(BorderFactory.createEmptyBorder(18, 22, 22, 22));
        setContentPane(frame);
        setUndecorated(true);
        contentPanel.setOpaque(false);
        frame.add(contentPanel, BorderLayout.CENTER);
        JLabel heading = new JLabel(title);
        heading.setForeground(new Color(235, 222, 190));
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(heading, BorderLayout.CENTER);
        JButton close = new JButton("X");
        close.setToolTipText("Close");
        close.addActionListener(event -> closeDialog());
        header.add(close, BorderLayout.EAST);
        frame.add(header, BorderLayout.NORTH);
        root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(escapeStroke, dispatchWindowClosingActionMapKey);
        root.getActionMap().put(dispatchWindowClosingActionMapKey, new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent event)
            {
                closeDialog();
            }
        });
        setSize(350, 350);
    }

    public void addButtons()
    {
        cancelButton = new CancelButton();
        okButton = new OKButton();
        okButton.removeActionListener(okButton.getAction());
        okButton.setText(null);
        okButton.addActionListener(event -> closeDialog());
        cancelButton.addActionListener(event -> closeDialog());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(okButton);
        buttons.add(cancelButton);
        getContentPane().add(buttons, BorderLayout.SOUTH);
    }

    public void showDialog()
    {
        setLocationRelativeTo(getOwner());
        setVisible(true);
    }

    private void closeDialog()
    {
        dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING));
    }

    @Override
    public void setVisible(boolean visible)
    {
        if (visible)
        {
            UIStateMachine.registerDialog(this);
            try
            {
                super.setVisible(true);
            }
            catch (RuntimeException | Error ex)
            {
                dispose();
                throw ex;
            }
        }
        else
        {
            super.setVisible(false);
            UIStateMachine.unregisterDialog(this);
        }
    }

    @Override
    public void dispose()
    {
        super.dispose();
        UIStateMachine.unregisterDialog(this);
    }
}
