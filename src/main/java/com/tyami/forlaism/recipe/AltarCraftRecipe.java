package com.tyami.forlaism.recipe;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 儀式祭壇の 7x7 グリッド専用クラフトレシピ。
 *
 * shaped  : 7x7 パターン（文字列7行×7文字 + キー）
 * shapeless: 順不同の素材リスト
 */
public class AltarCraftRecipe {

    public enum Type { SHAPED, SHAPELESS }

    private final String id;
    private final Type type;

    // --- shaped 用 ---
    private final String[] pattern;             // 7要素、各7文字
    private final java.util.Map<Character, ItemStack> key;

    // --- shapeless 用 ---
    private final List<ItemStack> shapelessInputs;

    // --- 共通 ---
    private final ItemStack output;

    // =========================================================
    // ファクトリ
    // =========================================================

    private AltarCraftRecipe(String id, Type type,
                             String[] pattern,
                             java.util.Map<Character, ItemStack> key,
                             List<ItemStack> shapelessInputs,
                             ItemStack output) {
        this.id = id;
        this.type = type;
        this.pattern = pattern;
        this.key = key;
        this.shapelessInputs = shapelessInputs;
        this.output = output;
    }

    public static AltarCraftRecipe shaped(String id,
                                          String[] pattern,
                                          java.util.Map<Character, ItemStack> key,
                                          ItemStack output) {
        if (pattern.length != 7) {
            throw new IllegalArgumentException("AltarCraft shaped pattern must have 7 rows, got " + pattern.length);
        }
        for (String row : pattern) {
            if (row.length() != 7) {
                throw new IllegalArgumentException("AltarCraft shaped pattern row must have 7 chars, got: \"" + row + "\"");
            }
        }
        return new AltarCraftRecipe(id, Type.SHAPED, pattern, key, null, output);
    }

    public static AltarCraftRecipe shapeless(String id,
                                             List<ItemStack> inputs,
                                             ItemStack output) {
        return new AltarCraftRecipe(id, Type.SHAPELESS, null, null, inputs, output);
    }

    // =========================================================
    // マッチング
    // =========================================================

    /** items は 7*7=49 要素のスロット配列（index = row*7+col）。 */
    public boolean matches(ItemStack[] items) {
        if (items.length != 49) return false;
        return type == Type.SHAPED ? matchesShaped(items) : matchesShapeless(items);
    }

    private boolean matchesShaped(ItemStack[] items) {
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < 7; col++) {
                int slot = row * 7 + col;
                char c = pattern[row].charAt(col);
                ItemStack actual = items[slot];

                if (c == ' ') {
                    if (!actual.isEmpty()) return false;
                } else if (c == '?') {
                    if (actual.isEmpty()) return false;
                } else {
                    ItemStack expected = key.get(c);
                    if (expected == null) return false;
                    if (!ItemStack.isSameItemSameTags(actual, expected)) return false;
                    if (actual.getCount() < expected.getCount()) return false;
                }
            }
        }
        return true;
    }

    private boolean matchesShapeless(ItemStack[] items) {
        java.util.List<ItemStack> pool = new java.util.ArrayList<>();
        for (ItemStack s : items) {
            if (!s.isEmpty()) pool.add(s.copy());
        }

        for (ItemStack need : shapelessInputs) {
            int remaining = need.getCount();
            for (ItemStack have : pool) {
                if (remaining <= 0) break;
                if (ItemStack.isSameItemSameTags(have, need)) {
                    int take = Math.min(remaining, have.getCount());
                    have.shrink(take);
                    remaining -= take;
                }
            }
            if (remaining > 0) return false;
        }

        for (ItemStack s : pool) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    // =========================================================
    // 素材消費処理
    // =========================================================

    /**
     * クラフト成功時にグリッドから必要素材を消費する。
     */
    public void consume(ItemStack[] items) {
        if (type == Type.SHAPED) {
            consumeShaped(items);
        } else {
            consumeShapeless(items);
        }
    }

    private void consumeShaped(ItemStack[] items) {
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < 7; col++) {
                int slot = row * 7 + col;
                char c = pattern[row].charAt(col);
                if (c == ' ') continue;

                ItemStack actual = items[slot];
                if (actual.isEmpty()) continue;

                int toConsume = 1;
                ItemStack expected = key.get(c);
                if (expected != null && expected.getCount() > 0) {
                    toConsume = expected.getCount();
                }

                ItemStack remainder = actual.getCraftingRemainingItem();
                actual.shrink(toConsume);
                if (actual.isEmpty() && !remainder.isEmpty()) {
                    items[slot] = remainder;
                }
            }
        }
    }

    private void consumeShapeless(ItemStack[] items) {
        for (ItemStack need : shapelessInputs) {
            int remaining = need.getCount();
            for (int i = 0; i < items.length; i++) {
                ItemStack have = items[i];
                if (have.isEmpty()) continue;

                if (ItemStack.isSameItemSameTags(have, need)) {
                    int take = Math.min(remaining, have.getCount());
                    ItemStack remainder = have.getCraftingRemainingItem();
                    have.shrink(take);
                    remaining -= take;

                    if (have.isEmpty() && !remainder.isEmpty()) {
                        items[i] = remainder;
                    }

                    if (remaining <= 0) break;
                }
            }
        }
    }

    // =========================================================
    // ゲッター
    // =========================================================

    public String getId() { return id; }
    public Type getType() { return type; }
    public ItemStack getOutput() { return output; }
    public String[] getPattern() { return pattern != null ? pattern.clone() : null; }
    public java.util.Map<Character, ItemStack> getKey() { return key != null ? java.util.Collections.unmodifiableMap(key) : java.util.Collections.emptyMap(); }
    public List<ItemStack> getShapelessInputs() { return shapelessInputs != null ? java.util.Collections.unmodifiableList(shapelessInputs) : java.util.Collections.emptyList(); }
}
