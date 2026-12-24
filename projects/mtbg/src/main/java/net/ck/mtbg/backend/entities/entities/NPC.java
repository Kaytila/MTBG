package net.ck.mtbg.backend.entities.entities;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.backend.actions.AbstractAction;
import net.ck.mtbg.backend.actions.NPCAction;
import net.ck.mtbg.backend.applications.Game;
import net.ck.mtbg.backend.configuration.GameConfiguration;
import net.ck.mtbg.backend.entities.Inventory;
import net.ck.mtbg.backend.entities.attributes.AttributeTypes;
import net.ck.mtbg.backend.entities.attributes.Attributes;
import net.ck.mtbg.backend.queuing.CommandQueue;
import net.ck.mtbg.backend.queuing.Schedule;
import net.ck.mtbg.backend.queuing.ScheduleActivity;
import net.ck.mtbg.backend.state.CommandSuccessMachine;
import net.ck.mtbg.backend.state.ItemManager;
import net.ck.mtbg.backend.time.GameTime;
import net.ck.mtbg.items.*;
import net.ck.mtbg.map.Map;
import net.ck.mtbg.map.MapTile;
import net.ck.mtbg.map.TileTypes;
import net.ck.mtbg.util.astar.AStar;
import net.ck.mtbg.util.communication.keyboard.gameactions.*;
import net.ck.mtbg.util.communication.time.GameTimeChanged;
import net.ck.mtbg.util.utils.ImageUtils;
import net.ck.mtbg.util.utils.MapUtils;
import net.ck.mtbg.util.utils.NPCUtils;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;

import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;

@Log4j2
@Getter
@Setter
@ToString
public class NPC extends AbstractEntity
{
    private NPC(boolean restoration)
    {
        mobasks = new Hashtable<>();
        setQueuedActions(new CommandQueue());
    }

    public static NPC forRestoration()
    {
        return new NPC(true);
    }

    private Hashtable<String, String> mobasks;

    private boolean hostile;

    /**
     * describes whether a npc is moving or not (outside of schedules)
     * return true - meaning static, or false, meaning moving
     */
    private boolean isStatic;

    /**
     * helper variable - does the npc have a ranged weapon?
     */
    private boolean ranged;
    /**
     * original position on the map - remember the placement that the npc does not wander off too much
     */
    private Point originalMapPosition;
    /**
     * the original target map position
     */
    private Point originalTargetMapPosition;
    /**
     * the current target map position
     */
    private Point targetMapPosition;
    /**
     * is the npc patrolling between two fix points
     */
    private boolean patrolling;
    /**
     * does the NPC have a full schedule?
     */
    private Schedule schedule;

    /**
     * what action is currently running on NPC
     */
    private AbstractKeyboardAction runningAction;

