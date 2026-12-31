package org.freeplane.core.undo;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.junit.Test;
import org.mockito.InOrder;

public class CompoundActorTest {
    @Test
    public void nestedEditsKeepTheirReplayOrder() {
        SelectionActor selection = mock(SelectionActor.class);
        IActor first = mock(IActor.class);
        IActor second = mock(IActor.class);
        IActor third = mock(IActor.class);
        CompoundActor nested = new CompoundActor();
        nested.add(first);
        nested.add(second);
        CompoundActor uut = new CompoundActor();
        uut.add(selection);
        uut.add(nested);
        uut.add(third);

        uut.undo();
        uut.act();

        InOrder replay = inOrder(selection, first, second, third);
        replay.verify(selection).prepareViewForSelection();
        replay.verify(third).undo();
        replay.verify(second).undo();
        replay.verify(first).undo();
        replay.verify(selection).undo();
        replay.verify(selection).act();
        replay.verify(first).act();
        replay.verify(second).act();
        replay.verify(third).act();
        verifyNoMoreInteractions(selection, first, second, third);
    }
}
