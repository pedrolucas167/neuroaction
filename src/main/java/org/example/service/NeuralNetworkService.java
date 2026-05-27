package org.example.service;

import org.example.model.NeuralNetwork;
import org.example.model.Neuron;
import org.example.model.Synapse;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Service that initializes and manages the neural network simulation.
 *
 * ═══════════════════════════════════════════════════════════════
 * NETWORK ARCHITECTURE (cortical microcircuit-inspired):
 *
 *   - 1000 Hodgkin-Huxley neurons
 *   - 80% excitatory (glutamatergic) / 20% inhibitory (GABAergic)
 *     → Dale's principle: each neuron releases only one type
 *   - ~5% sparse random connectivity (~50k synapses)
 *   - Conductance-based synapses with STDP
 *   - Parameter heterogeneity (Gaussian noise on V_rest, V_thresh)
 *     → prevents artificial synchrony
 *
 * SYNAPTIC WEIGHTS:
 *   - Excitatory: 0.15 mS/cm²  (AMPA-like)
 *   - Inhibitory: 0.60 mS/cm²  (GABA_A-like, ~4× stronger)
 *     → maintains excitation/inhibition balance
 * ═══════════════════════════════════════════════════════════════
 */
@Service
public class NeuralNetworkService {

    private NeuralNetwork neuralNetwork;

    // ── Network architecture ────────────────────────────────────
    private static final int NUM_NEURONS = 1000;
    private static final double EXCITATORY_RATIO = 0.8;  // Dale's principle
    private static final double CONNECTION_PROBABILITY = 0.05;

    // ── Biophysical parameters ──────────────────────────────────
    private static final double RESTING_POTENTIAL  = -65.0;  // mV
    private static final double THRESHOLD_POTENTIAL = -55.0; // mV (nominal)

    // ── Synaptic weights (mS/cm²) ──────────────────────────────
    private static final double EXCITATORY_WEIGHT = 0.15;    // AMPA-like
    private static final double INHIBITORY_WEIGHT = 0.60;    // GABA_A-like

    @PostConstruct
    public void init() {
        Random random = new Random(42);  // Reproducible seed
        int numExcitatory = (int) (NUM_NEURONS * EXCITATORY_RATIO);

        // 1. Create neurons with heterogeneous parameters
        List<Neuron> neurons = new ArrayList<>(NUM_NEURONS);
        for (int i = 0; i < NUM_NEURONS; i++) {
            // Gaussian variability prevents artificial synchrony
            double vRest   = RESTING_POTENTIAL + random.nextGaussian() * 2.0;
            double vThresh = THRESHOLD_POTENTIAL + random.nextGaussian() * 1.0;
            Neuron.NeuronType type = (i < numExcitatory)
                    ? Neuron.NeuronType.EXCITATORY
                    : Neuron.NeuronType.INHIBITORY;
            neurons.add(new Neuron(i, vRest, vThresh, type));
        }

        // 2. Create sparse random connectivity with Dale's principle
        List<Synapse> synapses = new ArrayList<>();
        for (int i = 0; i < NUM_NEURONS; i++) {
            Neuron source = neurons.get(i);
            boolean isExcitatory = source.getType() == Neuron.NeuronType.EXCITATORY;

            for (int j = 0; j < NUM_NEURONS; j++) {
                if (i == j) continue;  // No autapses
                if (random.nextDouble() < CONNECTION_PROBABILITY) {
                    double baseWeight = isExcitatory ? EXCITATORY_WEIGHT : INHIBITORY_WEIGHT;
                    double weight = baseWeight * (0.5 + random.nextDouble());  // Variability
                    Synapse.SynapseType synType = isExcitatory
                            ? Synapse.SynapseType.EXCITATORY
                            : Synapse.SynapseType.INHIBITORY;
                    synapses.add(new Synapse(i, j, weight, synType));
                }
            }
        }

        this.neuralNetwork = new NeuralNetwork(neurons, synapses);
    }

    public void updateNetwork(double dt) {
        if (neuralNetwork != null) {
            neuralNetwork.step(dt);
        }
    }

    public List<Neuron> getNetworkState() {
        if (neuralNetwork != null) {
            return neuralNetwork.getNeurons();
        }
        return new ArrayList<>();
    }

    public String inferThought() {
        if (neuralNetwork == null) {
            return "Neural network not initialized.";
        }

        List<Neuron> neurons = neuralNetwork.getNeurons();
        long activeCount = neurons.stream().filter(Neuron::isFired).count();
        double activityLevel = (double) activeCount / neurons.size();

        if (activityLevel < 0.01) {
            return "Silent / Sleeping";
        } else if (activityLevel < 0.05) {
            return "Calm / Resting";
        } else if (activityLevel < 0.15) {
            return "Alert / Processing";
        } else if (activityLevel < 0.30) {
            return "Excited / Active Thought";
        } else {
            return "Hyperactive / Seizure";
        }
    }

    public void modulateSynapticWeights(String target, double factor) {
        if (neuralNetwork == null) return;
        for (var synapse : neuralNetwork.getSynapses()) {
            boolean match = switch (target.toLowerCase()) {
                case "excitatory" -> synapse.getSynapseType() == org.example.model.Synapse.SynapseType.EXCITATORY;
                case "inhibitory" -> synapse.getSynapseType() == org.example.model.Synapse.SynapseType.INHIBITORY;
                default -> true;
            };
            if (match) {
                synapse.modulateWeight(factor);
            }
        }
    }

    public void stimulateNetwork(String prompt) {
        if (neuralNetwork == null) return;
        List<Neuron> neurons = neuralNetwork.getNeurons();
        Random rng = new Random();

        if (prompt == null) prompt = "";
        String action = prompt.toLowerCase().trim();

        // Map frontend states to biophysical manipulations
        if (action.contains("silent") || action.contains("sleeping")) {
            // Deep inhibition: Hyperpolarize strongly
            for (Neuron n : neurons) {
                n.setMembranePotential(RESTING_POTENTIAL - 15.0);
            }
        } else if (action.contains("calm") || action.contains("resting")) {
            // Mild inhibition: Reset to resting potential
            for (Neuron n : neurons) {
                n.setMembranePotential(RESTING_POTENTIAL);
            }
        } else if (action.contains("alert") || action.contains("processing")) {
            // Attention: Stimulate 10% of neurons to threshold
            for (Neuron n : neurons) {
                if (rng.nextDouble() < 0.10) {
                    n.setMembranePotential(n.getThreshold() + 2.0);
                } else {
                    // Slight noise for others
                    n.setMembranePotential(RESTING_POTENTIAL + rng.nextGaussian());
                }
            }
        } else if (action.contains("excited") || action.contains("active")) {
            // Excitation: Stimulate 30% of neurons
            for (Neuron n : neurons) {
                if (rng.nextDouble() < 0.30) {
                    n.setMembranePotential(n.getThreshold() + 5.0);
                }
            }
        } else if (action.contains("hyperactive") || action.contains("seizure")) {
            // Seizure: Synchronous discharge of 80% of neurons
            for (Neuron n : neurons) {
                if (rng.nextDouble() < 0.80) {
                    n.setMembranePotential(n.getThreshold() + 10.0);
                }
            }
        } else {
            // Unknown prompt: Associative stimulus based on hash
            int seed = prompt.hashCode();
            Random stimulusRng = new Random(seed);
            for (Neuron n : neurons) {
                if (stimulusRng.nextDouble() < 0.10) {
                    n.setMembranePotential(n.getThreshold() + 2.0);
                }
            }
        }
    }
}
