package org.example.model;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Neural network with Hodgkin-Huxley neurons, conductance-based synapses,
 * STDP learning, and Tsodyks-Markram short-term plasticity.
 *
 * ═══════════════════════════════════════════════════════════════
 * NETWORK STEP PIPELINE (per dt):
 *
 *   1. Recover short-term plasticity (facilitation/depression)
 *   2. Decay all synaptic conductances  g(t+dt) = g(t)·e^(−dt/τ)
 *   3. Process presynaptic spikes → increment conductances
 *   4. Compute total synaptic current per neuron:
 *        I_syn_j = Σ_i  g_ij(t) · (E_rev_ij − V_j)
 *   5. Integrate Hodgkin-Huxley ODEs with RK4
 *   6. Apply STDP for recently active neuron pairs
 * ═══════════════════════════════════════════════════════════════
 */
public class NeuralNetwork {

    private final List<Neuron> neurons;
    private final List<Synapse> synapses;
    private final Map<Integer, Neuron> neuronMap;

    // Adjacency indexes for O(1) lookup
    private final Map<Integer, List<Synapse>> outgoingSynapses;
    private final Map<Integer, List<Synapse>> incomingSynapses;

    private double globalTime = 0.0;

    public NeuralNetwork(List<Neuron> neurons, List<Synapse> synapses) {
        this.neurons = neurons;
        this.synapses = synapses;
        this.neuronMap = neurons.stream()
                .collect(Collectors.toMap(Neuron::getId, n -> n));

        this.outgoingSynapses = synapses.stream()
                .collect(Collectors.groupingBy(Synapse::getSourceNeuronId));
        this.incomingSynapses = synapses.stream()
                .collect(Collectors.groupingBy(Synapse::getTargetNeuronId));
    }

    /**
     * Advance the entire network by one integration step dt (ms).
     */
    public void step(double dt) {
        globalTime += dt;

        // 1. Recover short-term plasticity variables
        for (Synapse synapse : synapses) {
            synapse.recoverPlasticity(dt);
        }

        // 2. Decay all synaptic conductances
        for (Synapse synapse : synapses) {
            synapse.updateConductance(dt);
        }

        // 3. Process spikes → activate outgoing synapses
        for (Neuron neuron : neurons) {
            if (neuron.isFired()) {
                List<Synapse> outgoing = outgoingSynapses.getOrDefault(
                        neuron.getId(), Collections.emptyList());
                for (Synapse synapse : outgoing) {
                    synapse.onPresynapticSpike();
                }
            }
        }

        // 4 & 5. Compute synaptic current and integrate H-H
        for (Neuron neuron : neurons) {
            double totalSynapticCurrent = 0.0;
            List<Synapse> incoming = incomingSynapses.getOrDefault(
                    neuron.getId(), Collections.emptyList());
            for (Synapse synapse : incoming) {
                totalSynapticCurrent += synapse.computeCurrent(
                        neuron.getMembranePotential());
            }
            neuron.update(totalSynapticCurrent, dt, globalTime);
        }

        // 6. Apply STDP
        applySTDP();
    }

    /**
     * Apply STDP for all synapse pairs where both pre and post
     * neurons spiked within the plasticity time window (50 ms).
     */
    private void applySTDP() {
        double stdpWindow = 50.0;
        for (Synapse synapse : synapses) {
            Neuron pre = neuronMap.get(synapse.getSourceNeuronId());
            Neuron post = neuronMap.get(synapse.getTargetNeuronId());
            if (pre == null || post == null) continue;

            double preSpikeTime = pre.getLastSpikeTime();
            double postSpikeTime = post.getLastSpikeTime();

            if (preSpikeTime >= 0 && postSpikeTime >= 0) {
                double deltaT = Math.abs(postSpikeTime - preSpikeTime);
                if (deltaT < stdpWindow && (pre.isFired() || post.isFired())) {
                    synapse.applySTDP(preSpikeTime, postSpikeTime);
                }
            }
        }
    }

    // ================================================================
    // Getters
    // ================================================================

    public List<Neuron> getNeurons()   { return neurons; }
    public List<Synapse> getSynapses() { return synapses; }
    public double getGlobalTime()      { return globalTime; }
}
