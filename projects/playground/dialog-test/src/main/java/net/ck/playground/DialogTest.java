package net.ck.playground;

import net.ck.mtbg.ui.dialogs.EQDialog;

import javax.swing.*;

public class DialogTest {


    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() -> new EQDialog(null, "test", true).showDialog());
    }

}
