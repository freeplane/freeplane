package org.freeplane.features.map.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;

import org.freeplane.features.map.MapFake;
import org.junit.Test;

public class NodeRemovalTest {
    private final MapFake map = new MapFake();
    private final List<String> questions = new ArrayList<>();

    @Test
    public void asksOnlyOnceWhenGeneralConfirmationIsOn() {
        assertThat(isConfirmed(NodeRemoval.DELETE, warning(true), JOptionPane.OK_OPTION)).isTrue();

        assertThat(questions).containsExactly("warning");
    }

    @Test
    public void usesGeneralConfirmationWhenNoWarningIsRequired() {
        assertThat(isConfirmed(NodeRemoval.DELETE, warning(false), JOptionPane.OK_OPTION)).isTrue();
        assertThat(isConfirmed(NodeRemoval.CUT, warning(false), JOptionPane.CANCEL_OPTION)).isFalse();

        assertThat(questions).containsExactly(
            "really_remove_node delete_nodes_without_question",
            "really_cut_node cut_nodes_without_question");
    }

    @Test
    public void isNotConfirmedWhenQuestionIsClosed() {
        assertThat(isConfirmed(NodeRemoval.DELETE, warning(true), JOptionPane.CLOSED_OPTION)).isFalse();
    }

    private boolean isConfirmed(NodeRemoval removal, NodeRemovalWarning warning, int answer) {
        return removal.isConfirmed(warning,
            shownWarning -> {
                questions.add("warning");
                return answer;
            },
            (questionKey, property) -> {
                questions.add(questionKey + " " + property);
                return answer;
            });
    }

    private NodeRemovalWarning warning(boolean isRequired) {
        final int limit = isRequired ? 1 : 2;
        map.addNode("first");
        map.addNode("second");
        return NodeRemovalWarning.of(map.getRoot().getChildren().subList(0, 2), limit);
    }
}