    public NPC(Integer i, Point p)
    {
        //logger.info("initialize properly");
        setId(i);
        setStatic(false);
        setOriginalMapPosition(new Point(p.x, p.y));
        setMapPosition(new Point(p.x, p.y));

        setQueuedActions(new CommandQueue());
        registerForEventsIfNeeded();

        if (getAttributes().get(AttributeTypes.STRENGTH).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.STRENGTH).setValue(10);
        }
        if (getAttributes().get(AttributeTypes.DEXTERITY).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.DEXTERITY).setValue(10);
        }
        if (getAttributes().get(AttributeTypes.CONSTITUTION).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.CONSTITUTION).setValue(10);
        }
        if (getAttributes().get(AttributeTypes.INTELLIGENCE).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.INTELLIGENCE).setValue(10);
        }

        setHealth(GameConfiguration.baseHealth + (getLevel() * 10));
        setState(LifeFormState.ALIVE);
        setArmorClass(0);
        equipDefaultWeapon();
    }

    public NPC()
    {
        super();
        mobasks = new Hashtable<>();
        setStatic(false);
        setQueuedActions(new CommandQueue());
        setHealth(GameConfiguration.baseHealth + (getLevel() * 10));
        setState(LifeFormState.ALIVE);
        setArmorClass(0);
        equipDefaultWeapon();
        registerForEventsIfNeeded();

    }


    public NPC(NPC that)
    {
        this(
                that.getId(),
                that.isStatic(),
                that.isRanged(),
                that.isHostile(),
                that.isPatrolling(),
                that.isLightSource(),
                that.getLevel(),
                that.getMapPosition() != null ? new Point(that.getMapPosition()) : null,
                that.getSchedule() != null ? new Schedule(that.getSchedule()) : null,
                that.getAttributes() != null ? new Attributes(that.getAttributes()) : null,
                that.getOriginalMapPosition() != null ? new Point(that.getOriginalMapPosition()) : null,
                that.getOriginalTargetMapPosition() != null ? new Point(that.getOriginalTargetMapPosition()) : null,
                that.getTargetMapPosition() != null ? new Point(that.getTargetMapPosition()) : null,
                that.getMobasks() != null ? new Hashtable<>(that.getMobasks()) : new Hashtable<>(),
                that.getRunningAction(),
                that.getArmorClass(),
                that.getQueuedActions() != null ? new CommandQueue(that.getQueuedActions()) : new CommandQueue(),
                that.getCurrImage(),
                that.getHealth(),
                that.getHoldEquipment() != null ? new Hashtable<>(that.getHoldEquipment()) : new Hashtable<>(),
                that.getInventory() != null ? new Inventory(that.getInventory()) : new Inventory(),
                that.getLightRange(),
                that.getState(),
                that.getType()
        );
    }

    private void equipDefaultWeapon()
    {
        Weapon defaultWeapon = ItemManager.getWeaponList().get(1);
        if (defaultWeapon == null)
        {
            return;
        }
        if (!getInventory().contains(defaultWeapon))
        {
            getInventory().add(defaultWeapon);
        }
        if (getWeapon() == null)
        {
            wieldWeapon(defaultWeapon);
        }
    }

    public NPC(int id, boolean aStatic, boolean ranged, boolean hostile, boolean patrolling, boolean lightSource, int level, Point mapPosition, Schedule schedule, Attributes attributes, Point originalMapPosition, Point originalTargetMapPosition, Point targetMapPosition, Hashtable<String, String> mobasks, AbstractKeyboardAction runningAction, int armorClass, CommandQueue queuedActions, int currImage, int health, Hashtable<Weapon, AbstractItem> holdEquipment, Inventory inventory, int lightrange, LifeFormState state, NPCType type)
    {
        this.setId(id);
        this.setStatic(aStatic);
        this.setRanged(ranged);
        this.setHostile(hostile);
        this.setPatrolling(patrolling);
        this.setLightSource(lightSource);
        this.setLevel(level);
        this.setMapPosition(mapPosition);
        this.setSchedule(schedule);
        this.setAttributes(attributes);
        this.setOriginalMapPosition(originalMapPosition);
        this.setOriginalTargetMapPosition(originalTargetMapPosition);
        this.setTargetMapPosition(targetMapPosition);
        this.setMobasks(mobasks);
        this.setRunningAction(runningAction);
        this.setQueuedActions(queuedActions);
        this.setArmorClass(armorClass);
        this.setCurrImage(currImage);
        this.setHealth(health);
        this.setHoldEquipment(holdEquipment);
        this.setInventory(inventory);
        this.setLightRange(lightrange);
        this.setState(state);
        this.setType(type);
        setStatic(false);
        setQueuedActions(new CommandQueue());
        registerForEventsIfNeeded();

        if (getAttributes().get(AttributeTypes.STRENGTH).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.STRENGTH).setValue(10);
        }
        if (getAttributes().get(AttributeTypes.DEXTERITY).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.DEXTERITY).setValue(10);
        }
        if (getAttributes().get(AttributeTypes.CONSTITUTION).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.CONSTITUTION).setValue(10);
        }
        if (getAttributes().get(AttributeTypes.INTELLIGENCE).getValue() == 0)
        {
            getAttributes().get(AttributeTypes.INTELLIGENCE).setValue(10);
        }

        setHealth(GameConfiguration.baseHealth + (getLevel() * 10));
        setState(LifeFormState.ALIVE);
        setArmorClass(0);
        getInventory().add(ItemFactory.createWeapon(ItemManager.getWeaponList().get(3).getId()));
        wieldWeapon(ItemFactory.createWeapon(ItemManager.getWeaponList().get(1).getId()));
        setDefaultImage(ImageUtils.loadImage("lifeforms" + File.separator + this.getType(), "image0"));
    }

    public void setOriginalTargetMapPosition(Point originalTargetMapPosition)
    {
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} changing setOriginalTargetMapPosition to: {} ", this.getId(), originalTargetMapPosition);
        }

        this.originalTargetMapPosition = originalTargetMapPosition;
    }

    @Override
    public boolean wieldWeapon(Weapon weapon)
    {
        if (getInventory().contains(weapon))
        {
            if (getWeapon() == null)
            {
                if (GameConfiguration.debugNPC)
                {
                    logger.debug("NPC {} wield weapon: {}", this.getId(), weapon);
                }
                setWeapon(weapon);
                getInventory().remove(weapon);
                return true;
            }
            else
            {
                if (GameConfiguration.debugNPC)
                {
                    logger.debug("NPC {} weapon: {}", this.getId(), getWeapon());
                    logger.debug("NPC {} cannot wield weapon", this.getId());
                }
                return false;
            }
        }
        //logger.info("should not be reachable");
        return false;
    }

    /**
     * we can only use initialize for programmatically adding NPCs to a map.
     * This might be due to spawning, but also due for tests.
     * Will need to check how this works best
     */
    public void initialize()
    {
        setStatic(false);
        setQueuedActions(new CommandQueue());
        registerForEventsIfNeeded();
        getAttributes().get(AttributeTypes.STRENGTH).setValue(10);
        getAttributes().get(AttributeTypes.DEXTERITY).setValue(10);
        getAttributes().get(AttributeTypes.CONSTITUTION).setValue(10);
        getAttributes().get(AttributeTypes.INTELLIGENCE).setValue(10);
        setHealth(GameConfiguration.baseHealth + (getLevel() * 10));
        setState(LifeFormState.ALIVE);
        setArmorClass(0);
        getInventory().add(ItemManager.getWeaponList().get(3));
        getInventory().add(ItemManager.getWeaponList().get(1));
        wieldWeapon(ItemManager.getWeaponList().get(1));

        setCurrImage(0);

        //TODO broken as fuck:
        //TODO initialized a npc not even on this map, breaking things because it does not have a type then

        /*if (getId() == 4)
        {
            logger.info("add schedule");
            setSchedule(new Schedule(this));
        }*/

        if (getOriginalMapPosition() == null)
        {
            if (getMapPosition() != null)
            {
                setOriginalMapPosition(new Point(getMapPosition()));
            }
        }
    }

    private void registerForEventsIfNeeded()
    {
        EventBus eventBus = EventBus.getDefault();
        if (!eventBus.isRegistered(this))
        {
            eventBus.register(this);
        }
    }

    /**
     * @param event GameTime has changed, check if there is a defined schedule for the npc
     */
    @Subscribe
    public void onMessageEvent(GameTimeChanged event)
    {
        checkSchedules(event);
    }

    private void checkSchedules(GameTimeChanged event)
    {
        if (this.getSchedule() != null)
        {
            if (this.getSchedule().isActive())
            {
                ScheduleActivity currentActivity = this.getSchedule().getCurrentlyActiveActivity();
                if (currentActivity != null)
                {
                    GameTime startTime = currentActivity.getStartTime();
                    if (Schedule.hasReachedTime(Game.getCurrent().getGameTime(), startTime))
                    {
                        currentActivity.setActive(true);
                    }
                }
            }

            if (GameConfiguration.debugSchedule)
            {
                logger.debug("npc {} checking schedule at {}", this.getId(), event.getType());
            }
        }
    }


    /**
     * looks at the maptile - will show tile type, furniture, inventory in some way or another.
     *
     * @param maptile the maptile which was selected as target
     */
    public void look(MapTile maptile)
    {
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} looking:", this.getId());
            logger.debug("maptile: {}", maptile);
            logger.debug("maptile furniture: {}", maptile.getFurniture());
            logger.debug("maptile inventory: {}", maptile.getInventory());
            logger.debug("maptile blocked: {}", maptile.isBlocked());
        }

        for (AbstractItem item : maptile.getInventory().getInventory())
        {
            logger.info("item: {}", item);
        }

        if (maptile.getFurniture() != null)
        {
            logger.debug("there is furniture");
            FurnitureItem item = maptile.getFurniture();
            if (item.isFurniture())
            {
                logger.debug("it really is furniture");
                if (item.isBurning())
                {
                    logger.debug("item is burning, turn it off");
                    item.setBurning(false);
                }
                else
                {
                    logger.debug("item is not burning, turn it on");
                    item.setBurning(true);
                }
            }
        }

        if (maptile.getType().equals(TileTypes.SIGNPOST))
        {
            move(maptile.getTargetCoordinates().x, maptile.getTargetCoordinates().y);
        }
    }

    public void say(String message)
    {
        logger.info("NPC {} says: {}", this.id, message);
    }

    @Override
    public boolean isPlayer()
    {
        return false;
    }

    /**
     * <npc>
     * <id>1</id>
     * <mapPosition>
     * 8,17
     * </mapPosition>
     * <targetPosition>
     * 11,17
     * </targetPosition>
     * </npc>
     *
     * @return returns the XML representation of the NPC
     */
    @Override
    public String toXML()
    {
        String targetPosition = "";
        if (getTargetMapPosition() != null)
        {
            targetPosition = "<targetPosition>" + this.getTargetMapPosition().x + "," + this.getTargetMapPosition().y + "</targetPosition>";
        }
        return "<npc>" + "\n"
                + "<id>" + this.getId() + "</id>" + "\n"
                + "<mapPosition>" + this.getMapPosition().x + "," + this.getMapPosition().y + "</mapPosition>" + "\n"
                + targetPosition + "\n"
                + "</npc>";
    }


    /**
     * @param action KeyboardAction.type
     */
    public void doAction(AbstractAction action)
    {
        if (action.getClass().getSimpleName().equalsIgnoreCase("PlayerAction"))
        {
            logger.error("this is wrong: {}", action.getClass().getSimpleName());
        }
        setCurrentAction(action);
        if (!NPCUtils.isActive(this))
        {
            return;
        }

        if (GameConfiguration.debugNPC)
        {
            logger.debug("npc {} do action: {}", this.getId(), action.toString());
        }

        Point p = getMapPosition();
        Point mapsize = Game.getCurrent().getCurrentMap().getSize();

        int xBorder = mapsize.x;
        int yBorder = mapsize.y;

        boolean success = false;

        switch (action.getType())
        {
            case EAST:
                // logger.info("p: {}", p.toString());

                if (p.x + 1 < xBorder)
                {
                    if (!(MapUtils.lookAhead((p.x + 1), (p.y))))
                    {
                        if (GameConfiguration.debugNPC)
                        {
                            logger.debug("npc {}, move east", this.getId());
                        }
                        this.move((p.x + 1), p.y);
                        success = true;
                    }
                    else
                    {
                        MapTile eastTile = MapUtils.getMapTileByCoordinates((p.x + 1), p.y);
                        if (eastTile != null && eastTile.isOpenable())
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} open east and walk east", this.getId());
                            }
                            this.handleOpening(eastTile);
                            this.move((p.x + 1), p.y);
                            success = true;
                        }
                        else
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} EAST blocked", this.getId());
                            }
                        }
                    }
                }
                else
                {
                    if (GameConfiguration.debugNPC)
                    {
                        logger.debug("NPC {} eastern border, ignore wrapping for now", this.getId());
                    }
                }
                break;
            case ENTER:
                if (GameConfiguration.debugNPC)
                {
                    logger.debug("NPC {} loading new map", this.getId());
                }
                switchMap();
                break;
            case ESC:
                break;
            case NORTH:
                // logger.info("p: {}", p.toString());
                if (p.y > 0)
                {
                    if (!(MapUtils.lookAhead((p.x), (p.y - 1))))
                    {
                        if (GameConfiguration.debugNPC)
                        {
                            logger.debug("NPC {} move north", this.getId());
                        }
                        this.move((p.x), (p.y - 1));
                        success = true;
                    }
                    else
                    {
                        MapTile northTile = MapUtils.getMapTileByCoordinates(p.x, (p.y - 1));
                        if (northTile != null && northTile.isOpenable())
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} open north and walk north", this.getId());
                            }
                            this.handleOpening(northTile);
                            this.move((p.x), (p.y - 1));
                            success = true;
                        }
                        else
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} NORTH blocked", this.getId());
                            }
                        }
                    }
                }
                else
                {
                    if (GameConfiguration.debugNPC)
                    {
                        logger.debug("NPC {} already at zero y", this.getId());
                    }
                }
                break;
            case NULL:
                logger.error("NULL?");
                break;
            case SOUTH:
                // logger.info("p: {}", p.toString());
                if (p.y + 1 < yBorder)
                {
                    if (!(MapUtils.lookAhead((p.x), (p.y + 1))))
                    {
                        if (GameConfiguration.debugNPC)
                        {
                            logger.debug("NPC {} move south", this.getId());
                        }
                        this.move((p.x), (p.y + 1));
                        success = true;
                    }
                    else
                    {
                        MapTile southTile = MapUtils.getMapTileByCoordinates(p.x, (p.y + 1));
                        if (southTile != null && southTile.isOpenable())
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} open south and walk south", this.getId());
                            }
                            this.handleOpening(southTile);
                            this.move((p.x), (p.y + 1));
                            success = true;
                        }
                        else
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} SOUTH blocked", this.getId());
                            }
                        }
                    }

                }
                else
                {
                    if (GameConfiguration.debugNPC)
                    {
                        logger.debug("NPC {} southern border, ignore wrapping for now", this.getId());
                    }
                }
                break;
            case WEST:
                // logger.info("p: {}", p.toString());
                if (p.x > 0)
                {
                    if (!(MapUtils.lookAhead((p.x - 1), (p.y))))
                    {
                        if (GameConfiguration.debugNPC)
                        {
                            logger.debug("NPC {} move west", this.getId());
                        }
                        this.move((p.x - 1), (p.y));
                        success = true;
                    }
                    else
                    {
                        MapTile westTile = MapUtils.getMapTileByCoordinates((p.x - 1), p.y);
                        if (westTile != null && westTile.isOpenable())
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} open west and walk west", this.getId());
                            }
                            this.handleOpening(westTile);
                            this.move((p.x - 1), p.y);
                            success = true;
                        }
                        else
                        {
                            if (GameConfiguration.debugNPC)
                            {
                                logger.debug("NPC {} WEST BLOCKED", this.getId());
                            }
                        }
                    }
                }
                else
                {
                    if (GameConfiguration.debugNPC)
                    {
                        logger.debug("NPC {} already at zero x", this.getId());
                    }
                }
                break;
            case SPACE:
                success = true;
                break;
            case GET:
                success = this.getItem(Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(action.getEvent().getGetWhere())));
                break;

            case DROP:
                success = this.dropItem(action.getEvent().getAffectedItem(), Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(action.getEvent().getGetWhere())));
                break;

            case TALK:
                if (GameConfiguration.debugNPC)
                {
                    logger.debug("NPC {} doing talk action", this.getId());
                }
                break;

            case MOVE:
                success = this.moveTo(MapUtils.getMapTileByCoordinatesAsPoint(action.getEvent().getGetWhere()));
                break;

            case OPEN:
                Point openingPosition = action.getEvent().getGetWhere();
                MapTile opening = openingPosition == null ? null : MapUtils.getMapTileByCoordinatesAsPoint(openingPosition);
                if (opening != null && !getMapPosition().equals(openingPosition)
                        && MapUtils.isAdjacent(getMapPosition(), openingPosition)
                        && opening.getType() != null && opening.isOpenable()
                        && (!(action.getEvent() instanceof CloseDoorAction) || opening.isOpen())
                        && (!opening.isOpen() || (!opening.isBlocked() && opening.getLifeForm() == null)))
                {
                    handleOpening(opening);
                    success = true;
                }
                break;

            case SEARCH:
                search();
                break;

            case LOOK:
                this.look(Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(action.getEvent().getGetWhere())));
                /* this break decides whether after a look an attack follows, or now :D                 */
                break;

            case ATTACK:
                success = attack(Objects.requireNonNull(MapUtils.getMapTileByCoordinatesAsPoint(action.getEvent().getGetWhere())));
                break;
            default:
                logger.error("NPC {} doing default action, inventory does not need to be reverted for instance", this.getId());
                break;

        }
        action.setSuccess(success);
        CommandSuccessMachine.calculateSoundEffectNPC(action);
    }


    @Override
    public void search()
    {

    }


    public boolean isRanged()
    {
        Weapon equippedWeapon = this.getWeapon();
        if (equippedWeapon != null)
        {
            WeaponTypes equippedType = equippedWeapon.getType();
            if (equippedType == WeaponTypes.RANGED)
            {
                return true;
            }
        }

        for (AbstractItem item : this.getInventory().getInventory())
        {
            if (item instanceof Weapon inventoryWeapon)
            {
                if (inventoryWeapon.getType() == WeaponTypes.RANGED)
                {
                    return true;
                }
            }
        }

        return false;
    }


    /**
     * @param ranged - switch to this weapon type
     */
    public void switchWeapon(WeaponTypes ranged)
    {
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} switching weapon", this.getId());
        }
        if (getWeapon() != null && getWeapon().getType() == ranged)
        {
            return;
        }
        Weapon replacement = null;
        for (int i = 0; i < getInventory().getSize(); i++)
        {
            if (getInventory().getElementAt(i) instanceof Weapon inventoryWeapon)
            {
                if (inventoryWeapon.getType() == null)
                {
                    //TODO hack not sure why this could be the case, but it is currently
                    inventoryWeapon.setType(WeaponTypes.MELEE);
                }
                if (inventoryWeapon.getType().equals(ranged))
                {
                    replacement = inventoryWeapon;
                    break;
                }
            }
        }
        if (replacement == null)
        {
            return;
        }
        Weapon previous = getWeapon();
        setWeapon(null);
        if (previous != null)
        {
            getInventory().add(previous);
        }
        wieldWeapon(replacement);
    }

    public boolean moveTo(MapTile tileByCoordinates)
    {
        setQueuedActions(new CommandQueue());
        if (tileByCoordinates == null)
        {
            return false;
        }
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} start: {}", this.getId(), MapUtils.getMapTileByCoordinatesAsPoint(getMapPosition()));
            logger.debug("NPC {} finish: {}", this.getId(), tileByCoordinates);
        }
        CommandQueue queuedActions = getQueuedActions();
        if (queuedActions == null)
        {
            return false;
        }

        AStar.initialize(Game.getCurrent().getCurrentMap().getSize().y, Game.getCurrent().getCurrentMap().getSize().x, MapUtils.getMapTileByCoordinatesAsPoint(getMapPosition()), tileByCoordinates, Game.getCurrent().getCurrentMap());
        ArrayList<MapTile> path = (ArrayList<MapTile>) AStar.findPath();
        Point futureMapPosition = new Point(getMapPosition().x, getMapPosition().y);
        boolean plannedMove = false;
        for (MapTile node : path)
        {
            if (node.getMapPosition().equals(getMapPosition()))
            {
                if (GameConfiguration.debugASTAR)
                {
                    logger.debug("NPC {} start node", this.getId());
                }
            }
            else
            {
                if (node.x > futureMapPosition.x)
                {
                    if (GameConfiguration.debugASTAR)
                    {
                        logger.debug("NPC {} adding east action", this.getId());
                    }
                    queuedActions.addEntry(new EastAction());
                    futureMapPosition.move(futureMapPosition.x + 1, futureMapPosition.y);
                    plannedMove = true;
                }
                else if (node.x < futureMapPosition.x)
                {
                    if (GameConfiguration.debugASTAR)
                    {
                        logger.debug("NPC {} adding west action", this.getId());
                    }
                    queuedActions.addEntry(new WestAction());
                    futureMapPosition.move(futureMapPosition.x - 1, futureMapPosition.y);
                    plannedMove = true;
                }
                else if (node.y > futureMapPosition.y)
                {
                    if (GameConfiguration.debugASTAR)
                    {
                        logger.debug("NPC {} adding south action", this.getId());
                    }
                    queuedActions.addEntry(new SouthAction());
                    futureMapPosition.move(futureMapPosition.x, futureMapPosition.y + 1);
                    plannedMove = true;
                }
                else if (node.y < futureMapPosition.y)
                {
                    if (GameConfiguration.debugASTAR)
                    {
                        logger.debug("NPC {} adding north action", this.getId());
                    }
                    queuedActions.addEntry(new NorthAction());
                    futureMapPosition.move(futureMapPosition.x, futureMapPosition.y - 1);
                    plannedMove = true;
                }
            }
            if (node.getMapPosition().equals(tileByCoordinates.getMapPosition()))
            {
                if (GameConfiguration.debugASTAR)
                {
                    logger.debug("NPC {} target can be reached", this.getId());
                }
                //return true;
                if (queuedActions.peek() != null)
                {
                    //TODO
                    doAction(new NPCAction(queuedActions.poll()));
                }
                return true;
            }
        }
        return plannedMove;
    }

    /**
     * specialized method for NPC for switching maps.
     * Kudos to:
     * <a href="https://stackoverflow.com/questions/37793591/how-do-i-copy-arraylistt-in-java-multi-threaded-environment">https://stackoverflow.com/questions/37793591/how-do-i-copy-arraylistt-in-java-multi-threaded-environment</a>
     *
     * @return successfully switched map or not
     */
    public boolean switchMap()
    {
        //TODO something is buggy there somewhere
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} start: switching map", this.getId());
        }
        Map oldMap = Game.getCurrent().getCurrentMap();
        Point currentPosition = new Point(this.getMapPosition().x, this.getMapPosition().y);
        MapTile exit = MapUtils.getMapTileByCoordinates(oldMap, currentPosition.x, currentPosition.y);
        if (exit == null || exit.getTargetMap() == null || exit.getTargetCoordinates() == null)
        {
            logger.warn("NPC {} map switch aborted: missing exit target on {}", this.getId(), currentPosition);
            return false;
        }
        String mapName = exit.getTargetMap();
        Point target = exit.getTargetCoordinates();
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} map name: {}, target Tile: {}", this.getId(), mapName, target);
        }
        for (Map root : Game.getCurrent().getMaps())
        {
            Map m = findMapByName(root, mapName);
            if (m != null)
            {
                MapTile oldTile = MapUtils.getMapTileByCoordinates(oldMap, currentPosition.x, currentPosition.y);
                MapTile targetTile = MapUtils.getMapTileByCoordinates(m, target.x, target.y);
                if (targetTile == null)
                {
                    logger.warn("NPC {} map switch aborted: target tile {},{} not found on map {}", this.getId(), target.x, target.y, mapName);
                    return false;
                }
                if (targetTile.isBlocked())
                {
                    logger.warn("NPC {} map switch aborted: target tile {},{} on map {} is blocked", this.getId(), target.x, target.y, mapName);
                    return false;
                }

                oldMap.getLifeForms().remove(this);
                if (oldTile != null)
                {
                    oldTile.setBlocked(false);
                    oldTile.setLifeForm(null);
                }
                if (!m.getLifeForms().contains(this))
                {
                    m.getLifeForms().add(this);
                }
                this.setMapPosition(new Point(targetTile.getX(), targetTile.getY()));
                targetTile.setBlocked(true);
                targetTile.setLifeForm(this);
                if (GameConfiguration.debugNPC)
                {
                    logger.debug("NPC {} new position: {}", this.getId(), this.getMapPosition());
                }
                return true;
                //setAnimatedEntities(animatedEntities = new ArrayList<>());
                //addAnimatedEntities();
            }
        }
        if (GameConfiguration.debugNPC)
        {
            logger.debug("NPC {} end: switching map", this.getId());
        }
        logger.warn("NPC {} map switch aborted: target map {} not found", this.getId(), mapName);
        return false;
    }

    public EnterAction lookForExit()
    {
        EnterAction action = null;

        MapTile currentTile = MapUtils.getMapTileByCoordinatesAsPoint(this.getMapPosition());

        if (currentTile.getTargetCoordinates() != null)
        {
            action = new EnterAction();
        }
        return action;
    }

    @Override
    public Collection<NPCProperty> getProperties()
    {
        return List.of(
                new NPCPropertyImpl("level", getLevel(), int.class),
                new NPCPropertyImpl("patrolling", patrolling, boolean.class)
        );
    }
}
