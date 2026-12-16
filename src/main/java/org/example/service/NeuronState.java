package org.example.service;

import org.example.model.Neuron;

/**
 * Snapshot imutável de um neurônio para a API.
 *
 * O GET /brain/state serializava a lista viva de Neuron enquanto o
 * scheduler mutava os mesmos objetos em outra thread (leituras
 * rasgadas). Agora o service copia os valores sob o lock e o
 * controller serializa esta cópia. Os nomes dos campos são os mesmos
 * que os getters de Neuron expunham, então o JSON não muda.
 */
public record NeuronState(
        int id,
        double membranePotential,
        double threshold,
        double restingPotential,
        boolean fired,
        boolean spikedThisStep,
        double lastSpikeTime,
        double timeSinceLastSpike,
        Neuron.NeuronType type,
        double gateM,
        double gateH,
        double gateN,
        double adaptation) {

    static NeuronState from(Neuron neuron) {
        return new NeuronState(
                neuron.getId(),
                neuron.getMembranePotential(),
                neuron.getThreshold(),
                neuron.getRestingPotential(),
                neuron.isFired(),
                neuron.isSpikedThisStep(),
                neuron.getLastSpikeTime(),
                neuron.getTimeSinceLastSpike(),
                neuron.getType(),
                neuron.getGateM(),
                neuron.getGateH(),
                neuron.getGateN(),
                neuron.getAdaptation());
    }
}
