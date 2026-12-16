package org.example.service;

import org.example.model.NeuralNetwork;
import org.example.model.Neuron;
import org.example.model.Synapse;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.locks.ReentrantLock;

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

    /**
     * Passo de integração (ms). O modelo Hodgkin-Huxley exige
     * dt <= 0,025 ms; scheduler e estímulo usam este mesmo valor.
     */
    public static final double DT_MS = 0.025;

    /**
     * Sub-passos de propagação após um estímulo: 80 x 0,025 = 2 ms
     * biológicos, o bastante para os neurônios estimulados dispararem
     * antes da inferência. Avançar os 50 ms antigos no dt correto
     * seriam 2.000 sub-passos segurando o lock (segundos de CPU com
     * ~50 mil sinapses); o restante da propagação fica com o scheduler.
     */
    private static final int STIMULUS_PROPAGATION_STEPS = 80;

    /**
     * Serializa todo o acesso à rede: scheduler, GET /state,
     * GET /thought e POST /thought rodam em threads diferentes sobre
     * o mesmo estado mutável. Um lock simples basta nesta escala e
     * mantém cada operação (tick, snapshot, estímulo+inferência)
     * atômica em relação às outras.
     */
    private final ReentrantLock networkLock = new ReentrantLock();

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
        networkLock.lock();
        try {
            if (neuralNetwork != null) {
                neuralNetwork.step(dt);
            }
        } finally {
            networkLock.unlock();
        }
    }

    /** Avança vários sub-passos de DT_MS sob uma única aquisição do lock (um tick do scheduler). */
    public void advanceSteps(int steps) {
        networkLock.lock();
        try {
            if (neuralNetwork != null) {
                for (int i = 0; i < steps; i++) {
                    neuralNetwork.step(DT_MS);
                }
            }
        } finally {
            networkLock.unlock();
        }
    }

    /** Snapshot consistente da rede, copiado sob o lock. */
    public List<NeuronState> getNetworkState() {
        networkLock.lock();
        try {
            if (neuralNetwork == null) {
                return new ArrayList<>();
            }
            List<NeuronState> snapshot = new ArrayList<>(neuralNetwork.getNeurons().size());
            for (Neuron neuron : neuralNetwork.getNeurons()) {
                snapshot.add(NeuronState.from(neuron));
            }
            return snapshot;
        } finally {
            networkLock.unlock();
        }
    }

    public String inferThought() {
        networkLock.lock();
        try {
            return inferThoughtLocked();
        } finally {
            networkLock.unlock();
        }
    }

    /**
     * Estímulo + propagação curta + inferência, atomicamente e com o
     * dt correto do modelo. Substitui o avanço de 50 passos de 1 ms
     * que o controller fazia (dt 40x maior que o permitido).
     */
    public String stimulateAndInferThought(String thought) {
        networkLock.lock();
        try {
            stimulateNetworkLocked(thought);
            if (neuralNetwork != null) {
                for (int i = 0; i < STIMULUS_PROPAGATION_STEPS; i++) {
                    neuralNetwork.step(DT_MS);
                }
            }
            return inferThoughtLocked();
        } finally {
            networkLock.unlock();
        }
    }

    private String inferThoughtLocked() {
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

    public void stimulateNetwork(String prompt) {
        networkLock.lock();
        try {
            stimulateNetworkLocked(prompt);
        } finally {
            networkLock.unlock();
        }
    }

    private void stimulateNetworkLocked(String prompt) {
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
