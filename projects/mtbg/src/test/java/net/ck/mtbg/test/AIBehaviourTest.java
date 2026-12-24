package net.ck.mtbg.test;

import net.ck.mtbg.backend.actions.AbstractAction;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.entities.ai.AIBehaviour;
import net.ck.mtbg.backend.entities.entities.LifeFormState;
import net.ck.mtbg.backend.entities.entities.NPC;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.items.FurnitureItem;
import net.ck.mtbg.items.Weapon;
import net.ck.mtbg.items.WeaponTypes;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.run.RunGame;
import net.ck.mtbg.util.communication.keyboard.framework.KeyboardActionType;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import org.greenrobot.eventbus.EventBus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AIBehaviourTest
{
    private TestGameFixture fixture;
    private RecordingNpc npc;
    private NPC realNpc;

    @BeforeAll
    static void startGame()
    {
        RunGame.startGame(false);
    }

    @BeforeEach
    void setUp()
    {
        fixture = new TestGameFixture(10, 10);
        Game.getCurrent().getGameTime().setCurrentHour(6);
        npc = new RecordingNpc(new Point(3, 3));
        fixture.map().mapTiles[3][3].setLifeForm(npc);
        fixture.map().mapTiles[3][3].setBlocked(true);
        npc.setVictim(Game.getCurrent().getCurrentPlayer());
    }

    @AfterEach
    void tearDown()
    {
        if (realNpc != null && EventBus.getDefault().isRegistered(realNpc))
        {
            EventBus.getDefault().unregister(realNpc);
        }
        if (EventBus.getDefault().isRegistered(npc))
        {
            EventBus.getDefault().unregister(npc);
        }
        fixture.close();
    }

    @Test
    void inactiveStatesDoNotExecuteEvenWithPendingActions()
    {
        npc.getQueuedActions().addEntry(new EastAction());
        npc.setHostile(true);
        for (LifeFormState state : List.of(LifeFormState.DEAD, LifeFormState.UNCONSCIOUS, LifeFormState.ASLEEP))
        {
            npc.setState(state);
            AIBehaviour.determineAction(npc);
            assertTrue(npc.actions.isEmpty(), state.toString());
            assertEquals(1, npc.getQueuedActions().size());
        }
    }

    @Test
    void hostileCombatTakesPriorityOverPatrolAndQueue()
    {
        npc.setHostile(true);
        npc.setPatrolling(true);
        npc.getQueuedActions().addEntry(new EastAction());
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.WEST);
        assertEquals(1, npc.getQueuedActions().size());
    }

    @Test
    void hostileNpcWithoutVictimWaitsInsteadOfThrowing()
    {
        npc.setHostile(true);
        npc.setVictim(null);

        assertDoesNotThrow(() -> AIBehaviour.determineAction(npc));

        assertAction(KeyboardActionType.SPACE);
    }

    @Test
    void adjacentMeleeAttacksVictim()
    {
        setVictimPosition(2, 3);
        npc.setWeapon(weapon(WeaponTypes.MELEE, 1));
        AIBehaviour.determineCombat(npc);
        assertAction(KeyboardActionType.ATTACK);
        assertEquals(new Point(2, 3), npc.lastAction().getEvent().getGetWhere());
    }

    @Test
    void adjacentRangedNpcSwitchesToMelee()
    {
        setVictimPosition(2, 3);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));
        Weapon melee = weapon(WeaponTypes.MELEE, 1);
        npc.getInventory().add(melee);
        AIBehaviour.determineCombat(npc);
        assertSame(melee, npc.getWeapon());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void adjacentNpcKeepsAttackingWhenMeleeIsAlreadyEquipped()
    {
        setVictimPosition(2, 3);
        npc.setWeapon(weapon(WeaponTypes.MELEE, 1));
        npc.getInventory().add(weapon(WeaponTypes.RANGED, 5));

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.ATTACK);
    }

    @Test
    void adjacentRangedNpcWithoutMeleeAttacksWithoutDroppingWeapon()
    {
        setVictimPosition(2, 3);
        Weapon ranged = weapon(WeaponTypes.RANGED, 5);
        npc.setWeapon(ranged);
        npc.getInventory().getInventory().removeIf(item -> item instanceof Weapon);

        AIBehaviour.determineCombat(npc);

        assertSame(ranged, npc.getWeapon());
        assertAction(KeyboardActionType.ATTACK);
    }

    @Test
    void rangedNpcAtHalfHealthSwitchesToMeleeEvenAtDistance()
    {
        setVictimPosition(7, 3);
        npc.setLevel(1);
        npc.setMaxHealth(40);
        npc.setHealth(20);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));
        Weapon melee = weapon(WeaponTypes.MELEE, 1);
        npc.getInventory().add(melee);

        AIBehaviour.determineCombat(npc);

        assertSame(melee, npc.getWeapon());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void woundedMeleeNpcMovesCloserInsteadOfSwitchingBackToRanged()
    {
        setVictimPosition(7, 3);
        npc.setLevel(1);
        npc.setMaxHealth(40);
        npc.setHealth(19);
        npc.setWeapon(weapon(WeaponTypes.MELEE, 1));
        npc.getInventory().add(weapon(WeaponTypes.RANGED, 5));

        AIBehaviour.determineCombat(npc);

        assertEquals(WeaponTypes.MELEE, npc.getWeapon().getType());
        assertAction(KeyboardActionType.EAST);
    }

    @Test
    void rangedNpcAboveHalfHealthKeepsRangedCombat()
    {
        setVictimPosition(7, 3);
        npc.setLevel(1);
        npc.setMaxHealth(40);
        npc.setHealth(21);
        Weapon ranged = weapon(WeaponTypes.RANGED, 5);
        npc.setWeapon(ranged);
        npc.getInventory().add(weapon(WeaponTypes.MELEE, 1));

        AIBehaviour.determineCombat(npc);

        assertSame(ranged, npc.getWeapon());
        assertAction(KeyboardActionType.ATTACK);
    }

    @Test
    void authoredMaximumHealthControlsMeleeThreshold()
    {
        setVictimPosition(7, 3);
        npc.setLevel(10);
        npc.setMaxHealth(200);
        npc.setHealth(101);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));
        npc.getInventory().add(weapon(WeaponTypes.MELEE, 1));

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.ATTACK);
        npc.actions.clear();
        npc.setHealth(100);
        AIBehaviour.determineCombat(npc);
        assertEquals(WeaponTypes.MELEE, npc.getWeapon().getType());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void rangedAttackRespectsWeaponRange()
    {
        setVictimPosition(7, 3);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 4));
        AIBehaviour.determineCombat(npc);
        assertAction(KeyboardActionType.ATTACK);
        assertEquals(new Point(7, 3), npc.lastAction().getEvent().getGetWhere());

        npc.actions.clear();
        npc.getWeapon().setRange(3);
        AIBehaviour.determineCombat(npc);
        assertAction(KeyboardActionType.EAST);
    }

    @Test
    void rangedAttackRequiresClearLineOfSight()
    {
        setVictimPosition(7, 3);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));
        fixture.map().mapTiles[5][3].setType(TileTypes.STONEWALL);
        fixture.map().mapTiles[5][3].setBlocked(true);
        fixture.map().mapTiles[5][4].setType(TileTypes.STONEWALL);
        fixture.map().mapTiles[5][4].setBlocked(true);

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.NORTH);
    }

    @Test
    void rangedAttackUsesClearShot()
    {
        setVictimPosition(7, 3);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.ATTACK);
    }

    @Test
    void staticRangedNpcWaitsWhenNoLineOfSightExists()
    {
        setVictimPosition(7, 3);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));
        npc.setStatic(true);
        fixture.map().mapTiles[5][3].setType(TileTypes.STONEWALL);
        fixture.map().mapTiles[5][3].setBlocked(true);

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.SPACE);
    }

    @Test
    void distantNpcEquipsRangedWeaponFromInventory()
    {
        npc.setWeapon(weapon(WeaponTypes.MELEE, 1));
        Weapon ranged = weapon(WeaponTypes.RANGED, 5);
        npc.getInventory().add(ranged);
        AIBehaviour.determineCombat(npc);
        assertSame(ranged, npc.getWeapon());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void unarmedNpcEquipsRangedWeaponFromInventory()
    {
        npc.setWeapon(null);
        Weapon ranged = weapon(WeaponTypes.RANGED, 5);
        npc.getInventory().add(ranged);
        AIBehaviour.determineCombat(npc);
        assertSame(ranged, npc.getWeapon());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void hiddenNpcPursuesEvenWhenArmedWithRangedWeapon()
    {
        npc.setWeapon(weapon(WeaponTypes.RANGED, 10));
        fixture.map().mapTiles[3][3].setHidden(true);
        AIBehaviour.determineCombat(npc);
        assertAction(KeyboardActionType.WEST);
    }

    @Test
    void blockedPursuitUsesAnotherAvailableAxis()
    {
        fixture.map().mapTiles[2][3].setBlocked(true);
        AIBehaviour.determineCombat(npc);
        assertAction(KeyboardActionType.NORTH);
    }

    @Test
    void pursuitRoutesAroundObstacleUsingAStarDetour()
    {
        setVictimPosition(0, 3);
        fixture.map().mapTiles[2][3].setBlocked(true);
        fixture.map().mapTiles[2][2].setBlocked(true);
        fixture.map().mapTiles[2][1].setBlocked(true);
        fixture.map().mapTiles[2][4].setBlocked(true);

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.SOUTH);
    }

    @Test
    void unreachableVictimMakesNpcWait()
    {
        setVictimPosition(0, 3);
        for (int y = 0; y < 10; y++)
        {
            fixture.map().mapTiles[2][y].setBlocked(true);
        }

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.SPACE);
    }

    @Test
    void rangedNpcMovesTowardClearFiringPositionAroundObstacle()
    {
        setVictimPosition(7, 3);
        npc.setWeapon(weapon(WeaponTypes.RANGED, 5));
        fixture.map().mapTiles[5][3].setType(TileTypes.STONEWALL);
        fixture.map().mapTiles[5][4].setType(TileTypes.STONEWALL);

        AIBehaviour.determineCombat(npc);

        assertAction(KeyboardActionType.NORTH);
    }

    @Test
    void patrolConsumesQueuedActionBeforePlanning()
    {
        npc.getQueuedActions().addEntry(new SouthAction());
        npc.setTargetMapPosition(new Point(8, 3));
        AIBehaviour.determinePatrol(npc);
        assertAction(KeyboardActionType.SOUTH);
        assertTrue(npc.getQueuedActions().isEmpty());
    }

    @Test
    void patrolPlansMoveAndSwitchesTargetsAtBothEndpoints()
    {
        Point start = new Point(3, 3);
        Point end = new Point(7, 3);
        npc.setOriginalMapPosition(start);
        npc.setOriginalTargetMapPosition(end);
        npc.setTargetMapPosition(end);
        AIBehaviour.determinePatrol(npc);
        assertAction(KeyboardActionType.MOVE);
        assertEquals(end, npc.lastAction().getEvent().getGetWhere());

        npc.actions.clear();
        npc.setMapPosition(end);
        AIBehaviour.determinePatrol(npc);
        assertEquals(start, npc.getTargetMapPosition());
        npc.setMapPosition(start);
        AIBehaviour.determinePatrol(npc);
        assertEquals(end, npc.getTargetMapPosition());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void movingContinuesUntilDestinationThenCompletesActivity()
    {
        MoveAction move = new MoveAction();
        move.setGetWhere(new Point(5, 3));
        npc.setRunningAction(move);
        ScheduleActivity first = activity(6, move);
        first.setActive(true);
        ScheduleActivity second = activity(7, new EastAction());
        Schedule schedule = schedule(first, second);
        AIBehaviour.determineMove(npc);
        assertSame(move, npc.lastAction().getEvent());
        assertTrue(first.isActive());

        npc.actions.clear();
        npc.setMapPosition(new Point(5, 3));
        AIBehaviour.determineMove(npc);
        assertFalse(first.isActive());
        assertSame(second, schedule.getCurrentlyActiveActivity());
        assertNull(npc.getRunningAction());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void arrivingWithInactiveActivityDoesNotAdvanceSchedule()
    {
        MoveAction move = new MoveAction();
        move.setGetWhere(new Point(3, 3));
        npc.setRunningAction(move);
        ScheduleActivity first = activity(7, move);
        Schedule schedule = schedule(first, activity(8, new EastAction()));
        AIBehaviour.determineMove(npc);
        assertSame(first, schedule.getCurrentlyActiveActivity());
        assertNull(npc.getRunningAction());
    }

    @Test
    void arrivingWithoutScheduleClearsRunningMove()
    {
        MoveAction move = new MoveAction();
        move.setGetWhere(new Point(3, 3));
        npc.setRunningAction(move);
        AIBehaviour.determineMove(npc);
        assertNull(npc.getRunningAction());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void actionSelectionPrefersRunningMoveThenQueuedActionThenSchedule()
    {
        MoveAction move = new MoveAction();
        move.setGetWhere(new Point(5, 3));
        npc.setRunningAction(move);
        npc.getQueuedActions().addEntry(new WestAction());
        ScheduleActivity activity = activity(6, new SouthAction());
        schedule(activity);

        AIBehaviour.determineAction(npc);
        assertSame(move, npc.lastAction().getEvent());
        assertFalse(activity.isActive());
        assertEquals(1, npc.getQueuedActions().size());

        npc.actions.clear();
        npc.setRunningAction(null);
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.WEST);
        assertFalse(activity.isActive());

        npc.actions.clear();
        AIBehaviour.determineAction(npc);
        assertFalse(activity.isActive());
        assertNull(npc.getRunningAction());
        assertAction(KeyboardActionType.SOUTH);
    }

    @Test
    void scheduleWaitsBeforeStartAndActivatesAtExactStart()
    {
        ScheduleActivity activity = activity(7, new EastAction());
        schedule(activity);
        AIBehaviour.determineAction(npc);
        assertFalse(activity.isActive());
        assertTrue(npc.actions.isEmpty());
        Game.getCurrent().getGameTime().setCurrentHour(7);
        AIBehaviour.determineAction(npc);
        assertFalse(activity.isActive());
        assertNull(npc.getRunningAction());
        assertAction(KeyboardActionType.EAST);
    }

    @Test
    void completedOneShotScheduleActionDoesNotBlockFollowingActivity()
    {
        ScheduleActivity first = activity(6, new EastAction());
        ScheduleActivity second = activity(6, new SouthAction());
        Schedule schedule = schedule(first, second);

        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.EAST);
        assertFalse(first.isActive());
        assertNull(npc.getRunningAction());
        assertSame(second, schedule.getCurrentlyActiveActivity());

        npc.actions.clear();
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.SOUTH);
        assertFalse(second.isActive());
        assertNull(npc.getRunningAction());
        assertSame(first, schedule.getCurrentlyActiveActivity());
    }

    @Test
    void scheduleWithoutActionActivatesWithoutExecutingAnAction()
    {
        ScheduleActivity activity = activity(6, null);
        schedule(activity);
        AIBehaviour.determineAction(npc);
        assertTrue(activity.isActive());
        assertNull(npc.getRunningAction());
        assertTrue(npc.actions.isEmpty());
    }

    @Test
    void inactiveAndEmptySchedulesFallBackToStaticWait()
    {
        npc.setStatic(true);
        Schedule schedule = schedule(activity(6, new EastAction()));
        schedule.setActive(false);
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.SPACE);
        npc.actions.clear();
        schedule.setActive(true);
        schedule.getActivities().clear();
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.SPACE);
    }

    @Test
    void randomBehaviorPicksUpAdjacentItemsBeforeWaiting()
    {
        npc.setStatic(true);
        fixture.map().mapTiles[4][3].getInventory().add(weapon(WeaponTypes.MELEE, 1));
        AIBehaviour.determineRandom(npc);
        assertAction(KeyboardActionType.GET);
        assertEquals(new Point(4, 3), npc.lastAction().getEvent().getGetWhere());
    }

    @Test
    void wanderingInitializesMissingOrigin()
    {
        npc.setOriginalMapPosition(null);
        var action = AIBehaviour.wanderAround(npc, 0);
        assertEquals(KeyboardActionType.NORTH, action.getType());
        assertEquals(new Point(3, 3), npc.getOriginalMapPosition());
        assertNotSame(npc.getMapPosition(), npc.getOriginalMapPosition());
    }

    @Test
    void dayAndNightLightsAreToggledFromDiagonalAdjacency()
    {
        FurnitureItem light = lightAt(4, 4, true);
        Game.getCurrent().getGameTime().setCurrentHour(12);
        var day = AIBehaviour.calculateAction(npc);
        assertEquals(KeyboardActionType.LOOK, day.getType());
        assertEquals(new Point(4, 4), day.getEvent().getGetWhere());
        light.setBurning(false);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        var night = AIBehaviour.calculateAction(npc);
        assertEquals(KeyboardActionType.LOOK, night.getType());
        assertEquals(new Point(4, 4), night.getEvent().getGetWhere());
    }

    @Test
    void lightRoutingGoesAroundObstacles()
    {
        lightAt(6, 3, false);
        fixture.map().mapTiles[4][3].setBlocked(true);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        assertEquals(KeyboardActionType.NORTH, AIBehaviour.calculateAction(npc).getType());
    }

    @Test
    void staticNpcWaitsWhenLightIsNotAdjacent()
    {
        npc.setStatic(true);
        lightAt(6, 3, false);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        assertEquals(KeyboardActionType.SPACE, AIBehaviour.calculateAction(npc).getType());
    }

    @Test
    void alreadyCorrectLightAndNonLightFurnitureAreIgnored()
    {
        npc.setStatic(true);
        FurnitureItem light = lightAt(4, 4, true);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        assertEquals(KeyboardActionType.SPACE, AIBehaviour.calculateAction(npc).getType());
        light.setBurning(false);
        Game.getCurrent().getGameTime().setCurrentHour(12);
        assertEquals(KeyboardActionType.SPACE, AIBehaviour.calculateAction(npc).getType());
        light.setBurning(true);
        light.setLightSource(false);
        assertEquals(KeyboardActionType.SPACE, AIBehaviour.calculateAction(npc).getType());
    }

    @Test
    void dawnAndDuskDoNotTriggerLightHandling()
    {
        npc.setStatic(true);
        lightAt(4, 4, true);
        for (int hour : List.of(6, 20))
        {
            Game.getCurrent().getGameTime().setCurrentHour(hour);
            assertEquals(KeyboardActionType.SPACE, AIBehaviour.calculateAction(npc).getType());
        }
    }

    @Test
    void unreachableLightFallsBackToWandering()
    {
        lightAt(6, 3, false);
        for (int y = 0; y < 10; y++)
        {
            fixture.map().mapTiles[5][y].setBlocked(true);
        }
        Game.getCurrent().getGameTime().setCurrentHour(23);
        var type = AIBehaviour.calculateAction(npc).getType();
        assertTrue(List.of(KeyboardActionType.NORTH, KeyboardActionType.EAST,
                KeyboardActionType.SOUTH, KeyboardActionType.WEST).contains(type));
    }

    @Test
    void lightActionTakesPriorityOverFriendlyPatrolAndQueuedActions()
    {
        lightAt(4, 4, false);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        npc.setPatrolling(true);
        npc.setTargetMapPosition(new Point(8, 3));
        npc.getQueuedActions().addEntry(new WestAction());
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.LOOK);
        assertEquals(new Point(4, 4), npc.lastAction().getEvent().getGetWhere());
        assertEquals(1, npc.getQueuedActions().size());
    }

    @Test
    void hostileNpcIgnoresNearbyLightAndFights()
    {
        lightAt(4, 4, false);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        npc.setHostile(true);
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.WEST);
    }

    @Test
    void realNpcReachesAndLightsFurnitureOverSeveralTurns()
    {
        NPC actor = realNpc();
        FurnitureItem light = lightAt(6, 3, false);
        Game.getCurrent().getGameTime().setCurrentHour(23);

        AIBehaviour.determineAction(actor);
        assertEquals(new Point(4, 3), actor.getMapPosition());
        AIBehaviour.determineAction(actor);
        assertEquals(new Point(5, 3), actor.getMapPosition());
        AIBehaviour.determineAction(actor);
        assertTrue(light.isBurning());
        assertSame(actor, fixture.map().mapTiles[5][3].getLifeForm());
    }

    @Test
    void realNpcCollectsAdjacentItem()
    {
        NPC actor = realNpc();
        actor.setStatic(true);
        Weapon item = weapon(WeaponTypes.MELEE, 1);
        fixture.map().mapTiles[4][3].getInventory().add(item);

        AIBehaviour.determineAction(actor);

        assertTrue(actor.getInventory().getInventory().contains(item));
        assertFalse(fixture.map().mapTiles[4][3].getInventory().getInventory().contains(item));
    }

    @Test
    void closesEachOpenDoorTypeIncludingDiagonally()
    {
        NPC actor = realNpc();
        actor.setStatic(true);
        MapTile door = fixture.map().mapTiles[4][4];
        TileTypes[] open = {TileTypes.GATEOPEN, TileTypes.WOODDOOROPEN, TileTypes.STONEDOOROPEN};
        TileTypes[] closed = {TileTypes.GATECLOSED, TileTypes.WOODDOORCLOSED, TileTypes.STONEDOORCLOSED};
        for (int i = 0; i < open.length; i++)
        {
            door.setType(open[i]);
            AIBehaviour.determineAction(actor);
            assertEquals(closed[i], door.getType());
        }
    }

    @Test
    void doorClosingPreemptsPatrolAndQueueButNotCombat()
    {
        fixture.map().mapTiles[4][3].setType(TileTypes.GATEOPEN);
        npc.setPatrolling(true);
        npc.getQueuedActions().addEntry(new EastAction());
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.OPEN);
        assertEquals(new Point(4, 3), npc.lastAction().getEvent().getGetWhere());
        assertEquals(1, npc.getQueuedActions().size());

        npc.actions.clear();
        npc.setHostile(true);
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.WEST);
        assertEquals(1, npc.getQueuedActions().size());
    }

    @Test
    void doorClosingPreemptsActiveSchedule()
    {
        fixture.map().mapTiles[4][3].setType(TileTypes.GATEOPEN);
        ScheduleActivity scheduled = activity(6, new EastAction());
        schedule(scheduled);
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.OPEN);
        assertFalse(scheduled.isActive());
    }

    @Test
    void lightHandlingRemainsAheadOfDoorClosing()
    {
        fixture.map().mapTiles[3][4].setType(TileTypes.GATEOPEN);
        lightAt(4, 3, false);
        Game.getCurrent().getGameTime().setCurrentHour(23);
        AIBehaviour.determineAction(npc);
        assertAction(KeyboardActionType.LOOK);
    }

    @Test
    void onlyTargetsOpenDoorsWithinThreeTiles()
    {
        MapTile door = fixture.map().mapTiles[7][3];
        door.setType(TileTypes.GATEOPEN);
        assertNull(AIBehaviour.findDoorClosingAction(npc));
        door.setType(TileTypes.GATECLOSED);
        fixture.map().mapTiles[6][6].setType(TileTypes.WOODDOOROPEN);
        assertNotNull(AIBehaviour.findDoorClosingAction(npc));
    }

    @Test
    void staticNpcDoesNotApproachDistantDoor()
    {
        npc.setStatic(true);
        fixture.map().mapTiles[5][3].setType(TileTypes.GATEOPEN);
        assertNull(AIBehaviour.findDoorClosingAction(npc));
        fixture.map().mapTiles[4][4].setType(TileTypes.GATEOPEN);
        assertEquals(KeyboardActionType.OPEN, AIBehaviour.findDoorClosingAction(npc).getType());
    }

    @Test
    void skipsBlockedAndOccupiedDoors()
    {
        MapTile blocked = fixture.map().mapTiles[4][3];
        blocked.setType(TileTypes.GATEOPEN);
        blocked.setBlocked(true);
        assertNull(AIBehaviour.findDoorClosingAction(npc));
        blocked.setBlocked(false);
        blocked.setLifeForm(npc);
        assertNull(AIBehaviour.findDoorClosingAction(npc));
    }

    @Test
    void findsReachableDoorWhenAnotherIsEnclosed()
    {
        fixture.map().mapTiles[6][3].setType(TileTypes.GATEOPEN);
        for (int x = 5; x <= 7; x++)
        {
            for (int y = 2; y <= 4; y++)
            {
                if (x != 6 || y != 3)
                {
                    fixture.map().mapTiles[x][y].setBlocked(true);
                }
            }
        }
        fixture.map().mapTiles[1][3].setType(TileTypes.WOODDOOROPEN);
        NPCAction action = AIBehaviour.findDoorClosingAction(npc);
        assertNotNull(action);
        assertEquals(KeyboardActionType.WEST, action.getType());
    }

    @Test
    void unreachableDoorDoesNotTriggerAnAction()
    {
        fixture.map().mapTiles[6][3].setType(TileTypes.GATEOPEN);
        for (int x = 5; x <= 7; x++)
        {
            for (int y = 2; y <= 4; y++)
            {
                if (x != 6 || y != 3)
                {
                    fixture.map().mapTiles[x][y].setBlocked(true);
                }
            }
        }
        assertNull(AIBehaviour.findDoorClosingAction(npc));
    }

    @Test
    void doorUnderNpcIsNotClosedEvenIfOccupancyIsMissing()
    {
        MapTile tile = fixture.map().mapTiles[3][3];
        tile.setLifeForm(null);
        tile.setType(TileTypes.GATEOPEN);
        assertNull(AIBehaviour.findDoorClosingAction(npc));
    }

    @Test
    void findsDoorAtMapEdge()
    {
        npc.setMapPosition(new Point(0, 8));
        fixture.map().mapTiles[0][9].setType(TileTypes.GATEOPEN);
        NPCAction action = AIBehaviour.findDoorClosingAction(npc);
        assertNotNull(action);
        assertEquals(KeyboardActionType.OPEN, action.getType());
        assertEquals(new Point(0, 9), action.getEvent().getGetWhere());
    }

    @Test
    void realNpcRoutesAroundObstacleAndClosesDoor()
    {
        NPC actor = realNpc();
        fixture.map().mapTiles[4][3].setBlocked(true);
        MapTile door = fixture.map().mapTiles[6][3];
        door.setType(TileTypes.STONEDOOROPEN);
        for (int turn = 0; turn < 8 && door.isOpen(); turn++)
        {
            AIBehaviour.determineAction(actor);
        }
        assertEquals(TileTypes.STONEDOORCLOSED, door.getType());
        assertNotEquals(new Point(4, 3), actor.getMapPosition());
        assertNotEquals(new Point(6, 3), actor.getMapPosition());
    }

    @Test
    void staleOrUnsafeCloseActionsDoNotToggleDoors()
    {
        NPC actor = realNpc();
        MapTile door = fixture.map().mapTiles[4][3];
        door.setType(TileTypes.GATEOPEN);
        NPCAction close = AIBehaviour.findDoorClosingAction(actor);
        door.setType(TileTypes.GATECLOSED);
        actor.doAction(close);
        assertEquals(TileTypes.GATECLOSED, door.getType());
        assertFalse(close.isSuccess());

        door.setType(TileTypes.GATEOPEN);
        door.setLifeForm(npc);
        actor.doAction(close);
        assertEquals(TileTypes.GATEOPEN, door.getType());
        assertFalse(close.isSuccess());
        door.setLifeForm(null);
        actor.setMapPosition(new Point(0, 3));
        actor.doAction(close);
        assertEquals(TileTypes.GATEOPEN, door.getType());
        assertFalse(close.isSuccess());
    }

    @Test
    void npcOpenActionStillTogglesAnAdjacentDoor()
    {
        NPC actor = realNpc();
        MapTile door = fixture.map().mapTiles[4][3];
        door.setType(TileTypes.GATECLOSED);
        OpenAction open = new OpenAction();
        open.setGetWhere(new Point(4, 3));
        NPCAction action = new NPCAction(open);
        actor.doAction(action);
        assertTrue(action.isSuccess());
        assertEquals(TileTypes.GATEOPEN, door.getType());
        actor.doAction(action);
        assertTrue(action.isSuccess());
        assertEquals(TileTypes.GATECLOSED, door.getType());
    }

    private NPC realNpc()
    {
        realNpc = new NPC(124, new Point(3, 3));
        fixture.map().mapTiles[3][3].setLifeForm(realNpc);
        return realNpc;
    }

    private void assertAction(KeyboardActionType expected)
    {
        assertEquals(1, npc.actions.size());
        assertEquals(expected, npc.lastAction().getType());
    }

    private void setVictimPosition(int x, int y)
    {
        Game.getCurrent().getCurrentPlayer().setMapPosition(new Point(x, y));
    }

    private Weapon weapon(WeaponTypes type, int range)
    {
        Weapon weapon = new Weapon();
        weapon.setType(type);
        weapon.setRange(range);
        return weapon;
    }

    private FurnitureItem lightAt(int x, int y, boolean burning)
    {
        FurnitureItem light = new FurnitureItem();
        light.setLightSource(true);
        light.setBurning(burning);
        fixture.map().mapTiles[x][y].setFurniture(light);
        return light;
    }

    private ScheduleActivity activity(int hour, AbstractKeyboardAction action)
    {
        GameTime start = new GameTime();
        start.setCurrentHour(hour);
        ScheduleActivity activity = new ScheduleActivity();
        activity.setStartTime(start);
        activity.setAction(action);
        return activity;
    }

    private Schedule schedule(ScheduleActivity... activities)
    {
        Schedule schedule = new Schedule(npc);
        schedule.setActive(true);
        for (ScheduleActivity activity : activities)
        {
            schedule.add(activity);
        }
        npc.setSchedule(schedule);
        return schedule;
    }

    private static class RecordingNpc extends NPC
    {
        private final List<AbstractAction> actions = new ArrayList<>();

        RecordingNpc(Point position)
        {
            super(123, position);
        }

        @Override
        public void doAction(AbstractAction action)
        {
            actions.add(action);
        }

        AbstractAction lastAction()
        {
            return actions.get(actions.size() - 1);
        }
    }
}
