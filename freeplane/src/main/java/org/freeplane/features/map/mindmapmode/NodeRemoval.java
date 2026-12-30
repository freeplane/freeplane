package org.freeplane.features.map.mindmapmode;

import java.awt.GraphicsEnvironment;
import java.util.Collection;
import java.util.function.BiFunction;
import java.util.function.ToIntBiFunction;
import java.util.function.ToIntFunction;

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
        final String cancel = TextUtils.getText("cancel");
        return JOptionPane.showOptionDialog(UITools.getCurrentFrame(),
            warningText(warning, TextUtils::format),
            TextUtils.getText(OptionalDontShowMeAgainDialog.CONFIRMATION),
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE, null,
            new Object[] { ok, cancel }, cancel);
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
