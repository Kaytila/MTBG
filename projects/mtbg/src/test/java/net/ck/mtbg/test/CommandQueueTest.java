package net.ck.mtbg.test;

import net.ck.mtbg.backend.queuing.CommandQueue;
import net.ck.mtbg.util.communication.keyboard.gameactions.AbstractKeyboardAction;
import net.ck.mtbg.util.communication.keyboard.gameactions.EastAction;
import net.ck.mtbg.util.communication.keyboard.gameactions.NorthAction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("unchecked")
class CommandQueueTest
{
    @Test
    void actionsAreConsumedInFifoOrder()
    {
        CommandQueue queue = new CommandQueue();
        AbstractKeyboardAction north = new NorthAction();
        AbstractKeyboardAction east = new EastAction();
        queue.addEntry(north);
        queue.add(east);

        assertEquals(2, queue.size());
        assertSame(north, queue.peek());
        assertSame(north, queue.element());
        assertSame(north, queue.poll());
        assertSame(east, queue.remove());
        assertTrue(queue.isEmpty());
    }

    @Test
    void emptyQueueMethodsFollowQueueContract()
    {
        CommandQueue queue = new CommandQueue();
        assertNull(queue.peek());
        assertNull(queue.poll());
        assertThrows(NoSuchElementException.class, queue::element);
        assertThrows(NoSuchElementException.class, queue::remove);
    }

    @Test
    void copyHasIndependentQueueStorage()
    {
        CommandQueue original = new CommandQueue();
        AbstractKeyboardAction action = new EastAction();
        original.addEntry(action);
        CommandQueue copy = new CommandQueue(original);
        assertSame(action, copy.poll());
        assertSame(action, original.peek());
    }

    @Test
    void queueInterfaceSupportsAdd()
    {
        Queue<AbstractKeyboardAction> queue = new CommandQueue();
        AbstractKeyboardAction first = new NorthAction();
        assertTrue(queue.add(first));
        assertSame(first, queue.poll());
    }

    @Test
    void queueInterfaceSupportsOffer()
    {
        Queue<AbstractKeyboardAction> queue = new CommandQueue();
        AbstractKeyboardAction second = new EastAction();
        assertTrue(queue.offer(second));
        assertSame(second, queue.poll());
    }

    @Test
    void queueInterfaceSupportsRemoveByObject()
    {
        CommandQueue commands = new CommandQueue();
        AbstractKeyboardAction first = new NorthAction();
        AbstractKeyboardAction second = new EastAction();
        commands.addEntry(first);
        commands.addEntry(second);
        Queue<AbstractKeyboardAction> queue = commands;
        assertTrue(queue.remove(first));
        assertSame(second, queue.poll());
        assertFalse(queue.remove(first));
    }

    @Test
    void bulkOperationsPreserveFifoAndCanRemoveEntries()
    {
        Queue<AbstractKeyboardAction> queue = new CommandQueue();
        var first = new NorthAction();
        var second = new EastAction();
        assertTrue(queue.addAll(List.of(first, second)));
        assertTrue(queue.containsAll(List.of(first, second)));
        assertTrue(queue.removeAll(List.of(first)));
        assertSame(second, queue.poll());
        assertTrue(queue.isEmpty());
    }

    @Test
    void nullActionsAreRejected()
    {
        CommandQueue queue = new CommandQueue();
        assertThrows(NullPointerException.class, () -> queue.add(null));
        assertThrows(NullPointerException.class, () -> queue.offer(null));
        assertThrows(NullPointerException.class, () -> queue.addEntry(null));
        assertTrue(queue.isEmpty());
    }

    @Test
    @SuppressWarnings("rawtypes")
    void incompatibleEntriesAreRejectedWithoutChangingQueue()
    {
        Queue queue = new CommandQueue();
        AbstractKeyboardAction action = new EastAction();
        assertTrue(queue.add(action));
        assertThrows(ClassCastException.class, () -> queue.add("not an action"));
        assertThrows(ClassCastException.class, () -> queue.offer("not an action"));
        assertThrows(ClassCastException.class, () -> queue.addAll(List.of(new NorthAction(), "not an action")));
        assertSame(action, queue.poll());
        assertTrue(queue.isEmpty());
    }
}
