package org.cis120.electiongame;

import java.awt.*;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Browsing chooses the set; the workspace stages its inputs until the player confirms. */
final class CampaignSetsPanel extends SetsArt.Surface {
    private final CampaignPlayer player;
    private final CampaignSetBrowser browser;
    private final CampaignSetWorkspace workspace;
    private CampaignSet displayedSet;

    CampaignSetsPanel(CampaignMode campaign, BiConsumer<CampaignSet, List<President>> redeem,
            Runnable openInventory, CampaignImageCache faces, Runnable sound, Consumer<President> inspect) {
        super(1844,804);
        player = campaign.getPlayer();
        workspace = new CampaignSetWorkspace(player, redeem, faces, sound, inspect);
        browser = new CampaignSetBrowser(campaign, this::showSet, openInventory, sound);
        add(browser);
        add(workspace);
        showSet(browser.getSelectedSet());
    }

    boolean showsPlayer(CampaignPlayer candidate) {
        return player == candidate;
    }

    void refreshFromCollection() {
        browser.refreshFromCollection();
    }

    void clearRedeemedSelection() {
        displayedSet = null;
        workspace.showSet(null);
    }

    private void showSet(CampaignSet next) {
        if (next != null && next == displayedSet) {
            workspace.refreshFromCollection();
        } else {
            displayedSet = next;
            workspace.showSet(next);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        // Each column scrolls independently inside the campaign tray.
        return new Dimension(0, 295);
    }

    @Override
    public void doLayout() {
        place(browser,26,93,354,690);
        place(workspace,397,93,1421,690);
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = SetsArt.graphics(graphics);
        try {
            art(g,"Artwork/Blue counter",0,0,1844,804);
            art(g,"Header/Sets header",17,13,1810,70);
        } finally { g.dispose(); }
    }
}
