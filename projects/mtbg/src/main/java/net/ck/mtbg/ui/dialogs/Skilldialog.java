package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.ui.components.game.SkillTree;
import net.ck.mtbg.ui.listeners.game.SkillTreeExpansionListener;
import net.ck.mtbg.ui.listeners.game.SkillTreeMouseListener;
import net.ck.mtbg.ui.listeners.game.SkillTreeSelectionListener;
import net.ck.mtbg.ui.listeners.game.SkillTreeWillExpandListener;
import net.ck.mtbg.ui.models.game.SkillTreeDataModel;
import net.ck.mtbg.ui.renderers.game.SkillTreeTreeItemRenderer;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;

import javax.swing.*;
import javax.swing.tree.TreeSelectionModel;
import java.awt.*;

@Log4j2
@Getter
@Setter
/**
 * Skilldialog - shows the skill tree, however that will look like in Detail.
 * Will be a tree, wondering what kind of control to use for that. hyperbolic one? just a manually drawn one?
 */
public class Skilldialog extends AbstractDialog
{
    public Skilldialog(JFrame owner, String title, boolean modal, AbstractKeyboardAction action)
    {
        super(owner, title, modal);
        final SkillTree skillTree = new SkillTree(owner, this, action);
        final SkillTreeDataModel skillTreeDataModel = new SkillTreeDataModel();


        skillTree.setEditable(false);
        skillTree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        skillTree.setShowsRootHandles(true);

        skillTree.setModel(skillTreeDataModel);
        skillTree.setCellRenderer(new SkillTreeTreeItemRenderer());
        skillTree.addTreeExpansionListener(new SkillTreeExpansionListener());
        skillTree.addTreeSelectionListener(new SkillTreeSelectionListener());
        skillTree.addTreeWillExpandListener(new SkillTreeWillExpandListener());
        skillTree.addMouseListener(new SkillTreeMouseListener());
        skillTree.setVisible(true);
        contentPanel.add(new JScrollPane(skillTree), BorderLayout.CENTER);
        addButtons();
    }
}
