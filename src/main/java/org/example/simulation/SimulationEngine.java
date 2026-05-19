package org.example.simulation;

import org.example.service.NeuralNetworkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Simulation engine that drives the neural network at biologically
 * realistic timescales using sub-stepping for numerical stability.
 *
 * ═══════════════════════════════════════════════════════════════
 * TIMING:
 *   Scheduler interval:     50 ms (real-time)
 *   Integration step (dt):  0.025 ms (required for H-H stability)
 *   Sub-steps per tick:     40
 *   Biological time/tick:   0.025 × 40 = 1.0 ms
 *
 * The Hodgkin-Huxley model has stiff dynamics during the Na⁺
 * activation phase (~0.1 ms timescale), requiring dt ≤ 0.025 ms
 * even with RK4 integration for reliable spike generation.
 * ═══════════════════════════════════════════════════════════════
 */
@Component
public class SimulationEngine {

    private final NeuralNetworkService neuralNetworkService;

    // H-H requires small dt for numerical stability
    private static final double DT = 0.025;         // Integration step (ms)
    private static final int STEPS_PER_TICK = 40;   // Sub-steps per scheduler tick
    // Biological time per tick: 0.025 × 40 = 1.0 ms

    @Autowired
    public SimulationEngine(NeuralNetworkService neuralNetworkService) {
        this.neuralNetworkService = neuralNetworkService;
    }

    @Scheduled(fixedRate = 50)  // Every 50ms real-time
    public void runStep() {
        for (int i = 0; i < STEPS_PER_TICK; i++) {
            neuralNetworkService.updateNetwork(DT);
        }
    }
}
