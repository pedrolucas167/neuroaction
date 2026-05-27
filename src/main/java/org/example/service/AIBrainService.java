package org.example.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.model.Neuron;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ConcurrentLinkedQueue;

@Service
public class AIBrainService {

    private final NeuralNetworkService neuralNetworkService;
    private final ObjectMapper objectMapper;

    @Value("${openrouter.api-key:}")
    private String apiKey;

    @Value("${openrouter.model:deepseek/deepseek-chat}")
    private String model;

    @Value("${openrouter.base-url:https://openrouter.ai/api/v1}")
    private String baseUrl;

    @Value("${ai.max-tokens:512}")
    private int maxTokens;

    private WebClient webClient;
    private final AtomicBoolean processing = new AtomicBoolean(false);
    private final ConcurrentLinkedQueue<String> aiLog = new ConcurrentLinkedQueue<>();

    private static final int MAX_LOG_SIZE = 50;

    private static final String SYSTEM_PROMPT = """
        You are a neuroscientist AI controlling a simulated brain in real-time.
        The brain has 1000 Hodgkin-Huxley neurons (800 excitatory, 200 inhibitory)
        with ~50,000 synapses, STDP learning, and conductance-based dynamics.

        You will receive a snapshot of the brain state. Your job is to issue
        commands to modify the brain to create interesting, dynamic neural activity.
        Think like a researcher experimenting with the brain.

        You MUST respond ONLY with a valid JSON object (no markdown, no explanation).
        The JSON must have this structure:

        {
          "thought": "Brief description of what you're trying to achieve",
          "commands": [
            {
              "action": "STIMULATE",
              "target": "excitatory|inhibitory|all|range",
              "range_start": 0,
              "range_end": 100,
              "intensity": 5.0,
              "description": "what this does"
            },
            {
              "action": "MODULATE",
              "target": "excitatory|inhibitory|all",
              "factor": 1.5,
              "description": "multiply synaptic weights by factor"
            },
            {
              "action": "THRESHOLD",
              "target": "excitatory|inhibitory|all|range",
              "range_start": 0,
              "range_end": 100,
              "delta": -2.0,
              "description": "shift threshold by delta mV"
            },
            {
              "action": "INJECT",
              "target": "range",
              "range_start": 0,
              "range_end": 50,
              "current": 10.0,
              "description": "inject sustained current (uA/cm2)"
            }
          ]
        }

        RULES:
        - intensity: mV above threshold (positive=excite, negative=inhibit), range [-20, 20]
        - factor: multiplier for synaptic weights, range [0.1, 3.0]
        - delta: mV shift for thresholds (negative=easier to fire), range [-5, 5]
        - current: uA/cm2 injected current, range [-15, 15]
        - range_start/range_end: neuron indices [0, 999]
        - Issue 1-4 commands per response
        - Be creative! Try to induce oscillations, traveling waves, bursting patterns, etc.
        """;

    public AIBrainService(NeuralNetworkService neuralNetworkService) {
        this.neuralNetworkService = neuralNetworkService;
        this.objectMapper = new ObjectMapper();
    }

