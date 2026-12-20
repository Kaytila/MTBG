package net.ck.mtbg.backend.queuing;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;

import java.io.Serializable;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * A queue of actions to run one after another.
 */
@Log4j2
@Getter
@Setter
@ToString
public class CommandQueue implements Queue, Serializable
{
    private ArrayList<AbstractKeyboardAction> actionList;

    public CommandQueue()
    {
        actionList = new ArrayList<>();
    }

    public CommandQueue(CommandQueue that)
    {
        this.actionList = new ArrayList<>(that.getActionList());
    }

    @Override
    public int size()
    {
        return getActionList().size();
    }

    public boolean isEmpty()
    {
        return getActionList().isEmpty();
    }

    @Override
    public boolean contains(Object o)
    {
        return getActionList().contains(o);
    }

    @Override
    public Iterator iterator()
    {
        return Objects.requireNonNull(getActionList().iterator());
    }

    @Override
    public void forEach(Consumer action)
    {
        Queue.super.forEach(action);
    }

    @Override
    public Object[] toArray()
    {
        return getActionList().toArray();
    }

    @Override
    public Object[] toArray(IntFunction generator)
    {
        return Queue.super.toArray(generator);
    }

    @Override
    public Object[] toArray(Object[] a)
    {
        return getActionList().toArray(a);
    }

    public void addEntry(AbstractKeyboardAction action)
    {
        add(action);
    }

    public boolean add(AbstractKeyboardAction action)
    {
        return getActionList().add(Objects.requireNonNull(action, "action"));
    }

    public boolean remove(AbstractKeyboardAction action)
    {
        return getActionList().remove(action);
    }

    @Override
    public boolean addAll(Collection c)
    {
        ArrayList<AbstractKeyboardAction> actions = new ArrayList<>();
        for (Object action : c)
        {
            actions.add((AbstractKeyboardAction) Objects.requireNonNull(action, "action"));
        }
        return getActionList().addAll(actions);
    }

    @Override
    public boolean removeIf(Predicate filter)
    {
        return Queue.super.removeIf(filter);
    }

    @Override
    public void clear()
    {
        getActionList().clear();
    }

    @Override
    public Spliterator spliterator()
    {
        return Queue.super.spliterator();
    }

    @Override
    public Stream stream()
    {
        return Queue.super.stream();
    }

    @Override
    public Stream parallelStream()
    {
        return Queue.super.parallelStream();
    }

    @Override
    public boolean retainAll(Collection c)
    {
        return getActionList().retainAll(c);
    }

    @Override
    public boolean removeAll(Collection c)
    {
        return getActionList().removeAll(c);
    }

    @Override
    public boolean containsAll(Collection c)
    {
        return getActionList().containsAll(c);
    }

    @Override
    public boolean add(Object action)
    {
        return add((AbstractKeyboardAction) Objects.requireNonNull(action, "action"));
    }

    @Override
    public boolean remove(Object action)
    {
        return getActionList().remove(action);
    }

    @Override
    public boolean offer(Object action)
    {
        return add(action);
    }

    @Override
    public AbstractKeyboardAction remove()
    {
        if (getActionList().isEmpty())
        {
            throw new NoSuchElementException("CommandQueue is empty");
        }
        return getActionList().remove(0);
    }

    @Override
    public AbstractKeyboardAction poll()
    {
        if (getActionList().isEmpty())
        {
            return null;
        }
        return getActionList().remove(0);
    }

    @Override
    public AbstractKeyboardAction element()
    {
        if (getActionList().isEmpty())
        {
            throw new NoSuchElementException("CommandQueue is empty");
        }
        return getActionList().get(0);
    }

    @Override
    public AbstractKeyboardAction peek()
    {
        if (getActionList().isEmpty())
        {
            return null;
        }
        return getActionList().get(0);
    }
}
