package org.example.controller;

import org.example.model.Neuron;
import org.example.service.AIBrainService;
import org.example.service.NeuralNetworkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/brain")
@CrossOrigin(origins = "*")
public class BrainController {

    private final NeuralNetworkService neuralNetworkService;
    private final AIBrainService aiBrainService;

    @Autowired
    public BrainController(NeuralNetworkService neuralNetworkService, AIBrainService aiBrainService) {
        this.neuralNetworkService = neuralNetworkService;
        this.aiBrainService = aiBrainService;
    }

    @GetMapping("/state")
    public List<Neuron> getBrainState() {
        return neuralNetworkService.getNetworkState();
    }

    @GetMapping("/thought")
    public ThoughtResponse inferThought() {
        String thought = neuralNetworkService.inferThought();
        return new ThoughtResponse(thought);
    }

    @PostMapping("/thought")
    public ThoughtResponse stimulateBrain(@RequestBody StimulusRequest stimulus) {
        // 1. Apply the external stimulus
        neuralNetworkService.stimulateNetwork(stimulus.getPrompt());

        // 2. Run the simulation for a short period to let the stimulus propagate
        //    (e.g., 50 ms, which is a few synaptic cycles)
        for (int i = 0; i < 50; i++) {
            neuralNetworkService.updateNetwork(1.0); // Update in 1ms steps
        }

        // 3. Infer the resulting mental state
        String newThought = neuralNetworkService.inferThought();
        return new ThoughtResponse(newThought);
    }

    // ════════════════════════════════════════════════════════════
    // AI Brain Endpoints
    // ════════════════════════════════════════════════════════════

    @GetMapping("/ai/status")
    public Map<String, Object> getAIStatus() {
        return Map.of(
                "enabled", aiBrainService.isEnabled(),
                "model", aiBrainService.getModel()
        );
    }

    @GetMapping("/ai/log")
    public List<String> getAILog() {
        return aiBrainService.getAILog();
    }

    @PostMapping("/ai/analyze")
    public Map<String, String> forceAnalysis() {
        String result = aiBrainService.forceAnalysis();
        return Map.of("result", result);
    }
}
