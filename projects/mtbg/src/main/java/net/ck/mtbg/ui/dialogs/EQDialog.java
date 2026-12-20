package net.ck.mtbg.ui.dialogs;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.items.ArmorPositions;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.ui.components.game.EQPanel;
import net.ck.mtbg.ui.components.game.InventoryImagePanel;
import net.ck.mtbg.ui.components.game.WeaponPanel;
import net.ck.mtbg.ui.dnd.EQPanelTransferHandler;
import net.ck.mtbg.ui.listeners.game.EQPanelMouseListener;
import net.ck.mtbg.util.utils.ImageUtils;

import javax.swing.*;
import java.awt.*;

@Log4j2
@Getter
@Setter
public class EQDialog extends AbstractDialog
{


    public EQDialog(JFrame owner, String title, boolean modal)
    {
        super(owner, title, modal);
        setSize(GameConfiguration.dialogWidth + 44, GameConfiguration.dialogHeight + 110);
        JPanel equipmentPanel = new JPanel(null);
        equipmentPanel.setOpaque(false);
        equipmentPanel.setPreferredSize(new Dimension(GameConfiguration.dialogWidth, GameConfiguration.dialogHeight));
        contentPanel.add(equipmentPanel, BorderLayout.CENTER);
        addButtons();

        int left = 0;
        int right = 0;
        int spacer = 35;

        /**
         * Inventory Image Panel
         */
        InventoryImagePanel inventoryImagePanel = new InventoryImagePanel();
        inventoryImagePanel.setBounds(((GameConfiguration.dialogWidth / 2) - (ImageUtils.getInventoryImage().getWidth() / 2)), GameConfiguration.elipseSize, ImageUtils.getInventoryImage().getWidth(), ImageUtils.getInventoryImage().getHeight());
        inventoryImagePanel.setVisible(true);
        equipmentPanel.add(inventoryImagePanel);

        /**
         * HEAD, TORSO, HANDS, WAIST, NECK, FEET, LEGS, FINGER, SHIELD, BACKPACK
         */
        //top side
        EQPanel headPanel = new EQPanel();
        headPanel.setBounds(((GameConfiguration.dialogWidth / 2) - GameConfiguration.elipseSize), 0, GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        headPanel.setArmorPosition(ArmorPositions.HEAD);
        headPanel.setToolTipText(headPanel.getArmorPosition().toString());
        //we do mousemotionlistener in the constructor because lazy.
        headPanel.addMouseListener(new EQPanelMouseListener(headPanel));
        headPanel.setTransferHandler(new EQPanelTransferHandler(headPanel));
        headPanel.setVisible(true);
        equipmentPanel.add(headPanel);

        //left side
        EQPanel neckPanel = new EQPanel();
        neckPanel.setBounds(0, (0 + GameConfiguration.elipseSize + (left * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        neckPanel.setArmorPosition(ArmorPositions.NECK);
        neckPanel.setToolTipText(neckPanel.getArmorPosition().toString());
        neckPanel.addMouseListener(new EQPanelMouseListener(neckPanel));
        neckPanel.setVisible(true);
        equipmentPanel.add(neckPanel);
        left++;

        EQPanel torsoPanel = new EQPanel();
        torsoPanel.setBounds(0, (0 + GameConfiguration.elipseSize + (left * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        torsoPanel.setArmorPosition(ArmorPositions.TORSO);
        torsoPanel.setToolTipText(torsoPanel.getArmorPosition().toString());
        torsoPanel.addMouseListener(new EQPanelMouseListener(torsoPanel));
        torsoPanel.setVisible(true);
        equipmentPanel.add(torsoPanel);
        left++;

        EQPanel shieldPanel = new EQPanel();
        shieldPanel.setBounds(0, (0 + GameConfiguration.elipseSize + (left * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        shieldPanel.setArmorPosition(ArmorPositions.SHIELD);
        shieldPanel.setToolTipText(shieldPanel.getArmorPosition().toString());
        shieldPanel.addMouseListener(new EQPanelMouseListener(shieldPanel));
        shieldPanel.setVisible(true);
        equipmentPanel.add(shieldPanel);
        left++;

        EQPanel fingerPanel = new EQPanel();
        fingerPanel.setBounds(0, (0 + GameConfiguration.elipseSize + (left * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        fingerPanel.setArmorPosition(ArmorPositions.FINGER);
        fingerPanel.setToolTipText(fingerPanel.getArmorPosition().toString());
        fingerPanel.addMouseListener(new EQPanelMouseListener(fingerPanel));
        fingerPanel.setVisible(true);
        equipmentPanel.add(fingerPanel);

        //right side
        EQPanel backpackPanel = new EQPanel();
        backpackPanel.setBounds(GameConfiguration.dialogWidth - 60, (0 + GameConfiguration.elipseSize + (right * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        backpackPanel.setArmorPosition(ArmorPositions.BACKPACK);
        backpackPanel.setToolTipText(backpackPanel.getArmorPosition().toString());
        backpackPanel.addMouseListener(new EQPanelMouseListener(backpackPanel));
        backpackPanel.setVisible(true);
        equipmentPanel.add(backpackPanel);
        right++;

        EQPanel waistPanel = new EQPanel();
        waistPanel.setBounds(GameConfiguration.dialogWidth - 60, (0 + GameConfiguration.elipseSize + (right * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        waistPanel.setArmorPosition(ArmorPositions.WAIST);
        waistPanel.setToolTipText(waistPanel.getArmorPosition().toString());
        waistPanel.addMouseListener(new EQPanelMouseListener(waistPanel));
        waistPanel.setVisible(true);
        equipmentPanel.add(waistPanel);
        right++;

        EQPanel handPanel = new EQPanel();
        handPanel.setBounds(GameConfiguration.dialogWidth - 60, (0 + GameConfiguration.elipseSize + (right * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        handPanel.setArmorPosition(ArmorPositions.HANDS);
        handPanel.setToolTipText(handPanel.getArmorPosition().toString());
        handPanel.addMouseListener(new EQPanelMouseListener(handPanel));
        handPanel.setVisible(true);
        equipmentPanel.add(handPanel);
        right++;

        EQPanel legsPanel = new EQPanel();
        legsPanel.setBounds(GameConfiguration.dialogWidth - 60, (0 + GameConfiguration.elipseSize + (right * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        legsPanel.setArmorPosition(ArmorPositions.LEGS);
        legsPanel.setToolTipText(legsPanel.getArmorPosition().toString());
        legsPanel.addMouseListener(new EQPanelMouseListener(legsPanel));
        legsPanel.setVisible(true);
        equipmentPanel.add(legsPanel);
        right++;

        WeaponPanel weaponPanel = new WeaponPanel();
        weaponPanel.setBounds(GameConfiguration.dialogWidth - 60, (0 + GameConfiguration.elipseSize + (right * spacer)), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        weaponPanel.setWeaponType(WeaponTypes.MELEE);
        weaponPanel.setToolTipText(weaponPanel.getWeaponType().toString());
        weaponPanel.setVisible(true);
        equipmentPanel.add(weaponPanel);

        //bottom middle
        EQPanel feetPanel = new EQPanel();
        feetPanel.setBounds(((GameConfiguration.dialogWidth / 2) - 25), GameConfiguration.dialogHeight - (70 + GameConfiguration.elipseSize), GameConfiguration.elipseSize, GameConfiguration.elipseSize);
        feetPanel.setArmorPosition(ArmorPositions.FEET);
        feetPanel.setToolTipText(feetPanel.getArmorPosition().toString());
        feetPanel.addMouseListener(new EQPanelMouseListener(feetPanel));
        feetPanel.setVisible(true);
        equipmentPanel.add(feetPanel);
    }
}
