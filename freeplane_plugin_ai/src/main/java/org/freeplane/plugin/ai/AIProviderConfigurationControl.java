package org.freeplane.plugin.ai;

import static org.freeplane.plugin.ai.model.AIProviderConfiguration.IDS;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.TextNode;
import com.jgoodies.forms.builder.DefaultFormBuilder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.datatransfer.StringSelection;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.swing.Box;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.components.IMultiPropertyControl;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.resources.components.PropertyAdapter;
import org.freeplane.core.resources.components.PropertyBean;
import org.freeplane.core.resources.components.PropertyPane;
import org.freeplane.core.resources.components.SecretProperty;
import org.freeplane.core.resources.components.SeparatorProperty;
import org.freeplane.core.resources.components.StringProperty;
import org.freeplane.core.resources.components.TextBoxProperty;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.clipboard.MapClipboardController;
import org.freeplane.features.mode.Controller;
import org.freeplane.plugin.ai.model.AICapabilitySource;
import org.freeplane.plugin.ai.model.AIChatApiFormat;
import org.freeplane.plugin.ai.model.AIDiscoveryRequest;
import org.freeplane.plugin.ai.model.AIModelCatalogSettings;
import org.freeplane.plugin.ai.model.AIModelDiscoverySettings;
import org.freeplane.plugin.ai.model.AIProvider;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.model.AIProviderJson;
import org.freeplane.plugin.ai.model.AIProviderSettings;

public final class AIProviderConfigurationControl extends PropertyAdapter implements IMultiPropertyControl {
    private static final String NAME = "ai_configure_providers";
    private final JButton configure = new JButton(TextUtils.getText("OptionPanel." + NAME));
    private final AIProviderConfiguration configuration = new AIProviderConfiguration();
    private final Map<String, String> saved = configuration.savedProperties();
    private Map<String, String> pending = new LinkedHashMap<>(saved);

    public static void register(OptionPanelBuilder builder) {
        builder.addCreator("plugins/ai", new IPropertyControlCreator() {
            @Override
            public AIProviderConfigurationControl createControl() {
                return new AIProviderConfigurationControl();
            }

            @Override
            public String getPropertyName() {
                return NAME;
            }
        }, NAME, IndexedTree.AS_CHILD);
        builder.addBooleanProperty("plugins/ai", AIProviderConfiguration.AI_SHOW_PROVIDER_NAME_IN_MODEL_SELECTOR,
            IndexedTree.AS_CHILD);
    }

    public AIProviderConfigurationControl() {
        super(NAME, "OptionPanel.ai_providers", null);
        configure.addActionListener(event -> {
            Editor editor = new Editor();
            if (editor.showDialog())
                pending = editor.values;
        });
    }

    @Override
    public void appendToForm(DefaultFormBuilder builder) {
        appendToForm(builder, configure);
    }

    @Override
    public JComponent getValueComponent() {
        return configure;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        configure.setEnabled(enabled);
    }

    @Override
    public Map<String, String> getProperties() {
        Map<String, String> export = new LinkedHashMap<>(pending);
        for (UUID id : AIProviderConfiguration.ids(pending.get(IDS)))
            export.keySet().removeAll(localKeyProperties(prefix(id)));
        return export;
    }

    private static Set<String> localKeyProperties(String prefix) {
        return Set.of(prefix + "key", prefix + "key_uuid", prefix + "secret_key_uuid");
    }

    @Override
    public Map<String, String> getChangedProperties() {
        Map<String, String> changes = new LinkedHashMap<>(pending);
        changes.entrySet().removeAll(saved.entrySet());
        return changes;
    }

    @Override
    public Set<String> getRemovedProperties() {
        Set<String> removed = new HashSet<>(saved.keySet());
        // A mismatched key is hidden from savedProperties(), but may still be in the secrets file.
        // Never leave it behind when replacing or removing its UUIDs.
        Set<UUID> ids = new HashSet<>(AIProviderConfiguration.ids(saved.get(IDS)));
        ids.addAll(AIProviderConfiguration.ids(pending.get(IDS)));
        for (UUID id : ids) {
            String prefix = prefix(id);
            if (!Objects.equals(saved.get(prefix + "key_uuid"), pending.get(prefix + "key_uuid"))
                    || !Objects.equals(saved.get(prefix + "secret_key_uuid"), pending.get(prefix + "secret_key_uuid")))
                removed.add(prefix + "key");
        }
        removed.removeAll(pending.keySet());
        return removed;
    }

