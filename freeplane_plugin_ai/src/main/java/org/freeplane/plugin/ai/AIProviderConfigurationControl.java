package org.freeplane.plugin.ai;

import static org.freeplane.plugin.ai.model.AIProviderConfiguration.IDS;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;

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
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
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
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.components.IMultiPropertyControl;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.resources.components.PropertyAdapter;
import org.freeplane.core.resources.components.PropertyBean;
import org.freeplane.core.resources.components.PropertyPane;
import org.freeplane.core.resources.components.SecretProperty;
import org.freeplane.core.resources.components.StringProperty;
import org.freeplane.core.resources.components.TextBoxProperty;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.clipboard.MapClipboardController;
import org.freeplane.features.mode.Controller;
import org.freeplane.plugin.ai.model.AIDiscoveryRequest;
import org.freeplane.plugin.ai.model.AIProvider;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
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
        List<UUID> order = new ArrayList<>(AIProviderConfiguration.ids(pending.get(IDS)));
        for (UUID id : AIProviderConfiguration.ids(properties.getProperty(IDS))) {
            String prefix = prefix(id);
            AIProvider provider = AIProvider.fromProviderName(properties.getProperty(prefix + "provider"));
            if (provider == null)
                continue;
            configuration.register(id);
            AIProviderSettings previous = AIProviderConfiguration.settings(pending, id);
            Set<String> local = localKeyProperties(prefix);
            pending.keySet().removeIf(property -> property.startsWith(prefix) && !local.contains(property));
            pending.put(prefix + "provider", provider.getProviderName());
            for (String field : provider.fields()) {
                String property = prefix + field;
                if (!field.equals("key") && properties.containsKey(property))
                    pending.put(property, properties.getProperty(property));
            }
            if (previous == null) {
                // An interrupted deletion may have left a key for this UUID in secrets.properties.
                if (!ResourceController.getResourceController().getProperty(prefix + "key", "").isEmpty())
                    setKey(pending, id, "");
            }
            else if (!previous.getApiKey().isEmpty() && !previous.sameService(AIProviderConfiguration.settings(pending, id)))
                setKey(pending, id, "");
            if (!order.contains(id))
                order.add(id);
        }
        pending.put(IDS, join(order));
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
            fields.setPreferredSize(new Dimension(72 * gap, 42 * gap));
            panel.add(fields, BorderLayout.CENTER);
            if (!order.isEmpty())
                list.setSelectedIndex(0);
        }

        private boolean showDialog() {
            JOptionPane options = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
            options.addPropertyChangeListener(JOptionPane.VALUE_PROPERTY, event -> {
                if (Integer.valueOf(JOptionPane.OK_OPTION).equals(event.getNewValue())) {
                    finishAddressEdit();
                    accepted = true;
                }
            });
            JDialog dialog = options.createDialog(configure, TextUtils.getText("ai_configure_providers"));
            try {
                dialog.setVisible(true);
                return accepted;
            }
            finally {
                dialog.dispose();
            }
        }

        private void refreshLabels() {
            labels = AIProviderConfiguration.labels(AIProviderConfiguration.configurations(values));
            list.repaint();
        }

        private JPopupMenu providerMenu() {
            JPopupMenu menu = new JPopupMenu();
            List<AIProviderSettings> accounts = AIProviderConfiguration.configurations(values);
            for (AIProvider provider : AIProvider.values()) {
                List<AIProviderSettings> matches = accounts.stream().filter(c -> c.getProvider() == provider).toList();
                if (matches.isEmpty()) {
                    menu.add(provider.getDisplayName()).addActionListener(event -> add(provider));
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
                menu.add(choices);
            }
            return menu;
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
            order.remove(index);
            updateOrder();
            if (!order.isEmpty())
                list.setSelectedIndex(Math.min(index, order.size() - 1));
        }

        private void showSelection() {
            finishAddressEdit();
            fields.removeAll();
            UUID id = list.getSelectedValue();
            if (id != null) {
                AIProvider provider = AIProviderConfiguration.settings(values, id).getProvider();
                JPanel header = new JPanel(new BorderLayout());
                header.add(new JLabel(provider.getDisplayName()), BorderLayout.WEST);
                JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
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
                for (String field : provider.fields())
                    addField(form, id, provider, field);
                fields.add(form, BorderLayout.CENTER);
            }
            fields.revalidate();
            fields.repaint();
        }

        private void addField(PropertyPane form, UUID id, AIProvider provider, String field) {
            String name = "ai_provider_" + field;
            String property = prefix(id) + field;
            String fallback = field.equals("service_address") ? provider.getDefaultAddress() : "";
            JButton reset = new JButton("\u21ba");
            reset.setToolTipText(TextUtils.getText("reset_to_default"));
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
            bean.setValue(values.getOrDefault(property, fallback));
            JTextComponent text = (JTextComponent) bean.getValueComponent();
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
            reset.setEnabled(values.containsKey(property));
            text.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent event) { changed(); }
                @Override public void removeUpdate(DocumentEvent event) { changed(); }
                @Override public void changedUpdate(DocumentEvent event) { changed(); }

                private void changed() {
                    if (address)
                        addressEdit = () -> changeAddress(id, text, reset, text.getText().strip());
                    else if (field.equals("key"))
                        setKey(values, id, bean.getValue());
                    else
                        values.put(property, bean.getValue());
                    reset.setEnabled(values.containsKey(property) || address);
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
                bean.setValue(fallback);
                values.remove(property);
                reset.setEnabled(false);
            });
            form.addProperty(bean);
        }

        private void finishAddressEdit() {
            if (addressEdit != null)
                addressEdit.run();
        }

        private void changeAddress(UUID id, JTextComponent text, JButton reset, String override) {
            addressEdit = null;
            AIProviderSettings account = AIProviderConfiguration.settings(values, id);
            String property = prefix(id) + "service_address";
            String previous = account.getServiceAddress();
            String proposed = override == null ? account.getProvider().getDefaultAddress() : override;
            boolean accept = true;
            if (!account.getApiKey().isEmpty() && !previous.equals(proposed)
                    && !AIDiscoveryRequest.sameOrigin(previous, proposed)) {
                Object[] message = {
                    TextUtils.format("ai_provider_previous_origin", originLabel(previous)),
                    TextUtils.format("ai_provider_proposed_origin", originLabel(proposed)),
                    TextUtils.getText("ai_delete_provider_key_confirmation")
                };
                accept = JOptionPane.showConfirmDialog(panel, message, TextUtils.getText("ai_configure_providers"),
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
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
