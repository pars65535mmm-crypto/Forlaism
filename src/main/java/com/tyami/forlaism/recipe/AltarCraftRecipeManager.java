package com.tyami.forlaism.recipe;

import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * 儀式祭壇 7x7 クラフトレシピ管理クラス。
 *
 * JSON ファイルは以下の2か所から読み込む:
 *   1. MOD 内蔵リソース (resources/data/forlaism/altar_craft_recipes/*.json)
 *   2. ゲームディレクトリの config/forlaism/altar_craft_recipes/*.json
 *
 * JSON フォーマット (shaped):
 * {
 *   "type": "shaped",
 *   "pattern": [
 *     "AAAAAAA",
 *     "A     A",
 *     "A     A",
 *     "A  B  A",
 *     "A     A",
 *     "A     A",
 *     "AAAAAAA"
 *   ],
 *   "key": {
 *     "A": { "item": "minecraft:diamond" },
 *     "B": { "item": "minecraft:nether_star" }
 *   },
 *   "result": { "item": "minecraft:netherite_block", "count": 1 }
 * }
 *
 * JSON フォーマット (shapeless):
 * {
 *   "type": "shapeless",
 *   "ingredients": [
 *     { "item": "minecraft:gold_ingot", "count": 8 }
 *   ],
 *   "result": { "item": "minecraft:diamond", "count": 2 }
 * }
 */
public final class AltarCraftRecipeManager {

    private static final Logger LOGGER = LogManager.getLogger("AltarCraftRecipeManager");
    private static final Gson GSON = new GsonBuilder().setLenient().create();

    private static final List<AltarCraftRecipe> RECIPES = new ArrayList<>();

    private AltarCraftRecipeManager() {}

    // =========================================================
    // 公開 API
    // =========================================================

    public static List<AltarCraftRecipe> getAll() {
        if (RECIPES.isEmpty()) {
            loadBuiltin();
        }
        return Collections.unmodifiableList(RECIPES);
    }

    public static void register(AltarCraftRecipe recipe) {
        RECIPES.add(recipe);
    }

    /**
     * サーバー起動時に呼び出す。
     * MOD 内蔵レシピ → config ディレクトリのレシピの順に読み込む。
     */
    public static void reload(MinecraftServer server) {
        RECIPES.clear();

        // 1. 内蔵レシピをクラスパスから読み込む
        loadBuiltin();

        // 2. config/forlaism/altar_craft_recipes/*.json を読み込む
        Path configDir = server.getServerDirectory().toPath()
                .resolve("config").resolve("forlaism").resolve("altar_craft_recipes");
        loadFromDirectory(configDir);

        LOGGER.info("[AltarCraft] Loaded {} recipes.", RECIPES.size());
    }

    // =========================================================
    // 内蔵レシピ（クラスパス）
    // =========================================================

    private static void loadBuiltin() {
        // クラスパス上の data/forlaism/altar_craft_recipes/ を列挙する
        // Forge ではリソースアクセスが複雑なので、index ファイルを使う方式を採用
        // ここではシンプルに既知のパスリストをスキャンする
        String[] builtinFiles = {
                "/data/forlaism/altar_craft_recipes/sample_diamond.json",
                "/data/forlaism/altar_craft_recipes/sample_netherite.json",
                "/data/forlaism/altar_craft_recipes/ritual_book_trial.json",
                "/data/forlaism/altar_craft_recipes/ritual_book_advent.json",
                "/data/forlaism/altar_craft_recipes/ritual_book_firmament.json",
                "/data/forlaism/altar_craft_recipes/ritual_book_minion.json",
                "/data/forlaism/altar_craft_recipes/ritual_book_gmb.json",
                "/data/forlaism/altar_craft_recipes/halo_of_the_advent.json",
                "/data/forlaism/altar_craft_recipes/trial_halo.json",
                "/data/forlaism/altar_craft_recipes/halo_of_the_firmament.json",
                "/data/forlaism/altar_craft_recipes/minion_halo.json",
                "/data/forlaism/altar_craft_recipes/gaming_master_blade.json",
                "/data/forlaism/altar_craft_recipes/the_blade_of_player.json",
                "/data/forlaism/altar_craft_recipes/blade_of_infinity.json"
        };

        for (String path : builtinFiles) {
            try (InputStream is = AltarCraftRecipeManager.class.getResourceAsStream(path)) {
                if (is == null) continue; // ファイルがなければスキップ
                String json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                AltarCraftRecipe recipe = parse("builtin:" + path, json);
                if (recipe != null) {
                    RECIPES.add(recipe);
                    LOGGER.info("[AltarCraft] Loaded builtin recipe: {}", path);
                }
            } catch (IOException e) {
                LOGGER.warn("[AltarCraft] Failed to load builtin recipe {}: {}", path, e.getMessage());
            }
        }
    }

    // =========================================================
    // ディレクトリからの読み込み
    // =========================================================

    private static void loadFromDirectory(Path dir) {
        if (!Files.exists(dir)) {
            try {
                Files.createDirectories(dir);
                // サンプルJSONを生成
                writeExampleJson(dir);
            } catch (IOException e) {
                LOGGER.warn("[AltarCraft] Could not create config directory: {}", e.getMessage());
            }
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path file : stream) {
                try {
                    String json = Files.readString(file, StandardCharsets.UTF_8);
                    AltarCraftRecipe recipe = parse(file.getFileName().toString(), json);
                    if (recipe != null) {
                        RECIPES.add(recipe);
                        LOGGER.info("[AltarCraft] Loaded recipe from config: {}", file.getFileName());
                    }
                } catch (Exception e) {
                    LOGGER.error("[AltarCraft] Error parsing recipe file {}: {}", file, e.getMessage());
                }
            }
        } catch (IOException e) {
            LOGGER.warn("[AltarCraft] Could not read config directory: {}", e.getMessage());
        }
    }

    // =========================================================
    // JSON パーサー
    // =========================================================

    private static AltarCraftRecipe parse(String id, String json) {
        JsonObject root;
        try {
            root = GSON.fromJson(json, JsonObject.class);
        } catch (JsonSyntaxException e) {
            LOGGER.error("[AltarCraft] JSON syntax error in {}: {}", id, e.getMessage());
            return null;
        }

        String type = root.has("type") ? root.get("type").getAsString() : "shaped";

        ItemStack result = parseItemStack(root.getAsJsonObject("result"));
        if (result == null || result.isEmpty()) {
            LOGGER.error("[AltarCraft] Missing or invalid 'result' in recipe {}", id);
            return null;
        }

        if ("shapeless".equals(type)) {
            return parseShapeless(id, root, result);
        } else {
            return parseShaped(id, root, result);
        }
    }

    private static AltarCraftRecipe parseShaped(String id, JsonObject root, ItemStack result) {
        JsonArray patternJson = root.getAsJsonArray("pattern");
        if (patternJson == null || patternJson.size() != 7) {
            LOGGER.error("[AltarCraft] 'pattern' must have 7 rows in recipe {}", id);
            return null;
        }

        String[] pattern = new String[7];
        for (int i = 0; i < 7; i++) {
            String row = patternJson.get(i).getAsString();
            if (row.length() != 7) {
                LOGGER.error("[AltarCraft] Pattern row {} must have 7 chars in recipe {}", i, id);
                return null;
            }
            pattern[i] = row;
        }

        Map<Character, ItemStack> key = new HashMap<>();
        JsonObject keyJson = root.getAsJsonObject("key");
        if (keyJson != null) {
            for (Map.Entry<String, JsonElement> entry : keyJson.entrySet()) {
                if (entry.getKey().length() != 1) {
                    LOGGER.warn("[AltarCraft] Key '{}' must be a single character in recipe {}", entry.getKey(), id);
                    continue;
                }
                char c = entry.getKey().charAt(0);
                ItemStack stack = parseItemStack(entry.getValue().getAsJsonObject());
                if (stack != null) {
                    key.put(c, stack);
                }
            }
        }

        return AltarCraftRecipe.shaped(id, pattern, key, result);
    }

    private static AltarCraftRecipe parseShapeless(String id, JsonObject root, ItemStack result) {
        JsonArray ingredientsJson = root.getAsJsonArray("ingredients");
        if (ingredientsJson == null || ingredientsJson.size() == 0) {
            LOGGER.error("[AltarCraft] 'ingredients' must not be empty in shapeless recipe {}", id);
            return null;
        }

        List<ItemStack> inputs = new ArrayList<>();
        for (JsonElement elem : ingredientsJson) {
            ItemStack stack = parseItemStack(elem.getAsJsonObject());
            if (stack != null && !stack.isEmpty()) {
                inputs.add(stack);
            }
        }

        if (inputs.isEmpty()) {
            LOGGER.error("[AltarCraft] No valid ingredients in shapeless recipe {}", id);
            return null;
        }

        return AltarCraftRecipe.shapeless(id, inputs, result);
    }

    private static ItemStack parseItemStack(JsonObject obj) {
        if (obj == null) return null;
        String itemId = obj.has("item") ? obj.get("item").getAsString() : null;
        if (itemId == null) return null;

        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        if (item == null) {
            LOGGER.warn("[AltarCraft] Unknown item: {}", itemId);
            return null;
        }

        int count = obj.has("count") ? obj.get("count").getAsInt() : 1;
        return new ItemStack(item, count);
    }

    // =========================================================
    // サンプル JSON 生成
    // =========================================================

    private static void writeExampleJson(Path dir) {
        String exampleShaped = "{\n" +
                "  \"_comment\": \"7x7のshapedレシピ例。patternは7行×7文字。\",\n" +
                "  \"type\": \"shaped\",\n" +
                "  \"pattern\": [\n" +
                "    \"DDDDDDD\",\n" +
                "    \"D     D\",\n" +
                "    \"D     D\",\n" +
                "    \"D  N  D\",\n" +
                "    \"D     D\",\n" +
                "    \"D     D\",\n" +
                "    \"DDDDDDD\"\n" +
                "  ],\n" +
                "  \"key\": {\n" +
                "    \"D\": { \"item\": \"minecraft:diamond\" },\n" +
                "    \"N\": { \"item\": \"minecraft:nether_star\" }\n" +
                "  },\n" +
                "  \"result\": { \"item\": \"minecraft:netherite_block\", \"count\": 1 }\n" +
                "}\n";

        String exampleShapeless = "{\n" +
                "  \"_comment\": \"shapelessレシピ例。ingredientsは順不同。\",\n" +
                "  \"type\": \"shapeless\",\n" +
                "  \"ingredients\": [\n" +
                "    { \"item\": \"minecraft:gold_ingot\", \"count\": 16 },\n" +
                "    { \"item\": \"minecraft:redstone\", \"count\": 8 }\n" +
                "  ],\n" +
                "  \"result\": { \"item\": \"minecraft:diamond\", \"count\": 4 }\n" +
                "}\n";

        try {
            Files.writeString(dir.resolve("example_shaped.json.disabled"), exampleShaped, StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("example_shapeless.json.disabled"), exampleShapeless, StandardCharsets.UTF_8);
            LOGGER.info("[AltarCraft] Created example recipe files in {}", dir);
        } catch (IOException e) {
            LOGGER.warn("[AltarCraft] Could not write example recipes: {}", e.getMessage());
        }
    }
}
