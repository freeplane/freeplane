package org.freeplane.features.map.mindmapmode;

import java.awt.AWTKeyStroke;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.ToIntBiFunction;
import java.util.function.ToIntFunction;

import javax.swing.JDialog;
import javax.swing.JOptionPane;

import org.freeplane.core.ui.components.OptionalDontShowMeAgainDialog;
import org.freeplane.core.ui.components.OptionalDontShowMeAgainDialog.MessageType;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.mindmapmode.clipboard.MMapClipboardController;
import org.freeplane.features.mode.mindmapmode.MModeController;

public enum NodeRemoval {
    DELETE("confirm_node_deletion", "really_remove_node", MModeController.RESOURCES_DELETE_NODES_WITHOUT_QUESTION),
    CUT("confirm_node_cut", "really_cut_node", MMapClipboardController.RESOURCES_CUT_NODES_WITHOUT_QUESTION);

    private final String warningKey;
    private final String generalQuestionKey;
    private final String withoutQuestionProperty;

    NodeRemoval(String warningKey, String generalQuestionKey, String withoutQuestionProperty) {
        this.warningKey = warningKey;
        this.generalQuestionKey = generalQuestionKey;
        this.withoutQuestionProperty = withoutQuestionProperty;
    }

    public boolean isConfirmed(Collection<NodeModel> branches) {
        return isConfirmed(NodeRemovalWarning.of(branches), this::showWarning, NodeRemoval::showGeneralQuestion);
    }

    boolean isConfirmed(NodeRemovalWarning warning, ToIntFunction<NodeRemovalWarning> warningDialog,
            ToIntBiFunction<String, String> generalDialog) {
        final int answer = warning.isRequired()
                ? warningDialog.applyAsInt(warning)
                : generalDialog.applyAsInt(generalQuestionKey, withoutQuestionProperty);
        return answer == JOptionPane.OK_OPTION;
    }

    private int showWarning(NodeRemovalWarning warning) {
        if (GraphicsEnvironment.isHeadless()) {
            return JOptionPane.CANCEL_OPTION;
        }
        final String ok = TextUtils.getText("ok");
        final JOptionPane question = createQuestion(warningText(warning, TextUtils::format), ok,
            TextUtils.getText("cancel"));
        final JDialog dialog = question.createDialog(UITools.getCurrentFrame(),
            TextUtils.getText(OptionalDontShowMeAgainDialog.CONFIRMATION));
        dialog.setVisible(true);
        dialog.dispose();
        return ok.equals(question.getValue()) ? JOptionPane.OK_OPTION : JOptionPane.CANCEL_OPTION;
    }

    static JOptionPane createQuestion(String text, String ok, String cancel) {
        final JOptionPane question = new JOptionPane(text, JOptionPane.QUESTION_MESSAGE,
            JOptionPane.OK_CANCEL_OPTION, null, new Object[] { ok, cancel }, ok);
        addFocusTraversalKey(question, KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, KeyEvent.VK_RIGHT);
        addFocusTraversalKey(question, KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, KeyEvent.VK_LEFT);
        return question;
    }

    private static void addFocusTraversalKey(JOptionPane question, int traversal, int keyCode) {
        final Set<AWTKeyStroke> keys = new HashSet<>(question.getFocusTraversalKeys(traversal));
        keys.add(AWTKeyStroke.getAWTKeyStroke(keyCode, 0));
        question.setFocusTraversalKeys(traversal, keys);
    }

    String warningText(NodeRemovalWarning warning, BiFunction<String, Object, String> formatter) {
        final String question = formatter.apply(warningKey, warning.getNodeCount());
        if (warning.containsProtectedNode()) {
            return question + "\n"
                    + formatter.apply("removal_matches_protection_filter", warning.getProtectionFilterName());
        }
        if (warning.isProtectionFilterMissing()) {
            return question + "\n"
                    + formatter.apply("protection_filter_not_found", warning.getProtectionFilterName());
        }
        return question;
    }

    private static int showGeneralQuestion(String questionKey, String withoutQuestionProperty) {
        return OptionalDontShowMeAgainDialog.show(questionKey, withoutQuestionProperty,
            MessageType.ONLY_OK_SELECTION_IS_STORED);
    }
}
