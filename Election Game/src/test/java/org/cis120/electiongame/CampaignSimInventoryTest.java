package org.cis120.electiongame;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CampaignSimInventoryTest {
    private final CampaignMode game = new CampaignMode("Simulator unit tests");
    private final Random rng = new Random(47L);

    private CampaignSet set(String name) {
        return game.getSets().stream().filter(s -> name.equals(s.getName())).findFirst().get();
    }

    private CampaignSimInventory inventory(CampaignSet recipe, CampaignSimInventory.Policy policy) {
        return new CampaignSimInventory(new CampaignSimInventory.Catalog(
                Collections.singletonList(recipe), CampaignEconomy.SET_DUPLICATE_SALE_PERCENT), policy, card -> {});
    }

    @Test
    void packSizeAndSalePriceFollowTheReveal() {
        CampaignSet recipe = set("Basic Upgrade");
        List<President> pool = recipe.getEligibleInputs().subList(0, 2);
        CampaignSimInventory inventory = inventory(recipe, CampaignSimInventory.Policy.CASH);
        assertEquals(0L, inventory.open(pool, 5, 0.25, rng, true));
        assertEquals(2, inventory.owned.size());
        assertEquals(2, inventory.pulled);
        long store = pool.stream().mapToInt(CampaignEconomy::getStoreDuplicateSaleValue).sum();
        long league = pool.stream().mapToInt(CampaignEconomy::getLeagueDuplicateSaleValue).sum();
        assertEquals(store, inventory.open(pool, 2, 0.25, rng, true));
        assertEquals(league, inventory.open(pool, 2, 1.0, rng, true));
        assertEquals(4, inventory.sold);
        assertEquals(0, inventory.held);
    }

    @Test
    void bothExchangePoliciesSpendExactlyThreeExtraCopies() {
        CampaignSet recipe = set("Basic Upgrade");
        President cheap = recipe.getEligibleInputs().get(0);
        for (CampaignSimInventory.Policy policy : Arrays.asList(
                CampaignSimInventory.Policy.HYBRID, CampaignSimInventory.Policy.PLANNED)) {
            CampaignSimInventory inventory = inventory(recipe, policy);
            inventory.grantOriginal(cheap);
            for (int i = 0; i < 3; i++) inventory.open(Collections.singletonList(cheap), 1, 0.25, rng, true);
            assertEquals(1, inventory.exchanges);
            assertEquals(3, inventory.spent);
            assertEquals(0, inventory.held);
            assertTrue(inventory.owned.contains(cheap));
            assertEquals(2, inventory.owned.size());
            assertEquals(0L, inventory.salePC);
        }
    }

    @Test
    void administrationPaysOnceAndKeepsSupporters() {
        CampaignSet set = set("George Washington Administration");
        CampaignSimInventory inventory = inventory(set, CampaignSimInventory.Policy.SELL);
        assertEquals(set.getRewardPC(), inventory.open(set.getRequiredCards(), 5, 0.25, rng, true));
        assertTrue(inventory.owned.containsAll(set.getRequiredCards()));
        assertTrue(inventory.owned.containsAll(set.getRewardPool()));
        inventory.open(set.getRequiredCards(), 5, 0.25, rng, true);
        assertEquals(1, inventory.administrations);
        assertEquals(set.getRewardPC(), inventory.bonusPC);
        assertEquals(0, inventory.spent);
    }
}

