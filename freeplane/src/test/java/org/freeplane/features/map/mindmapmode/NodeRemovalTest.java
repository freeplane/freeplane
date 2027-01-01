package org.freeplane.features.map.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.AWTKeyStroke;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JOptionPane;

import org.freeplane.features.filter.condition.ASelectableCondition;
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

    @Test
    public void asksOnceWhenLimitAndProtectionFilterApply() {
        final ASelectableCondition condition = mock(ASelectableCondition.class);
        when(condition.checkNode(any())).thenReturn(true);
        map.addNode("first");
        map.addNode("second");
        final NodeRemovalWarning warning = new NodeRemovalWarning(map.getRoot().getChildren(), 1, "Birthdays",
            Collections.singletonMap("Birthdays", condition));

        isConfirmed(NodeRemoval.DELETE, warning, JOptionPane.OK_OPTION);

        assertThat(questions).containsExactly("warning");
        assertThat(warningText(warning)).isEqualTo(
            "confirm_node_deletion 2\nremoval_matches_protection_filter Birthdays");
    }

    @Test
    public void namesMissingProtectionFilter() {
        map.addNode("first");
        final NodeRemovalWarning warning = new NodeRemovalWarning(map.getRoot().getChildren(), 0, "Birthdays",
            Collections.emptyMap());

        assertThat(warningText(warning)).isEqualTo("confirm_node_deletion 1\nprotection_filter_not_found Birthdays");
    }

    @Test
    public void preselectsRemoval() {
        assertThat(NodeRemoval.createQuestion("question", "ok", "cancel").getInitialValue()).isEqualTo("ok");
    }

    @Test
    public void movesBetweenAnswersWithArrowKeys() {
        final JOptionPane question = NodeRemoval.createQuestion("question", "ok", "cancel");

        assertThat(question.getFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS))
            .contains(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_RIGHT, 0), AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_TAB, 0));
        assertThat(question.getFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS))
            .contains(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_LEFT, 0));
    }

    private String warningText(NodeRemovalWarning warning) {
        return NodeRemoval.DELETE.warningText(warning, (key, argument) -> key + " " + argument);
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
        return new NodeRemovalWarning(map.getRoot().getChildren().subList(0, 2), limit, "", Collections.emptyMap());
    }
}
