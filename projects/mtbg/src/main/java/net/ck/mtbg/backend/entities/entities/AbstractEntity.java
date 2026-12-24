package net.ck.mtbg.backend.entities.entities;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.animation.lifeform.*;
import net.ck.mtbg.backend.actions.AbstractAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.ActionStates;
import net.ck.mtbg.backend.entities.Inventory;
import net.ck.mtbg.backend.entities.Missile;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.attributes.Attributes;
import net.ck.mtbg.backend.entities.skills.AbstractSkill;
import net.ck.mtbg.backend.entities.skills.AbstractSpell;
import net.ck.mtbg.backend.queuing.CommandQueue;
import net.ck.mtbg.backend.state.AnimationStateManager;
import net.ck.mtbg.backend.state.GameState;
import net.ck.mtbg.backend.state.ItemManager;
import net.ck.mtbg.backend.state.TimerManager;
import net.ck.mtbg.items.*;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.util.communication.backend.BackendAnimationStateChanged;
import net.ck.mtbg.util.communication.graphics.AnimatedRepresentationChanged;
import net.ck.mtbg.util.communication.keyboard.gameactions.GetAction;
import net.ck.mtbg.util.communication.sound.GameStateChanged;
import net.ck.mtbg.util.utils.Directions;
import net.ck.mtbg.util.utils.ImageManager;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.util.utils.NPCUtils;
import org.greenrobot.eventbus.EventBus;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * AbstractEntity is the abstract parent class known subclasses are: Player NPC World
 *
 * @author Claus
 */
@Log4j2
@Getter
@Setter
@ToString
public abstract class AbstractEntity implements LifeForm, Serializable
{
    /**
     * the position on the map, filled for NPC and Player, not filled for World
     */
    protected Point mapPosition;

    /**
     * which weapon does entity wield?
     */
    protected Weapon weapon;
    /**
     * how much health does the entity have?
     */
    protected int health;
    protected int maxHealth;
    /**
     * armor class - we just add ac on top of each other, no body parts and so on
     */
    protected int armorClass;

    /**
     * state of the PC/NPC - alive or dead or any other really.
     */
    protected LifeFormState state;

    /**
     * number has either the player number or the number of the npc on the current map
     */
    protected int id;
    /**
     * the position on the UI, not sure whether it makes more sense to take position
     */
    private Point UIPosition;
    /**
     * hashtable with weapon, not sure whether this is one or two slots.
     */
    private Hashtable<Weapon, AbstractItem> holdEquipment = new Hashtable<>();

    /**
     * which shield does entity hold?
     */
    private AbstractItem shield;
    /**
     * armor types contains all the armor positions, so this is the way to go.
     */
    private Hashtable<ArmorPositions, AbstractItem> wearEquipment = new Hashtable<>();
    /**
     * each AbstractEntity has an inventory.
     */
    private Inventory inventory;
    /**
     * each Abstract Entity has attributes
     */
    private Attributes attributes;

    /**
     * is the entity a light source
     */
    private boolean lightSource;

    /**
     * how far does the light range go
     */
    private int lightRange;

    /**
     * what level does the entity have?
     */
    private int level;

    /**
     * what is the index of the  current image in the list
     */
    private int currImage;

    /**
     * what actions does the entity have in the queque?
     */
    private CommandQueue queuedActions;

    /**
     * what spells does the entity know?
     */
    private CopyOnWriteArrayList<AbstractSpell> spells;

    /**
     * what npctype is the entity?
     */
    private NPCType type;

    /**
     * what skills does the entity know?
     */
    private CopyOnWriteArrayList<AbstractSkill> skills;
    /**
     * who is the victim of the hostile npc?
     * Can also be used for non-hostile in case of healing and so on
     */
    private LifeForm victim;
    /**
     * has the NPC been spawned?
     */

    private BufferedImage defaultImage;

    private boolean spawned;


    private AbstractAction currentAction;

    /**
     * Position before the latest move; used for missile spawn when attack follows movement in the same turn.
     */
    private Point mapPositionBeforeLastMove;

    /**
     * Turn number in which the latest move happened.
     */
    private int lastMoveTurnNumber = -1;

    public AbstractEntity()
    {
        spells = new CopyOnWriteArrayList<>();
        skills = new CopyOnWriteArrayList<>();
        inventory = new Inventory();
        attributes = new Attributes();

        setLevel(1);
        setCurrImage(0);
        setState(LifeFormState.ALIVE);
    }

