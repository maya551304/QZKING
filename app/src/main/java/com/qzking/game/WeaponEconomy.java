package com.qzking.game;

import java.util.Set;
import java.util.TreeSet;

/** Local, persistent weapon ownership and fixed match rewards. No paid currency. */
final class WeaponEconomy {
    static final int WEAPON_COUNT = 200;
    static final int WIN_POINTS = 50, WIN_COINS = 20, LOSS_POINTS = 20;
    private static final int[] PRICES = {20,40,60,80,120,160,200};
    enum Purchase { BOUGHT, OWNED, RANK_LOCKED, NOT_ENOUGH, INVALID }
    private final Set<Integer> owned = new TreeSet<>();
    private int coins;

    void restore(int savedCoins, String savedOwned) {
        coins = Math.max(0, savedCoins);
        owned.clear();
        if (savedOwned == null || savedOwned.length() > 10000) return;
        for (String token : savedOwned.split(",")) {
            try {
                int id = Integer.parseInt(token);
                if (valid(id)) owned.add(id);
            } catch (NumberFormatException ignored) {}
        }
    }
    static boolean valid(int id) { return id >= 1 && id <= WEAPON_COUNT; }
    void grantStarter(int id) { if(valid(id)) owned.add(id); }
    boolean owns(int id) { return owned.contains(id); }
    int count() { return owned.size(); }
    int coins() { return coins; }
    static int price(int grade) {
        if (grade < 0 || grade >= PRICES.length) return -1;
        return PRICES[grade];
    }
    Purchase purchase(int id, int grade, int rank) {
        int price = price(grade);
        if (!valid(id) || price < 0) return Purchase.INVALID;
        if (owns(id)) return Purchase.OWNED;
        if (rank < grade) return Purchase.RANK_LOCKED;
        if (coins < price) return Purchase.NOT_ENOUGH;
        coins -= price;
        owned.add(id);
        return Purchase.BOUGHT;
    }
    void awardVictory() {
        coins = saturatingAdd(coins, WIN_COINS);
    }
    static int pointsAfter(int points, boolean victory) {
        return victory ? saturatingAdd(Math.max(0,points), WIN_POINTS)
                : Math.max(0, Math.max(0, points) - LOSS_POINTS);
    }
    static int saturatingAdd(int n, int delta) {
        return (int)Math.min(Integer.MAX_VALUE, (long)n + delta);
    }
    String serializeOwned() {
        StringBuilder out = new StringBuilder();
        for (int id : owned) {
            if (out.length() > 0) out.append(',');
            out.append(id);
        }
        return out.toString();
    }
}
