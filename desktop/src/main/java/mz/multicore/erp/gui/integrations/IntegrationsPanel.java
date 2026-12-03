package mz.multicore.erp.gui.integrations;

import mz.multicore.erp.desktop.client.ApiKeyApiClient;
import mz.multicore.erp.desktop.client.OnlineShopApiClient;
import mz.multicore.erp.desktop.client.WebhookApiClient;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Configurações › Integrações (docs/API_PUBLICA_WEBHOOKS_SPEC.md §4.4): one sub-tab each for the public API keys
 * (§4.4.1), the webhooks (§4.4.2) and the online shop settings (docs/LOJA_ONLINE_SPEC.md §3.5, LO-UI-01).
 * {@link #refresh()} reloads every section.
 */
public class IntegrationsPanel extends JPanel {

    private final ApiKeysPanel apiKeysPanel;
    private final WebhooksPanel webhooksPanel;
    private final OnlineShopSettingsPanel onlineShopPanel;
    private final JTabbedPane sectionTabs;

    public IntegrationsPanel(ApiKeyApiClient apiKeyApiClient) {
        this(apiKeyApiClient, null);
    }

    public IntegrationsPanel(ApiKeyApiClient apiKeyApiClient, WebhookApiClient webhookApiClient) {
        this(apiKeyApiClient, webhookApiClient, null);
    }

    public IntegrationsPanel(ApiKeyApiClient apiKeyApiClient, WebhookApiClient webhookApiClient,
                             OnlineShopApiClient onlineShopApiClient) {
        this.onlineShopPanel = onlineShopApiClient == null ? null : new OnlineShopSettingsPanel(onlineShopApiClient);
        this.apiKeysPanel = new ApiKeysPanel(apiKeyApiClient);
        this.webhooksPanel = webhookApiClient == null ? null : new WebhooksPanel(webhookApiClient);
        setLayout(new BorderLayout());
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.SM, Spacing.SM, Spacing.SM, Spacing.SM));
        // One sub-tab per section: stacked, the three tables had no height on a 720 px screen and the
        // pagination was drawn over the titles (gallery review 2026-12-02).
        sectionTabs = new JTabbedPane();
        UIHelper.styleTabbedPaneMulticore(sectionTabs);
        sectionTabs.addTab("Chaves de API", UIHelper.icon("fas-key", 15, UIHelper.ACCENT_BLUE), apiKeysPanel);
        if (webhooksPanel != null) {
            sectionTabs.addTab("Webhooks", UIHelper.icon("fas-paper-plane", 15, UIHelper.ACCENT_CYAN), webhooksPanel);
        }
        if (onlineShopPanel != null) {
            sectionTabs.addTab("Loja online", UIHelper.icon("fas-store", 15, UIHelper.APPROVED_GREEN), onlineShopPanel);
        }
        add(sectionTabs, BorderLayout.CENTER);
    }

    /** The section sub-tabs, in display order (keys, webhooks, online shop). */
    JTabbedPane sectionTabs() {
        return sectionTabs;
    }

    public void refresh() {
        apiKeysPanel.refresh();
        if (webhooksPanel != null) webhooksPanel.refresh();
        if (onlineShopPanel != null) onlineShopPanel.refresh();
    }
}