    public int getMaxHealth()
    {
        if (maxHealth <= 0)
        {
            maxHealth = GameConfiguration.baseHealth + getLevel() * 10;
        }
        return maxHealth;
    }

    public void setMaxHealth(int maxHealth)
    {
        this.maxHealth = Math.max(Math.max(1, maxHealth), health);
    }

    public void setHealth(int health)
    {
        this.health = health;
        if (health > maxHealth)
        {
            maxHealth = health;
        }
    }

    public void setLevel(int level)
    {
        int previousDerivedMaximum = GameConfiguration.baseHealth + this.level * 10;
        this.level = Math.max(1, level);
        if (maxHealth == 0 || maxHealth == previousDerivedMaximum)
        {
            maxHealth = GameConfiguration.baseHealth + this.level * 10;
        }
    }

    public void setVictim(LifeForm victim)
    {
        if (victim == null)
        {
            this.victim = null;
            return;
        }
        if (!(victim.getState().equals(LifeFormState.DEAD)))
        {
            this.victim = victim;
        }
    }

    public boolean dropItem(AbstractItem affectedItem, MapTile tile)
    {
        if (affectedItem == null || tile == null || tile.getInventory() == null)
        {
            return false;
        }
        if (getInventory() == tile.getInventory())
        {
            logger.warn("dropItem aborted: source and target inventory are identical");
            return false;
        }
        if (!this.dropItem(affectedItem))
        {
            return false;
        }
        tile.getInventory().add(affectedItem);
        return true;
    }


    public boolean wearItemAtPosition(Armor armor, ArmorPositions pos)
    {
        if (getInventory().contains(armor))
        {
            if (getWearEquipment().get(pos) == null)
            {
                getWearEquipment().put(pos, armor);
                getInventory().remove(armor);
                return true;
            }
        }
        return false;
    }

    public boolean wearItem(Armor armor)
    {
        if (getInventory().contains(armor))
        {
            if (getWearEquipment().get(armor.getPosition()) == null)
            {
                getWearEquipment().put(armor.getPosition(), armor);
                getInventory().remove(armor);
                return true;
            }
            else
            {
                logger.info("already wearing something");
                return false;
            }
        }
        return false;
    }

    public abstract boolean wieldWeapon(Weapon weapon);

    public boolean removeItem(Armor armor)
    {
        if (getWearEquipment().get(armor.getPosition()) != null)
        {
            getWearEquipment().put(armor.getPosition(), null);
            getInventory().add(armor);
            return true;
        }
        else
        {
            return false;
        }

    }

    public boolean removeItem(ArmorPositions pos)
    {
        if (getWearEquipment().get(pos) != null)
        {
            getInventory().add(getWearEquipment().get(pos));
            if (GameConfiguration.debugNPC == true)
            {
                logger.debug("entity {} Wear  equipment: {}", this.getId(), getWearEquipment());
            }
            getWearEquipment().remove(pos);
            return true;
        }
        else
        {
            return false;
        }

    }

    public boolean removeWeapon(Weapon weapon)
    {
        if (getHoldEquipment() != null)
        {
            getHoldEquipment().put(weapon, null);
            getInventory().add(weapon);
            return true;
        }
        else
        {
            return false;
        }
    }

    public synchronized Inventory getInventory()
    {
        return inventory;
    }


    public boolean getItem(AbstractItem item)
    {
        getInventory().add(item);
        return true;
    }

    /**
     * gets the top item from the map tile
     *
     * @param tile the map tile under the cursor
     * @return success or false
     */
    public boolean getItem(MapTile tile)
    {
        if (tile.getInventory() != null)
        {
            if (tile.getInventory().isEmpty())
            {
                return false;
            }
            else
            {
                getInventory().add(tile.getInventory().get(tile.getInventory().getSize() - 1));
                tile.getInventory().remove(tile.getInventory().get(tile.getInventory().getSize() - 1));
                return true;
            }
        }
        else
        {
            return false;
        }
    }

    public boolean getItems(ArrayList<AbstractItem> items)
    {
        for (AbstractItem i : items)
        {
            getInventory().add(i);
        }
        return true;
    }

    public boolean dropItem(AbstractItem item)
    {
        if (item == null || !getInventory().contains(item))
        {
            return false;
        }
        getInventory().remove(item);
        return !getInventory().contains(item);
    }