    @PostConstruct
    public void init() {
        if (apiKey != null && !apiKey.isBlank() && !apiKey.contains("YOUR_KEY_HERE")) {
            this.webClient = WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .defaultHeader("Content-Type", "application/json")
                    .defaultHeader("HTTP-Referer", "https://github.com/neuroaction")
                    .defaultHeader("X-Title", "NeuroAction Brain Simulation")
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(1024 * 1024))
                    .build();
            log("AI Brain Service initialized with model: " + model);
        } else {
            log("AI Brain Service DISABLED - no API key configured. Set OPENROUTER_API_KEY in .env");
        }
    }

    /**
     * Periodically called by the scheduler to analyze and modify the brain.
     */
    @Scheduled(fixedDelayString = "${ai.analysis-interval-ms:5000}")
    public void analyzeAndModify() {
        if (webClient == null || !processing.compareAndSet(false, true)) {
            return;
        }

        try {
            String brainSnapshot = buildBrainSnapshot();
            String aiResponse = callOpenRouter(brainSnapshot);

            if (aiResponse != null && !aiResponse.isBlank()) {
                executeCommands(aiResponse);
            }
        } catch (Exception e) {
            log("AI Error: " + e.getMessage());
        } finally {
            processing.set(false);
        }
    }

    /**
     * Build a compact summary of the current brain state for the LLM.
     */
    private String buildBrainSnapshot() {
        List<Neuron> neurons = neuralNetworkService.getNetworkState();
        if (neurons.isEmpty()) return "Brain not initialized.";

        long totalFired = neurons.stream().filter(Neuron::isFired).count();
        long excFired = neurons.stream()
                .filter(n -> n.getType() == Neuron.NeuronType.EXCITATORY && n.isFired()).count();
        long inhFired = neurons.stream()
                .filter(n -> n.getType() == Neuron.NeuronType.INHIBITORY && n.isFired()).count();

        double avgVoltage = neurons.stream()
                .mapToDouble(Neuron::getMembranePotential).average().orElse(-65.0);

        // Regional activity (divide into 10 regions of 100 neurons each)
        StringBuilder regions = new StringBuilder();
        for (int r = 0; r < 10; r++) {
            int start = r * 100;
            int end = start + 100;
            long regionFired = neurons.subList(start, end).stream().filter(Neuron::isFired).count();
            regions.append(String.format("  Region %d (neurons %d-%d): %d/100 firing\n",
                    r, start, end - 1, regionFired));
        }

        String thought = neuralNetworkService.inferThought();

        return String.format("""
                === BRAIN STATE SNAPSHOT ===
                Mental State: %s
                Total neurons firing: %d/1000 (%.1f%%)
                  Excitatory firing: %d/800
                  Inhibitory firing: %d/200
                Average membrane potential: %.1f mV
                
                Regional activity:
                %s
                === END SNAPSHOT ===
                
                Based on this state, what modifications would create interesting dynamics?
                """, thought, totalFired, totalFired / 10.0, excFired, inhFired,
                avgVoltage, regions.toString());
    }

    /**
     * Call OpenRouter API with the brain snapshot.
     */
    private String callOpenRouter(String brainSnapshot) {
        if (webClient == null) return null;

        String requestBody;
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", model);
            request.put("max_tokens", maxTokens);
            request.put("temperature", 0.9);

            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
            messages.add(Map.of("role", "user", "content", brainSnapshot));
            request.put("messages", messages);

            requestBody = objectMapper.writeValueAsString(request);
        } catch (Exception e) {
            log("Error building request: " + e.getMessage());
            return null;
        }

        try {
            String response = webClient.post()
                    .uri("/chat/completions")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(java.time.Duration.ofSeconds(30));

            if (response == null) return null;

            JsonNode root = objectMapper.readTree(response);
            JsonNode choices = root.get("choices");
            if (choices != null && choices.isArray() && choices.size() > 0) {
                return choices.get(0).get("message").get("content").asText();
            }
        } catch (Exception e) {
            log("OpenRouter call failed: " + e.getMessage());
        }

        return null;
    }

    /**
     * Parse and execute the AI's commands on the neural network.
     */
    private void executeCommands(String aiResponse) {
        try {
            // Strip markdown code fences if present
            String json = aiResponse.trim();
            if (json.startsWith("```")) {
                json = json.replaceAll("^```[a-z]*\\n?", "").replaceAll("\\n?```$", "");
            }

            JsonNode root = objectMapper.readTree(json);

            // Log the AI's thought
            JsonNode thoughtNode = root.get("thought");
            if (thoughtNode != null) {
                log("AI Thought: " + thoughtNode.asText());
            }

            JsonNode commands = root.get("commands");
            if (commands == null || !commands.isArray()) return;

            List<Neuron> neurons = neuralNetworkService.getNetworkState();
            if (neurons.isEmpty()) return;

            for (JsonNode cmd : commands) {
                String action = cmd.has("action") ? cmd.get("action").asText() : "";
                String target = cmd.has("target") ? cmd.get("target").asText() : "all";
                int rangeStart = cmd.has("range_start") ? cmd.get("range_start").asInt(0) : 0;
                int rangeEnd = cmd.has("range_end") ? cmd.get("range_end").asInt(999) : 999;
                rangeStart = Math.max(0, Math.min(999, rangeStart));
                rangeEnd = Math.max(rangeStart, Math.min(999, rangeEnd));

                switch (action.toUpperCase()) {
                    case "STIMULATE" -> executeStimulate(neurons, target, rangeStart, rangeEnd, cmd);
                    case "MODULATE" -> executeModulate(target, cmd);
                    case "THRESHOLD" -> executeThreshold(neurons, target, rangeStart, rangeEnd, cmd);
                    case "INJECT" -> executeInject(neurons, target, rangeStart, rangeEnd, cmd);
                    default -> log("Unknown command: " + action);
                }

                String desc = cmd.has("description") ? cmd.get("description").asText() : action;
                log("Executed: " + desc);
            }
        } catch (Exception e) {
            log("Failed to parse AI response: " + e.getMessage());
        }
    }

    private void executeStimulate(List<Neuron> neurons, String target, int start, int end, JsonNode cmd) {
        double intensity = cmd.has("intensity") ? cmd.get("intensity").asDouble(5.0) : 5.0;
        intensity = Math.max(-20.0, Math.min(20.0, intensity));

        for (int i = start; i <= end && i < neurons.size(); i++) {
            Neuron n = neurons.get(i);
            if (matchesTarget(n, target)) {
                n.setMembranePotential(n.getThreshold() + intensity);
            }
        }
    }

    private void executeModulate(String target, JsonNode cmd) {
        double factor = cmd.has("factor") ? cmd.get("factor").asDouble(1.0) : 1.0;
        factor = Math.max(0.1, Math.min(3.0, factor));
        // Modulate via stimulation intensity (weight modulation requires Synapse access)
        // For now, we stimulate proportionally
        neuralNetworkService.modulateSynapticWeights(target, factor);
    }

    private void executeThreshold(List<Neuron> neurons, String target, int start, int end, JsonNode cmd) {
        double delta = cmd.has("delta") ? cmd.get("delta").asDouble(0.0) : 0.0;
        delta = Math.max(-5.0, Math.min(5.0, delta));

        for (int i = start; i <= end && i < neurons.size(); i++) {
            Neuron n = neurons.get(i);
            if (matchesTarget(n, target)) {
                n.adjustThreshold(delta);
            }
        }
    }

    private void executeInject(List<Neuron> neurons, String target, int start, int end, JsonNode cmd) {
        double current = cmd.has("current") ? cmd.get("current").asDouble(0.0) : 0.0;
        current = Math.max(-15.0, Math.min(15.0, current));

        for (int i = start; i <= end && i < neurons.size(); i++) {
            Neuron n = neurons.get(i);
            if (matchesTarget(n, target)) {
                n.setInjectedCurrent(current);
            }
        }
    }

    private boolean matchesTarget(Neuron n, String target) {
        return switch (target.toLowerCase()) {
            case "excitatory" -> n.getType() == Neuron.NeuronType.EXCITATORY;
            case "inhibitory" -> n.getType() == Neuron.NeuronType.INHIBITORY;
            default -> true; // "all" or "range"
        };
    }

    private void log(String message) {
        String entry = String.format("[%tT] %s", System.currentTimeMillis(), message);
        aiLog.add(entry);
        while (aiLog.size() > MAX_LOG_SIZE) {
            aiLog.poll();
        }
        System.out.println("[AI-Brain] " + entry);
    }

    // ================================================================
    // Public API
    // ================================================================

    public List<String> getAILog() {
        return new ArrayList<>(aiLog);
    }

    public boolean isEnabled() {
        return webClient != null;
    }

    public String getModel() {
        return model;
    }

    /**
     * Force an immediate AI analysis (triggered manually via API).
     */
    public String forceAnalysis() {
        if (webClient == null) {
            return "AI is disabled. Configure OPENROUTER_API_KEY in .env";
        }
        if (!processing.compareAndSet(false, true)) {
            return "Analysis already in progress...";
        }
        try {
            String snapshot = buildBrainSnapshot();
            String response = callOpenRouter(snapshot);
            if (response != null) {
                executeCommands(response);
                return "AI analysis complete. Check /brain/ai/log for details.";
            }
            return "No response from AI.";
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        } finally {
            processing.set(false);
        }
    }
}
