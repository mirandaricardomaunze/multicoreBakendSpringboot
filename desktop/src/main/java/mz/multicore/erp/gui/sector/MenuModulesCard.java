package mz.multicore.erp.gui.sector;

import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.activity.dto.MenuModuleOptionDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** "Módulos do menu": one check box per module the company may hide, below the activity profiles. */
final class MenuModulesCard extends ModernPanel {

    private static final int MIN_ITEM_WIDTH = 230;

    private final MenuModuleSelection selection;
    private final Runnable onChange;
    private final GridLayout gridLayout = new GridLayout(0, 3, 12, 10);
    private final JPanel grid = new JPanel(gridLayout);
    private final Map<String, JCheckBox> boxes = new LinkedHashMap<>();

    MenuModulesCard(MenuModuleSelection selection, Runnable onSuggest, Runnable onChange) {
        super(16);
        this.selection = selection;
        this.onChange = onChange;
        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));

        JLabel title = new JLabel("Módulos do menu");
        title.setIcon(UIHelper.icon("fas-bars", 16, UIHelper.ACCENT_BLUE));
        title.setIconTextGap(8);
        title.setFont(Typography.TITLE);
        title.setForeground(UIHelper.TEXT_LIGHT);
        ModernButton suggest = UIHelper.createSecondaryButton("Usar sugestão");
        suggest.setIcon(UIHelper.icon("fas-lightbulb", 14));
        suggest.setToolTipText("Mostrar só os módulos que os sectores escolhidos costumam usar");
        suggest.addActionListener(e -> onSuggest.run());
        JPanel top = new JPanel(new BorderLayout(12, 6));
        top.setOpaque(false);
        top.add(title, BorderLayout.CENTER);
        top.add(suggest, BorderLayout.EAST);
        top.add(ResponsiveSupport.wrappingText("Desmarque o que a empresa não usa, para o menu ficar mais simples. Nada é "
                + "apagado e pode voltar a marcar quando quiser.", Typography.BODY, UIHelper.TEXT_MUTED), BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        grid.setOpaque(false);
        ResponsiveSupport.adaptiveColumns(grid, gridLayout, MIN_ITEM_WIDTH);
        add(grid, BorderLayout.CENTER);
        setVisible(false);
    }

    /** Rebuilds the list after loading; a server without menu modules leaves the card hidden. */
    void rebuild() {
        grid.removeAll();
        boxes.clear();
        for (MenuModuleOptionDTO module : selection.modules()) {
            JCheckBox box = new JCheckBox(module.label() + (selection.inUse(module.code()) ? " · já tem registos" : ""));
            box.setOpaque(false);
            box.setFont(Typography.BODY);
            box.setForeground(UIHelper.TEXT_LIGHT);
            box.setToolTipText(module.description());
            box.addActionListener(e -> {
                selection.setVisible(module.code(), box.isSelected());
                onChange.run();
            });
            boxes.put(module.code(), box);
            grid.add(box);
        }
        setVisible(!boxes.isEmpty());
        refresh();
    }

    void refresh() {
        boxes.forEach((code, box) -> box.setSelected(selection.visible(code)));
    }
}