    public void equipItem(int selectionIndex)
    {
        AbstractItem item = getInventory().getElementAt(selectionIndex);
        if (item instanceof Weapon)
        {
            logger.info("wielding weapon");
            wieldWeapon((Weapon) item);
        }
        else if (item instanceof Armor)
        {
            wearItem((Armor) item);
        }
    }

    public GetAction lookAroundForItems()
    {
        Point position = getMapPosition();
        Point size = Game.getCurrent().getCurrentMap().getSize();
        Point[] neighbors = {
                new Point(position.x, position.y - 1),
                new Point(position.x + 1, position.y),
                new Point(position.x, position.y + 1),
                new Point(position.x - 1, position.y)
        };
        for (Point neighbor : neighbors)
        {
            if (neighbor.x >= 0 && neighbor.y >= 0 && neighbor.x < size.x && neighbor.y < size.y)
            {
                MapTile tile = Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(neighbor),
                        "Missing map tile at " + neighbor);
                if (!tile.getInventory().isEmpty())
                {
                    return new GetAction(neighbor);
                }
            }
        }
        return null;
    }

    /**
     * @param x - x coordinate
     * @param y - y coordinate
     */
    public void move(int x, int y)
    {
        if (this.getMapPosition() != null)
        {
            setMapPositionBeforeLastMove(new Point(this.getMapPosition().x, this.getMapPosition().y));
            setLastMoveTurnNumber(Game.getCurrent().getTurnNumber());
        }
        Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(this.getMapPosition())).setBlocked(false);
        MapUtils.getMapTileByCoordinatesAsPoint(this.getMapPosition()).setLifeForm(null);
        this.getMapPosition().move(x, y);
        Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(this.getMapPosition())).setBlocked(true);
        MapUtils.getMapTileByCoordinatesAsPoint(this.getMapPosition()).setLifeForm(this);
        //EventBus.getDefault().post(new PlayerPositionChanged(Game.getCurrent().getCurrentPlayer()));
    }


    /**
     * @param tileByCoordinates target tile
     */
    public abstract boolean moveTo(MapTile tileByCoordinates);

    public void handleOpening(MapTile tile)
    {
        switch (tile.getType())
        {
            case GATEOPEN, WOODDOOROPEN, STONEDOOROPEN:
                if (!(tile.isBlocked()))
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.info("closing {}", tile.getType());
                    }
                    tile.switchTileType();
                }
                else
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.info("do not close opening: {} because it is blocked", tile.getType());
                    }
                }
                break;
            case GATECLOSED, WOODDOORCLOSED, STONEDOORCLOSED:
                if (GameConfiguration.debugNPC == true)
                {
                    logger.info("opening {}", tile.getType());
                }
                tile.switchTileType();
                break;
            default:
                logger.error("No door or gate here!");
        }
    }


    public boolean attack(MapTile tileByCoordinates)
    {
        if (GameConfiguration.debugNPC == true)
        {
            logger.info("{} attacking {}", this.getId(), tileByCoordinates.getLifeForm());
        }
        MapTile tile = null;

        if (getVictim() != null)
        {
            if (!(getVictim().getState().equals(LifeFormState.DEAD)))
            {
                tile = MapUtils.getMapTileByCoordinatesAsPoint(getVictim().getMapPosition());
            }
            else
            {
                tile = tileByCoordinates;
            }
        }
        else
        {
            tile = tileByCoordinates;
        }

        if (GameConfiguration.debugEvents == true)
        {
            logger.debug("fire new game state: combat");
        }
        EventBus.getDefault().post(new GameStateChanged(GameState.COMBAT));

        if (tile != null)
        {
            if (tile.getLifeForm() != null)
            {
                LifeForm n = tile.getLifeForm();
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("we found the tile {}, its the victims: {}", tile, n);
                }
                if (getWeapon() == null)
                {
                    setWeapon(ItemManager.getWeaponList().get(1));
                }

                n.setHostile(true);
                n.setVictim(this);

                if (getWeapon().getType().equals(WeaponTypes.RANGED))
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("here at ranged attack");
                    }
                    Point sourceMapPosition = this.getMapPosition();
                    Point sourceUIPosition;
                    if (this.isPlayer())
                    {
                        sourceUIPosition = Game.getCurrent().getCurrentPlayer().getUIPosition();
                    }
                    else
                    {
                        sourceUIPosition = MapUtils.calculateUIPositionFromMapOffset(sourceMapPosition);
                    }

                    Point targetUIPosition = MapUtils.calculateUIPositionFromMapOffset(tile.getMapPosition());

                    Point sourcePosition = new Point(
                            sourceUIPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2),
                            sourceUIPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)
                    );
                    Point targetPosition = new Point(
                            targetUIPosition.x * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2),
                            targetUIPosition.y * GameConfiguration.tileSize + (GameConfiguration.tileSize / 2)
                    );
                    Missile m = new Missile(sourcePosition, targetPosition);
                    Game.getCurrent().getCurrentMap().setActiveMissile(m);

                    try
                    {
                        //TODO design improved - animation state now managed by backend AnimationStateManager
                        // Post backend animation state change event
                        AnimationStateManager.setHitMissAnimationRunning(true);
                        EventBus.getDefault().post(new BackendAnimationStateChanged(AnimationStateManager.getAnimationState()));

                        HitMissImageTimerTask task = new HitMissImageTimerTask(n);
                        TimerManager.getHitMissImageTimer().setHitMissImageTimerTask(task);
                        TimerManager.getHitMissImageTimer().schedule(TimerManager.getHitMissImageTimer().getHitMissImageTimerTask(), GameConfiguration.hitormissTimerDuration);
                        if (GameConfiguration.useUtilTimerForAnimation)
                        {
                            if (GameConfiguration.debugTimers == true)
                            {
                                logger.debug("re-creating util timer for animation during attack");
                            }
                            TimerManager.getAnimationSystemUtilTimer().cancel();
                            TimerManager.getAnimationSystemUtilTimer().purge();
                            TimerManager.setAnimationSystemUtilTimer(new AnimationSystemUtilTimer());
                            AnimationSystemTimerTask animationSystemTimerTask = new AnimationSystemTimerTask();
                            TimerManager.getAnimationSystemUtilTimer().schedule(animationSystemTimerTask, GameConfiguration.animationLifeformDelay, GameConfiguration.animationLifeformDelay);
                            AnimationStateManager.setHitMissAnimationRunning(false);
                            EventBus.getDefault().post(new BackendAnimationStateChanged(AnimationStateManager.getAnimationState()));
                        }
                        else
                        {
                            if (GameConfiguration.debugTimers == true)
                            {
                                logger.debug("re-creating swing timer for animation during attack");
                            }
                            AnimationSystemActionListener animationSystemActionListener = new AnimationSystemActionListener();
                            TimerManager.setAnimationSystemTimer(new AnimationSystemTimer(GameConfiguration.animationLifeformDelay, animationSystemActionListener));
                            TimerManager.getAnimationSystemTimer().setRepeats(true);
                            TimerManager.getAnimationSystemTimer().start();
                            AnimationStateManager.setHitMissAnimationRunning(false);
                            EventBus.getDefault().post(new BackendAnimationStateChanged(AnimationStateManager.getAnimationState()));
                        }
                    }
                    catch (Exception e)
                    {
                        TimerManager.setHitMissInFlight(false);
                        AnimationStateManager.resetAnimationState();
                        if (GameConfiguration.debugTimers == true)
                        {
                            logger.debug("there is an issue with setting the timer for the hit animation: {}", e.toString());
                        }
                    }

                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("hitting victim: {}", n);
                    }
                    if (!(n.getState().equals(LifeFormState.DEAD)))
                    {
                        if (NPCUtils.calculateHit(this, n))
                        {
                            if (GameConfiguration.debugNPC == true)
                            {
                                logger.debug("ranged hit");
                            }
                            n.decreaseHealth(5);
                            if (GameConfiguration.debugEvents == true)
                            {
                                logger.debug("fire new lifeform animation");
                            }
                            EventBus.getDefault().post(new AnimatedRepresentationChanged(n));
                            return true;
                        }
                        else
                        {
                            if (GameConfiguration.debugNPC == true)
                            {
                                logger.debug("miss");
                            }
                            n.evade();
                            if (GameConfiguration.debugEvents == true)
                            {
                                logger.debug("fire new life form animation");
                            }
                            EventBus.getDefault().post(new AnimatedRepresentationChanged(n));
                            return false;
                        }
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("victim {} is dead", n);
                        }
                        n.evade();
                        EventBus.getDefault().post(new AnimatedRepresentationChanged(n));
                        return false;
                    }
                }
                else
                {
                    if (GameConfiguration.debugNPC == true)
                    {
                        logger.debug("melee");
                        logger.debug("hitting victim: {}", n);
                    }
                    if (NPCUtils.calculateHit(this, n))
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("melee hit");
                        }
                        n.decreaseHealth(5);
                        return true;
                    }
                    else
                    {
                        if (GameConfiguration.debugNPC == true)
                        {
                            logger.debug("miss");
                        }
                        n.evade();
                        return false;
                    }
                }
            }
            else
            {
                if (GameConfiguration.debugNPC == true)
                {
                    logger.debug("no lifeform on tile");
                }
                return false;
            }
        }
        return false;
    }


    @Override
    public void evade()
    {
        this.setCurrImage(ImageManager.getActionImage(ActionStates.MISS));
        if (GameConfiguration.debugEvents == true)
        {
            logger.debug("fire new life form animation");
        }
        EventBus.getDefault().post(new AnimatedRepresentationChanged(this));
    }


    @Override
    public void increaseHealth(int i)
    {
        this.setCurrImage(ImageManager.getActionImage(ActionStates.HEAL));
        if (GameConfiguration.debugEvents == true)
        {
            logger.debug("fire new life form animation");
        }
        EventBus.getDefault().post(new AnimatedRepresentationChanged(this));

        if (getHealth() >= 0)
        {
            setHealth(Math.min(getMaxHealth(), getHealth() + i));
            setState(LifeFormState.ALIVE);
        }
        else
        //what is dead will stay dead
        {
            setHealth(-1);
            setState(LifeFormState.DEAD);
            setHostile(false);
        }
    }

    @Override
    public void decreaseHealth(int i)
    {
        this.setCurrImage(ImageManager.getActionImage(ActionStates.HIT));
        if (GameConfiguration.debugEvents == true)
        {
            logger.debug("fire new life form animation");
        }
        EventBus.getDefault().post(new AnimatedRepresentationChanged(this));

        if (getHealth() - i > 0)
        {
            setHealth(getHealth() - i);
        }
        else if (getHealth() - i == 0)
        {
            setHealth(0);
            setState(LifeFormState.UNCONSCIOUS);
            setHostile(false);
        }
        else
        {
            setHealth(-1);
            setState(LifeFormState.DEAD);
            setHostile(false);
        }

        if (getState().equals(LifeFormState.DEAD))
        {
            if (Game.getCurrent() != null && Game.getCurrent().getCurrentMap() != null)
            {
                Game.getCurrent().getCurrentMap().setSpawnCounter(Game.getCurrent().getCurrentMap().getSpawnCounter() - 1);
            }
            MapTile currentTile = null;
            if (this.getMapPosition() != null)
            {
                currentTile = MapUtils.getMapTileByCoordinatesAsPoint(this.getMapPosition());
            }
            if (currentTile != null)
            {
                currentTile.setBlocked(false);
            }
            setHostile(false);
        }
    }


    protected boolean push(Point source)
    {
        MapTile sourceTile = Game.getCurrent().getCurrentMap().mapTiles[source.x][source.y];
        Directions sourceDir = MapUtils.calculateDirectionOfMapTileFromPlayer(sourceTile.getMapPosition(), this.getMapPosition());
        MapTile targetTile = MapUtils.calculateTileByDirection(sourceTile.getMapPosition(), sourceDir);

        if (sourceTile.getFurniture() != null)
        {
            if (targetTile.isBlocked())
            {
                return false;
            }
            else
            {
                targetTile.setFurniture(sourceTile.getFurniture());
                sourceTile.setFurniture(null);
                return true;
            }
        }
        else
        {
            return false;
        }
    }

    protected boolean yank(Point source)
    {
        MapTile sourceTile = Game.getCurrent().getCurrentMap().mapTiles[source.x][source.y];
        Directions sourceDir = MapUtils.calculateDirectionOfMapTileFromPlayer(sourceTile.getMapPosition(), this.getMapPosition());
        Directions targetDir = MapUtils.invertDirection(sourceDir);
        MapTile targetTile = MapUtils.calculateTileByDirection(this.getMapPosition(), targetDir);

        if (sourceTile.getFurniture() != null)
        {
            if (targetTile.isBlocked())
            {
                return false;
            }
            else
            {
                targetTile.setFurniture(sourceTile.getFurniture());
                sourceTile.setFurniture(null);
                return true;
            }
        }
        else
        {
            return false;
        }
    }

    @Override
    public boolean hasTwoActions()
    {
        return getAttributes().get(AttributeTypes.DEXTERITY).getValue() >= GameConfiguration.dexterityThreshold;
    }

    /**
     * So we have found an exit point - switch to the target map - map is identified by name for now NPCs stay on the map on the places in the state that they are in. If there is a time system in the
     * future, perhaps there will be npc routines that are running even if the player is not on the map and only drawn once the player is on the map? Player needs to be removed from the map once the
     * map is being switched. needs to be added to the new map.
     */
    public boolean switchMap()
    {
        logger.info("start: switching map");

        Map oldMap = Game.getCurrent().getCurrentMap();
        Point currentPosition = new Point(this.getMapPosition().x, this.getMapPosition().y);
        MapTile exit = MapUtils.getMapTileByCoordinates(oldMap, currentPosition.x, currentPosition.y);
        if (exit == null || exit.getTargetMap() == null || exit.getTargetCoordinates() == null)
        {
            logger.warn("map switch aborted: missing exit target on {}", currentPosition);
            return false;
        }

        String mapName = exit.getTargetMap();
        Point target = exit.getTargetCoordinates();
        logger.info("mapname: {}, target Tile coordinates: {}", mapName, target);

        for (Map root : Game.getCurrent().getMaps())
        {
            Map m = findMapByName(root, mapName);
            if (m != null)
            {
                m.initialize();
                logger.debug("mapname: {}", mapName);
                logger.debug("current map before: {}", Game.getCurrent().getCurrentMap());
                MapTile oldTile = MapUtils.getMapTileByCoordinates(oldMap, currentPosition.x, currentPosition.y);
                MapTile targetTile = MapUtils.getMapTileByCoordinates(m, target.x, target.y);
                if (targetTile == null)
                {
                    logger.warn("map switch aborted: target tile {},{} not found on map {}", target.x, target.y, mapName);
                    return false;
                }
                if (targetTile.isBlocked())
                {
                    logger.warn("map switch aborted: target tile {},{} on map {} is blocked", target.x, target.y, mapName);
                    return false;
                }

                if (oldTile != null)
                {
                    oldTile.setBlocked(false);
                    oldTile.setLifeForm(null);
                }
                oldMap.getLifeForms().remove(this);
                Game.getCurrent().setCurrentMap(m);
                logger.debug("current map after: {}", Game.getCurrent().getCurrentMap());
                this.getMapPosition().move(targetTile.getX(), targetTile.getY());
                targetTile.setBlocked(true);
                logger.info("player map pos: {}", this.getMapPosition());
                logger.debug("target tile: {}", targetTile);
                targetTile.setLifeForm(this);
                if (!m.getLifeForms().contains(this))
                {
                    m.getLifeForms().add(this);
                }
                //EventBus.getDefault().post(new PlayerPositionChanged(Game.getCurrent().getCurrentPlayer()));

                logger.debug("new position: {}", this.getMapPosition());
                logger.info("end: switching map");
                return true;
                //setAnimatedEntities(animatedEntities = new ArrayList<>());
                //addAnimatedEntities();
            }
        }
        logger.warn("map switch aborted: target map {} not found", mapName);
        logger.info("end: switching map");
        return false;
    }

    protected Map findMapByName(Map map, String name)
    {
        if (map.getName() != null && map.getName().equalsIgnoreCase(name))
        {
            return map;
        }
        if (map.getChildMaps() != null)
        {
            for (Map child : map.getChildMaps())
            {
                Map match = findMapByName(child, name);
                if (match != null)
                {
                    return match;
                }
            }
        }
        return null;
    }

    protected void castSpell(AbstractAction action)
    {
        MapTile tile = Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(action.getEvent().getGetWhere()));
        logger.info("cast spell: {}", action.getEvent().getCurrentSpell().getName());
        switch (action.getEvent().getCurrentSpell().getId())
        {
            case 1:
                if (tile.getLifeForm() != null)
                {
                    tile.getLifeForm().decreaseHealth(5);
                    tile.getLifeForm().setHostile(true);
                    tile.getLifeForm().setVictim(this);
                }
                break;
            case 2:
                if (tile.getLifeForm() != null)
                {
                    tile.getLifeForm().increaseHealth(5);
                }
                break;
            case 3:
                if (tile.getLifeForm() != null)
                {
                    tile.getLifeForm().setState(LifeFormState.ALIVE);
                }
                break;
            default:
                logger.debug("unknown spell");
        }

        //logger.debug("to be implemented");
    }

    public void setMapPosition(Point position)
    {
        //if map position is still null during creation - dynamic spawning is the case
        //just return, as position will be set afterwards anyways.
        if (position == null)
        {
            return;
        }

        this.mapPosition = position;
    }

    public void setMapPosition(int x, int y)
    {
        setMapPosition(new Point(x, y));
    }
}