    @Override
    public void loadProperties(Properties properties) {
        if (!properties.containsKey(IDS)) {
            if (AIProviderConfiguration.hasFixedFields(properties))
                JOptionPane.showMessageDialog(configure, TextUtils.getText("ai_provider_old_preferences"));
            return;
        }
        importConfigurations(properties);
    }

    private void importConfigurations(Properties properties) {
        Map<String, String> merged = new LinkedHashMap<>(pending);
        List<UUID> order = new ArrayList<>(AIProviderConfiguration.ids(pending.get(IDS)));
        for (UUID id : AIProviderConfiguration.ids(properties.getProperty(IDS))) {
            String prefix = prefix(id);
            AIProviderSettings previous = AIProviderConfiguration.settings(pending, id);
            Set<String> local = localKeyProperties(prefix);
            merged.keySet().removeIf(property -> property.startsWith(prefix) && !local.contains(property));
            for (String field : AIProviderConfiguration.FIELDS) {
                String property = prefix + field;
                if (!local.contains(property) && properties.containsKey(property))
                    merged.put(property, properties.getProperty(property));
            }
            AIProviderSettings imported;
            try {
                imported = AIProviderConfiguration.settings(merged, id);
                if (imported == null)
                    throw new IllegalArgumentException("provider");
                imported.getDiscovery().validate();
            }
            catch (IllegalArgumentException ex) {
                showError(configure, id.toString(), ex.getMessage());
                return;
            }
            if (previous == null) {
                // An interrupted deletion may have left a key for this UUID in secrets.properties.
                if (!ResourceController.getResourceController().getProperty(prefix + "key", "").isEmpty())
                    setKey(merged, id, "");
            }
            else if (!previous.getApiKey().isEmpty() && !previous.sameService(imported))
                setKey(merged, id, "");
            if (!order.contains(id))
                order.add(id);
        }
        order.forEach(configuration::register);
        merged.put(IDS, join(order));
        pending = merged;
    }

    private static void showError(Component owner, String label, String problem) {
        String field = problem.split(":", 2)[0];
        String detail = TextUtils.getOptionalText("OptionPanel.ai_provider_" + field, field)
            + problem.substring(field.length());
        JOptionPane.showMessageDialog(owner, TextUtils.format("ai_provider_invalid_setting", label, detail),
            TextUtils.getText("error"), JOptionPane.ERROR_MESSAGE);
    }

    private static void setKey(Map<String, String> values, UUID id, String key) {
        String prefix = prefix(id);
        String property = prefix + "key";
        if (key.isEmpty())
            values.remove(property);
        else
            values.put(property, key);
        String keyUuid = UUID.randomUUID().toString();
        values.put(prefix + "key_uuid", keyUuid);
        values.put(prefix + "secret_key_uuid", keyUuid);
    }

    private static String join(List<UUID> ids) {
        return ids.stream().map(UUID::toString).collect(Collectors.joining(","));
    }

    private final class Editor {
        private final Map<String, String> values = new LinkedHashMap<>(pending);
        private final DefaultListModel<UUID> order = new DefaultListModel<>();
        private final JList<UUID> list = new JList<>(order);
        private final JPanel fields = new JPanel(new BorderLayout());
        private final int gap = Math.round(8 * UITools.FONT_SCALE_FACTOR);
        private final JPanel panel = new JPanel(new BorderLayout(gap, gap));
        private Map<UUID, String> labels;
        private final Map<UUID, Map<String, CatalogRows>> drafts = new LinkedHashMap<>();
        private final Map<String, JComponent> controls = new LinkedHashMap<>();
        private UUID shown;
        private boolean updating;
        private boolean accepted;
        private Runnable addressEdit;
        private JTextComponent keyField;
        private JButton keyReset;

