package net.ck.mtbg.test;

import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.entities.LifeForm;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.entities.entities.NPCType;
import net.ck.mtbg.backend.state.ItemManager;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.run.RunGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleTest
{
    private TestGameFixture fixture;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        fixture = new TestGameFixture(8, 8);
    }

    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    @Test
    void npcMeleeAttacksPlayer()
    {
        assertAttack(false, WeaponTypes.MELEE);
    }

    @Test
    void npcRangedAttacksPlayer()
    {
        assertAttack(false, WeaponTypes.RANGED);
    }

    @Test
    void playerMeleeAttacksNpc()
    {
        assertAttack(true, WeaponTypes.MELEE);
    }

    @Test
    void playerRangedAttacksNpc()
    {
        assertAttack(true, WeaponTypes.RANGED);
    }

    private void assertAttack(boolean playerAttacks, WeaponTypes type)
    {
        NPC npc = new NPC();
        npc.setType(NPCType.WARRIOR);
        npc.setMapPosition(new Point(3, 2));
        fixture.map().getLifeForms().add(npc);
        fixture.map().mapTiles[3][2].setLifeForm(npc);

        LifeForm player = Game.getCurrent().getCurrentPlayer();
        LifeForm attacker = playerAttacks ? player : npc;
        LifeForm defender = playerAttacks ? npc : player;
        attacker.getAttributes().get(AttributeTypes.DEXTERITY).setValue(100);
        defender.getAttributes().get(AttributeTypes.DEXTERITY).setValue(10);
        Weapon weapon = ItemManager.getWeaponList().values().stream()
                .filter(item -> item.getType() == type)
                .findFirst().orElseThrow();
        attacker.setWeapon(weapon);
        assertEquals(type, attacker.getWeapon().getType());

        int healthBefore = defender.getHealth();
        var target = fixture.map().mapTiles[defender.getMapPosition().x][defender.getMapPosition().y];
        assertTrue(attacker.attack(target));
        assertEquals(healthBefore - 5, defender.getHealth());
    }
}
