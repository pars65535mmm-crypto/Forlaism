package com.tyami.forlaism.aaitoka.mkr;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ローカルAI（Ollama等）と通信し、対象の不死身ロジックを突破する即死Javaコードを即興生成させるクライアント。
 * ストリーミング通信および多段適応（蘇生フィードバック）に対応。
 */
public final class MkrOllamaClient {

    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private static String endpointUrl = "http://localhost:11434/api/generate";
    private static String modelName = "qwen2.5-coder:latest";

    private MkrOllamaClient() {
    }

    public static String getEndpointUrl() {
        return endpointUrl;
    }

    public static void setEndpointUrl(String url) {
        endpointUrl = url;
    }

    public static String getModelName() {
        return modelName;
    }

    public static void setModelName(String model) {
        modelName = model;
    }

    /**
     * 初回適応用のオーバーロード。
     */
    public static CompletableFuture<String> requestAnnihilationCode(
            String diagnosisReport,
            Consumer<String> onChunk
    ) {
        return requestAnnihilationCode(diagnosisReport, 1, null, onChunk);
    }

    /**
     * ターゲット診断レポートをAIに渡し、即興即死Javaコードをストリーミングで非同期生成させる。
     *
     * @param diagnosisReport ターゲットの解析結果テキスト
     * @param stage           適応段階（1, 2, 3...）
     * @param previousCode    前回の適応コード（蘇生・生存時のフィードバック用、初回はnull）
     * @param onChunk         各トークンを受信した際に実行されるコールバック（アクションバー表示用）
     * @return 生成されたJavaソースコード全体のCompletableFuture
     */
    public static CompletableFuture<String> requestAnnihilationCode(
            String diagnosisReport,
            int stage,
            String previousCode,
            Consumer<String> onChunk
    ) {
        String systemInstruction = """
                You are the core adaptation intelligence of "MKR" (Adaptive Annihilation Engine).
                Your task is to analyze the provided target entity diagnosis report and generate a custom, dynamically executable Java class that BREAKS, BYPASSES, and ANNIHILATES the target's defense/immortality logic.
                
                REQUIREMENTS:
                1. Output a valid, complete Java class implementing `com.tyami.forlaism.aaitoka.mkr.MkrDynamicAnnihilator`.
                2. Package MUST be `com.tyami.forlaism.aaitoka.mkr.generated`.
                3. Class name MUST be `DynamicMkrExecution`.
                4. Implement `public void execute(ServerLevel level, Entity target, Player caster) throws Throwable`.
                5. Use Java reflection, direct field mutation (e.g. changing health to 0, setting invulnerable to false, setting dead/removed), capability invalidation, or level entity cleanup to bypass any custom mixins, event cancellations, or damage blockers.
                6. Output ONLY the Java code (inside ```java ... ``` or directly). Do NOT include conversational explanations.
                
                TEMPLATE:
                ```java
                package com.tyami.forlaism.aaitoka.mkr.generated;
                
                import com.tyami.forlaism.aaitoka.mkr.MkrDynamicAnnihilator;
                import net.minecraft.server.level.ServerLevel;
                import net.minecraft.world.entity.Entity;
                import net.minecraft.world.entity.LivingEntity;
                import net.minecraft.world.entity.player.Player;
                import java.lang.reflect.Field;
                import java.lang.reflect.Method;
                
                public class DynamicMkrExecution implements MkrDynamicAnnihilator {
                    @Override
                    public void execute(ServerLevel level, Entity target, Player caster) throws Throwable {
                        // Your tailored annihilation logic here
                    }
                }
                ```
                """;

        StringBuilder promptBuilder = new StringBuilder();
        promptBuilder.append(systemInstruction).append("\n\nTarget Diagnosis:\n").append(diagnosisReport);

        // 蘇生・多段適応時のフィードバックプロンプト
        if (stage > 1 && previousCode != null) {
            promptBuilder.append("\n\n=== CRITICAL ALERT: TARGET REBORN / SURVIVED (ADAPTATION STAGE ").append(stage).append(") ===\n")
                    .append("The target was previously attacked using the code below, but it RESURRECTED or SURVIVED:\n")
                    .append("```java\n").append(previousCode).append("\n```\n")
                    .append("The previous approach was completely thwarted by the target's resurrection or persistence mechanisms (e.g. death event cancellation, HP reset on die(), respawn hook, phase transition, or extra lives).\n")
                    .append("DO NOT REPEAT THE PREVIOUS STRATEGY.\n")
                    .append("You MUST employ a deeper, more fundamental annihilation method:\n")
                    .append("1. Bypass or suppress all death hooks/events so its resurrection trigger is never called.\n")
                    .append("2. Directly mutate resurrection/lives/phase fields to 0 or null using reflection.\n")
                    .append("3. Purge the entity directly from ServerLevel internal storages (e.g., target.discard(), target.setRemoved(Entity.RemovalReason.DISCARDED)).\n")
                    .append("4. Invalidate capabilities: target.invalidateCaps();\n")
                    .append("Write the new breakthrough code now!");
        }

        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", modelName);
        requestBody.addProperty("prompt", promptBuilder.toString());
        requestBody.addProperty("stream", true);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpointUrl))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofMinutes(5))
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
                .build();

        return HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream())
                .thenApplyAsync(response -> {
                    if (response.statusCode() != 200) {
                        throw new RuntimeException("Ollama API error: HTTP " + response.statusCode());
                    }

                    StringBuilder fullCode = new StringBuilder();

                    try (InputStream is = response.body();
                         BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {

                        String line;
                        while ((line = reader.readLine()) != null) {
                            line = line.trim();
                            if (line.isEmpty()) {
                                continue;
                            }

                            try {
                                JsonObject json = GSON.fromJson(line, JsonObject.class);
                                if (json.has("response")) {
                                    String chunk = json.get("response").getAsString();
                                    fullCode.append(chunk);

                                    if (onChunk != null) {
                                        onChunk.accept(chunk);
                                    }
                                }

                                if (json.has("done") && json.get("done").getAsBoolean()) {
                                    break;
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    } catch (Exception e) {
                        throw new RuntimeException("Error reading streaming response from Ollama", e);
                    }

                    return extractJavaCode(fullCode.toString());
                });
    }

    /**
     * AIの応答から ```java ... ``` ブロックを抽出し、純粋なJavaソースコードを取り出す。
     */
    public static String extractJavaCode(String raw) {
        Pattern pattern = Pattern.compile("```(?:java)?\\s*([\\s\\S]*?)\\s*```", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(raw);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return raw.trim();
    }
}