        Editor() {
            order.addAll(AIProviderConfiguration.ids(values.get(IDS)));
            refreshLabels();
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.setCellRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> source, Object id, int index,
                                                               boolean selected, boolean focus) {
                    return super.getListCellRendererComponent(source, labels.get(id), index, selected, focus);
                }
            });
            list.addListSelectionListener(event -> {
                if (!event.getValueIsAdjusting())
                    showSelection();
            });
            JButton selectProvider = new JButton(TextUtils.getText("ai_select_provider") + " \u25be");
            selectProvider.addActionListener(event -> {
                finishAddressEdit();
                providerMenu().show(selectProvider, 0, selectProvider.getHeight());
            });
            JPanel left = new JPanel(new BorderLayout(gap, gap));
            left.add(selectProvider, BorderLayout.NORTH);
            left.add(new JScrollPane(list), BorderLayout.CENTER);
            left.setPreferredSize(new Dimension(25 * gap, 40 * gap));
            panel.add(left, BorderLayout.WEST);
            fields.setPreferredSize(new Dimension(86 * gap, 78 * gap));
            panel.add(fields, BorderLayout.CENTER);
            if (!order.isEmpty())
                list.setSelectedIndex(0);
        }

        private boolean showDialog() {
            JOptionPane options = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION) {
                @Override public void setValue(Object value) {
                    if (Integer.valueOf(OK_OPTION).equals(value)) {
                        if (!acceptEdits())
                            return;
                        accepted = true;
                    }
                    super.setValue(value);
                }
            };
            showModal(options.createDialog(configure, TextUtils.getText("ai_configure_providers")));
            return accepted;
        }

        private void showModal(JDialog dialog) {
            try {
                Dimension screen = UITools.getAvailableScreenBounds(configure).getSize();
                dialog.setResizable(true);
                dialog.setSize(Math.min(screen.width, dialog.getWidth()), Math.min(screen.height, dialog.getHeight()));
                dialog.setLocationRelativeTo(dialog.getOwner());
                dialog.setVisible(true);
            }
            finally {
                dialog.dispose();
            }
        }

        private boolean acceptEdits() {
            finishAddressEdit();
            finishTables();
            Map<String, String> proposed = new LinkedHashMap<>(values);
            for (UUID id : java.util.Collections.list(order.elements())) {
                try {
                    for (CatalogRows rows : drafts.getOrDefault(id, Map.of()).values())
                        rows.store(proposed, id);
                    AIProviderConfiguration.settings(proposed, id).getDiscovery().validate();
                }
                catch (IllegalArgumentException ex) {
                    list.setSelectedValue(id, true);
                    String field = ex.getMessage().split(":", 2)[0];
                    JComponent target = controls.get(field);
                    if (target != null) {
                        fields.validate();
                        target.scrollRectToVisible(new java.awt.Rectangle(target.getSize()));
                        target.requestFocusInWindow();
                    }
                    showError(panel, labels.get(id), ex.getMessage());
                    return false;
                }
            }
            values.putAll(proposed);
            return true;
        }

        private void finishTables() {
            if (shown != null)
                drafts.getOrDefault(shown, Map.of()).values().forEach(CatalogRows::finish);
        }

        private void refreshLabels() {
            labels = AIProviderConfiguration.labels(AIProviderConfiguration.configurations(values));
            list.repaint();
        }

        private JPopupMenu providerMenu() {
            JPopupMenu menu = new JPopupMenu();
            JMenu compatible = new JMenu(AIChatApiFormat.OPENAI.toString());
            menu.add(compatible);
            List<AIProviderSettings> accounts = AIProviderConfiguration.configurations(values);
            for (AIProvider provider : AIProvider.values()) {
                JPopupMenu parent = provider.getDefaultChatApiFormat() == AIChatApiFormat.OPENAI
                    ? compatible.getPopupMenu() : menu;
                List<AIProviderSettings> matches = accounts.stream().filter(c -> c.getProvider() == provider).toList();
                if (matches.isEmpty()) {
                    parent.add(provider.getDisplayName()).addActionListener(event -> add(provider));
                    continue;
                }
                JMenu choices = new JMenu(provider.getDisplayName());
                for (AIProviderSettings account : matches) {
                    UUID id = account.getConfigurationId();
                    JMenuItem item = choices.add(labels.get(id));
                    item.addActionListener(event -> list.setSelectedValue(id, true));
                }
                choices.addSeparator();
                choices.add(TextUtils.getText("ai_add_another")).addActionListener(event -> add(provider));
                parent.add(choices);
            }
            menu.addSeparator();
            menu.add(TextUtils.getText("ai_paste_json")).addActionListener(event -> paste(null));
            return menu;
        }

        private void paste(UUID target) {
            finishAddressEdit();
            finishTables();
            JTextArea input = new JTextArea(16, 64);
            Object[] message = { TextUtils.getText("ai_paste_json_instruction"), new JScrollPane(input) };
            JOptionPane options = new JOptionPane(message, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION) {
                @Override public void setValue(Object value) {
                    if (Integer.valueOf(OK_OPTION).equals(value) && !applyPaste(target, input))
                        return;
                    super.setValue(value);
                }
            };
            String title = TextUtils.getText(target == null ? "ai_paste_json" : "ai_update_from_json");
            JDialog dialog = options.createDialog(panel, title);
            SwingUtilities.invokeLater(input::requestFocusInWindow);
            showModal(dialog);
        }

        private boolean applyPaste(UUID target, JTextArea input) {
            AIProviderJson json;
            try {
                json = AIProviderJson.parse(input.getText());
            }
            catch (JsonParseException ex) {
                int line = Math.max(1, ex.getLocation().getLineNr());
                int column = Math.max(1, ex.getLocation().getColumnNr());
                String message = TextUtils.format("ai_paste_json_error", line, column, ex.getOriginalMessage());
                JOptionPane.showMessageDialog(input, message, TextUtils.getText("error"), JOptionPane.ERROR_MESSAGE);
                var lines = input.getDocument().getDefaultRootElement();
                var affected = lines.getElement(Math.min(line, lines.getElementCount()) - 1);
                input.requestFocusInWindow();
                input.select(affected.getStartOffset(), Math.min(affected.getEndOffset(), input.getText().length()));
                return false;
            }
            catch (IllegalArgumentException ex) {
                String message = TextUtils.format("ai_provider_invalid_setting", "JSON", ex.getMessage());
                JOptionPane.showMessageDialog(input, message, TextUtils.getText("error"), JOptionPane.ERROR_MESSAGE);
                input.requestFocusInWindow();
                return false;
            }
            if (target == null) {
                UUID id = UUID.randomUUID();
                configuration.register(id);
                values.putAll(json.create(id));
                append(id);
            }
            else
                update(target, json, input);
            return true;
        }

        private void update(UUID id, AIProviderJson json, Component owner) {
            Map<String, String> proposed = json.update(id, values);
            String prefix = prefix(id);
            String address = prefix + "service_address";
            AIProviderSettings previous = account(id);
            if (requiresKeyDeletion(previous, proposed.get(address))) {
                if (confirmKeyDeletion(owner, previous.getServiceAddress(), proposed.get(address)))
                    setKey(proposed, id, "");
                else if (values.containsKey(address))
                    proposed.put(address, values.get(address));
                else
                    proposed.remove(address);
            }
            drafts.remove(id);
            values.keySet().removeIf(property -> property.startsWith(prefix));
            values.putAll(proposed);
            refreshLabels();
            showSelection();
        }

        private void add(AIProvider provider) {
            UUID id = UUID.randomUUID();
            configuration.register(id);
            String name = provider.getDisplayName();
            int number = 2;
            Set<String> used = new HashSet<>(labels.values());
            AIProviderConfiguration.configurations(values).forEach(account -> used.add(account.getDisplayName()));
            while (used.contains(name))
                name = provider.getDisplayName() + " " + number++;
            values.put(prefix(id) + "provider", provider.getProviderName());
            values.put(prefix(id) + "name", name);
            values.put(prefix(id) + "api_key_required", "true");
            append(id);
        }

        private void append(UUID id) {
            order.addElement(id);
            updateOrder();
            list.setSelectedValue(id, true);
        }

        private void updateOrder() {
            values.put(IDS, join(java.util.Collections.list(order.elements())));
            refreshLabels();
        }

        private void delete(UUID id) {
            finishAddressEdit();
            int answer = JOptionPane.showConfirmDialog(panel,
                TextUtils.format("ai_delete_provider_confirmation", labels.get(id)),
                TextUtils.getText("delete"), JOptionPane.YES_NO_OPTION);
            if (answer != JOptionPane.YES_OPTION)
                return;
            int index = list.getSelectedIndex();
            list.clearSelection();
            values.keySet().removeIf(key -> key.startsWith(prefix(id)));
            drafts.remove(id);
            order.remove(index);
            updateOrder();
            if (!order.isEmpty())
                list.setSelectedIndex(Math.min(index, order.size() - 1));
        }

        private AIProviderSettings account(UUID id) {
            return AIProviderConfiguration.settings(values, id);
        }

        private void showSelection() {
            finishAddressEdit();
            finishTables();
            controls.clear();
            fields.removeAll();
            shown = list.getSelectedValue();
            if (shown != null)
                showAccount(shown);
            fields.revalidate();
            fields.repaint();
        }

        private void showAccount(UUID id) {
            AIProviderSettings account = account(id);
            AIProvider provider = account.getProvider();
            AIModelDiscoverySettings settings = account.getDiscovery();
            JPanel header = new JPanel(new BorderLayout());
            String title = TextUtils.format("ai_provider_format", provider.getDisplayName(), account.getChatApiFormat());
            header.add(new JLabel(title), BorderLayout.NORTH);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            JButton update = new JButton(TextUtils.getText("ai_update_from_json"));
            update.addActionListener(event -> paste(id));
            actions.add(update);
            JButton copy = new JButton(TextUtils.getText("ai_copy_uuid"));
            copy.addActionListener(event -> {
                finishAddressEdit();
                Controller.getCurrentModeController().getExtension(MapClipboardController.class)
                    .setClipboardContents(new StringSelection(id.toString()));
            });
            JButton delete = new JButton(TextUtils.getText("delete"));
            delete.addActionListener(event -> delete(id));
            actions.add(copy);
            actions.add(delete);
            header.add(actions, BorderLayout.EAST);
            fields.add(header, BorderLayout.NORTH);

            PropertyPane form = new PropertyPane();
            for (String name : List.of("name", "service_address", "key"))
                addField(form, account, name);
            addKeyRequirement(form, account);
            addField(form, account, "models");
            form.addProperty(new SeparatorProperty("ai_model_discovery", "ai_model_discovery"));
            addField(form, account, "models_address");
            addCatalog(form, id, "discovery", settings.discovery());
            addSource(form, id, settings.capabilitySource());
            if (settings.capabilitySource().usesCatalog() || drafts.getOrDefault(id, Map.of()).entrySet().stream()
                    .anyMatch(entry -> entry.getKey().startsWith("supplementary_") && entry.getValue().edited)) {
                addField(form, account, "supplementary_url");
                addCatalog(form, id, "supplementary", settings.supplementaryMetadata());
                addField(form, account, "model_id_prefix");
            }
            JScrollPane scroll = new JScrollPane(form);
            UITools.setScrollbarIncrement(scroll);
            fields.add(scroll, BorderLayout.CENTER);
        }

        private void addControl(PropertyPane form, String field, JComponent control, JButton reset) {
            control.setName(field);
            controls.put(field, control);
            form.addProperty(new PropertyAdapter("ai_provider_" + field) {
                @Override public JComponent getValueComponent() {
                    return control;
                }

                @Override public void appendToForm(DefaultFormBuilder builder) {
                    if (control instanceof JCheckBox)
                        builder.append("", withReset(reset, control));
                    else
                        appendToForm(builder, withReset(reset, control));
                }
            });
        }

        private JButton resetButton(String field, boolean enabled) {
            JButton reset = new JButton("\u21ba");
            reset.setName("reset_" + field);
            reset.setToolTipText(TextUtils.getText("reset_to_default"));
            reset.setEnabled(enabled);
            return reset;
        }

        private void addKeyRequirement(PropertyPane form, AIProviderSettings account) {
            final String field = "api_key_required";
            String property = prefix(account.getConfigurationId()) + field;
            JCheckBox box = new JCheckBox(TextUtils.getText("OptionPanel.ai_provider_" + field), account.isApiKeyRequired());
            JButton reset = resetButton(field, !box.isSelected());
            box.addItemListener(event -> {
                values.put(property, Boolean.toString(box.isSelected()));
                reset.setEnabled(!box.isSelected());
            });
            reset.addActionListener(event -> box.setSelected(true));
            addControl(form, field, box, reset);
        }

        private void addSource(PropertyPane form, UUID id, AICapabilitySource source) {
            String field = "capability_source";
            String property = prefix(id) + field;
            JComboBox<AICapabilitySource> choices = new JComboBox<>(AICapabilitySource.values());
            choices.setSelectedItem(source);
            choices.setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                          boolean selected, boolean focus) {
                    String label = TextUtils.getText("ai_capability_" + ((AICapabilitySource) value).value());
                    return super.getListCellRendererComponent(list, label, index, selected, focus);
                }
            });
            choices.addActionListener(event -> {
                values.put(property, ((AICapabilitySource) choices.getSelectedItem()).value());
                showSelection();
            });
            JButton reset = resetButton(field, values.containsKey(property));
            reset.addActionListener(event -> {
                values.remove(property);
                showSelection();
            });
            addControl(form, field, choices, reset);
        }

        private String fieldValue(AIProviderSettings account, String field) {
            return switch (field) {
                case "service_address" -> account.getServiceAddress();
                case "models_address" -> account.getModelsAddress();
                case "model_id_prefix" -> account.getDiscovery().modelIdPrefix();
                case "supplementary_url" -> account.getDiscovery().supplementaryMetadata().url();
                default -> values.getOrDefault(prefix(account.getConfigurationId()) + field, "");
            };
        }

        private boolean overridden(UUID id, String field) {
            if ("models_address".equals(field))
                return !values.getOrDefault(prefix(id) + field, "").isBlank()
                    || Boolean.parseBoolean(values.get(prefix(id) + "discovery_disabled"));
            return values.containsKey(prefix(id) + field);
        }

        private void refreshDiscoveryUrl(UUID id) {
            if (!overridden(id, "models_address")) {
                updating = true;
                try {
                    ((JTextComponent) controls.get("models_address")).setText(account(id).getModelsAddress());
                }
                finally {
                    updating = false;
                }
            }
        }

        private void addCatalog(PropertyPane form, UUID id, String prefix, AIModelCatalogSettings catalog) {
            addRows(form, id, prefix + "_match", catalog);
            addRows(form, id, prefix + "_headers", catalog);
        }

        private void addRows(PropertyPane form, UUID id, String field, AIModelCatalogSettings catalog) {
            Map<String, CatalogRows> tables = drafts.computeIfAbsent(id, ignored -> new LinkedHashMap<>());
            CatalogRows rows = tables.get(field);
            if (rows == null || !rows.edited) {
                rows = new CatalogRows(field, catalog);
                tables.put(field, rows);
            }
            JButton reset = resetButton(field, rows.edited || overridden(id, field));
            reset.addActionListener(event -> {
                values.remove(prefix(id) + field);
                tables.remove(field);
                showSelection();
            });
            rows.reset = reset;
            addControl(form, field, rows.panel, reset);
        }

        private enum Comparison {
            STRING(false, false), BOOLEAN(false, true), CONTAINS_STRING(true, false), CONTAINS_BOOLEAN(true, true);

            final boolean contains;
            final boolean bool;

            Comparison(boolean contains, boolean bool) {
                this.contains = contains;
                this.bool = bool;
            }

            @Override public String toString() {
                return TextUtils.getText("ai_match_" + name().toLowerCase(java.util.Locale.ROOT));
            }
        }

        private final class CatalogRows {
            final String field;
            final boolean filter;
            final DefaultTableModel model;
            final JTable table;
            final JPanel panel = new JPanel(new BorderLayout());
            JButton reset;
            boolean edited;

            CatalogRows(String field, AIModelCatalogSettings catalog) {
                this.field = field;
                filter = field.endsWith("_match");
                String[] columns = filter ? new String[] { "field", "comparison", "value" }
                                          : new String[] { "header", "value" };
                for (int i = 0; i < columns.length; i++)
                    columns[i] = TextUtils.getText("ai_match_" + columns[i]);
                model = new DefaultTableModel(columns, 0);
                if (filter)
                    catalog.match().fields().forEachRemaining(entry -> addCondition(entry.getKey(), entry.getValue()));
                else
                    catalog.headers().forEach((key, value) -> model.addRow(new Object[] {key, value}));
                table = new JTable(model);
                table.setName(field);
                table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
                table.getTableHeader().setReorderingAllowed(false);
                table.putClientProperty("terminateEditOnFocusLost", true);
                JComboBox<Comparison> comparisons = new JComboBox<>(Comparison.values());
                table.setRowHeight(Math.max(table.getRowHeight(), comparisons.getPreferredSize().height));
                if (filter) {
                    var columnsModel = table.getColumnModel();
                    columnsModel.getColumn(0).setPreferredWidth(28 * gap);
                    columnsModel.getColumn(1).setPreferredWidth(comparisons.getPreferredSize().width);
                    columnsModel.getColumn(1).setCellEditor(new DefaultCellEditor(comparisons));
                    columnsModel.getColumn(2).setPreferredWidth(16 * gap);
                }
                table.setPreferredScrollableViewportSize(new Dimension(48 * gap, 2 * table.getRowHeight()));
                panel.add(new JScrollPane(table), BorderLayout.CENTER);
                JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
                JButton add = new JButton(TextUtils.getText("add"));
                JButton remove = new JButton(TextUtils.getText("delete"));
                remove.setEnabled(false);
                table.getSelectionModel().addListSelectionListener(event -> remove.setEnabled(table.getSelectedRow() >= 0));
                add.addActionListener(event -> {
                    finish();
                    model.addRow(filter ? new Object[] {"", Comparison.STRING, ""} : new Object[] {"", ""});
                    int row = model.getRowCount() - 1;
                    table.changeSelection(row, 0, false, false);
                    table.editCellAt(row, 0);
                    table.getEditorComponent().requestFocusInWindow();
                });
                remove.addActionListener(event -> {
                    finish();
                    if (table.getSelectedRow() >= 0)
                        model.removeRow(table.getSelectedRow());
                });
                actions.add(add);
                actions.add(remove);
                panel.add(actions, BorderLayout.SOUTH);
                model.addTableModelListener(event -> {
                    edited = true;
                    reset.setEnabled(true);
                });
            }

            private void addCondition(String path, JsonNode expected) {
                boolean contains = expected.has("contains");
                JsonNode operand = contains ? expected.get("contains") : expected;
                Comparison comparison = contains
                    ? (operand.isBoolean() ? Comparison.CONTAINS_BOOLEAN : Comparison.CONTAINS_STRING)
                    : (operand.isBoolean() ? Comparison.BOOLEAN : Comparison.STRING);
                model.addRow(new Object[] {path, comparison, operand.asText()});
            }

            void finish() {
                if (table.isEditing())
                    table.getCellEditor().stopCellEditing();
            }

            void store(Map<String, String> proposed, UUID id) {
                if (!edited)
                    return;
                var object = JsonNodeFactory.instance.objectNode();
                for (int row = 0; row < model.getRowCount(); row++) {
                    String name = (String) model.getValueAt(row, 0);
                    String text = (String) model.getValueAt(row, model.getColumnCount() - 1);
                    Comparison type = filter ? (Comparison) model.getValueAt(row, 1) : Comparison.STRING;
                    if (object.has(name) || type.bool && !"true".equals(text) && !"false".equals(text))
                        throw new IllegalArgumentException(field + ": " + name);
                    JsonNode value = type.bool ? BooleanNode.valueOf(Boolean.parseBoolean(text)) : TextNode.valueOf(text);
                    if (type.contains)
                        object.putObject(name).set("contains", value);
                    else
                        object.set(name, value);
                }
                proposed.put(prefix(id) + field, object.toString());
            }
        }

        private void addField(PropertyPane form, AIProviderSettings account, String field) {
            UUID id = account.getConfigurationId();
            String name = "ai_provider_" + field;
            String property = prefix(id) + field;
            JButton reset = resetButton(field, overridden(id, field));
            PropertyBean bean = switch (field) {
                case "key" -> new SecretProperty(name) {
                    @Override protected JComponent decorateValueComponent(JComponent editor) {
                        return withReset(reset, editor);
                    }
                };
                case "models" -> new TextBoxProperty(name, 5) {
                    @Override protected JComponent decorateValueComponent(JComponent editor) {
                        return withReset(reset, editor);
                    }
                };
                default -> new StringProperty(name) {
                    @Override protected JComponent decorateValueComponent(JComponent editor) {
                        return withReset(reset, editor);
                    }
                };
            };
            bean.setValue(fieldValue(account, field));
            JTextComponent text = (JTextComponent) bean.getValueComponent();
            controls.put(field, text);
            text.setName(field);
            boolean address = field.equals("service_address");
            if (address) {
                text.addFocusListener(new FocusAdapter() {
                    @Override public void focusLost(FocusEvent event) {
                        Component next = event.getOppositeComponent();
                        // OK is handled by the option pane. Cancel and close must never prompt.
                        if (next != null && next != reset && SwingUtilities.isDescendingFrom(next, panel))
                            finishAddressEdit();
                    }
                });
            }
            if (field.equals("key")) {
                keyField = text;
                keyReset = reset;
                text.addFocusListener(new FocusAdapter() {
                    @Override public void focusGained(FocusEvent event) {
                        finishAddressEdit();
                    }
                });
            }
            text.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent event) { changed(); }
                @Override public void removeUpdate(DocumentEvent event) { changed(); }
                @Override public void changedUpdate(DocumentEvent event) { changed(); }

                private void changed() {
                    if (updating)
                        return;
                    if (address)
                        addressEdit = () -> changeAddress(id, text, reset, text.getText().strip());
                    else if (field.equals("key"))
                        setKey(values, id, bean.getValue());
                    else if (field.equals("models_address")) {
                        if (bean.getValue().isBlank()) {
                            values.remove(property);
                            values.put(prefix(id) + "discovery_disabled", "true");
                        }
                        else {
                            values.put(property, bean.getValue().strip());
                            values.remove(prefix(id) + "discovery_disabled");
                        }
                    }
                    else
                        values.put(property, bean.getValue());
                    reset.setEnabled(true);
                    if (field.equals("name"))
                        refreshLabels();
                }
            });
            reset.addActionListener(event -> {
                if (address) {
                    changeAddress(id, text, reset, null);
                    return;
                }
                finishAddressEdit();
                if (field.equals("key"))
                    bean.setValue("");
                else {
                    values.remove(property);
                    if (field.equals("models_address"))
                        values.remove(prefix(id) + "discovery_disabled");
                    updating = true;
                    try {
                        bean.setValue(fieldValue(account(id), field));
                    }
                    finally {
                        updating = false;
                    }
                    if (field.equals("name"))
                        refreshLabels();
                }
                reset.setEnabled(false);
            });
            form.addProperty(bean);
        }

        private void finishAddressEdit() {
            if (addressEdit != null)
                addressEdit.run();
        }

        private boolean requiresKeyDeletion(AIProviderSettings account, String proposed) {
            String previous = account.getServiceAddress();
            return !account.getApiKey().isEmpty() && !previous.equals(proposed)
                && !AIDiscoveryRequest.sameOrigin(previous, proposed);
        }

        private boolean confirmKeyDeletion(Component owner, String previous, String proposed) {
            Object[] message = {
                TextUtils.format("ai_provider_previous_origin", originLabel(previous)),
                TextUtils.format("ai_provider_proposed_origin", originLabel(proposed)),
                TextUtils.getText("ai_delete_provider_key_confirmation")
            };
            return JOptionPane.showConfirmDialog(owner, message, TextUtils.getText("ai_configure_providers"),
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
        }

        private void changeAddress(UUID id, JTextComponent text, JButton reset, String override) {
            addressEdit = null;
            AIProviderSettings account = AIProviderConfiguration.settings(values, id);
            String property = prefix(id) + "service_address";
            String previous = account.getServiceAddress();
            String proposed = override == null ? account.getProvider().getDefaultAddress() : override;
            boolean accept = true;
            if (requiresKeyDeletion(account, proposed)) {
                accept = confirmKeyDeletion(panel, previous, proposed);
                if (accept) {
                    keyField.setText("");
                    keyReset.setEnabled(false);
                }
            }
            if (accept) {
                if (override == null)
                    values.remove(property);
                else
                    values.put(property, override);
            }
            String address = accept ? proposed : previous;
            if (!text.getText().equals(address))
                text.setText(address);
            addressEdit = null;
            reset.setEnabled(values.containsKey(property));
            refreshDiscoveryUrl(id);
        }

        private String originLabel(String address) {
            if (address.isEmpty())
                return TextUtils.getText("ai_provider_empty_address");
            String origin = AIDiscoveryRequest.origin(address);
            return origin.isEmpty() ? TextUtils.getText("ai_provider_unknown_origin") : origin;
        }

        private Box withReset(JButton reset, JComponent editor) {
            Box row = Box.createHorizontalBox();
            row.add(reset);
            row.add(editor);
            return row;
        }
    }
}
