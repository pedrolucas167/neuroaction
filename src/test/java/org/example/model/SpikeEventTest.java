package org.example.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Spike é evento, não nível: `fired` fica true durante todo o potencial
 * de ação (uso visual/API), mas sinapses e STDP devem reagir uma única
 * vez por spike, via `spikedThisStep`.
 */
class SpikeEventTest {

    private static final double DT = 0.025;

    @Test
    void eventoDeSpikeDisparaUmaVezPorPotencialDeAcao() {
        Neuron neuron = new Neuron(0, -65.0, -55.0);
        int eventos = 0;
        int passosEmSpike = 0;
        // Corrente constante forte: disparo repetitivo por 200 ms biológicos.
        for (int i = 0; i < 8000; i++) {
            neuron.update(10.0, DT, i * DT);
            if (neuron.isSpikedThisStep()) eventos++;
            if (neuron.isFired()) passosEmSpike++;
        }
        assertTrue(eventos >= 5, "esperava vários spikes, foram " + eventos);
        // Cada spike dura dezenas de sub-passos com fired=true; se o evento
        // fosse o nível, os dois números seriam iguais.
        assertTrue(passosEmSpike > eventos * 5,
                "fired (nível) deveria durar muito mais que o evento: "
                        + passosEmSpike + " passos vs " + eventos + " eventos");
    }

    @Test
    void redeInjetaCondutanciaUmaUnicaVezPorSpike() {
        Neuron pre = new Neuron(0, -65.0, -55.0);
        Neuron post = new Neuron(1, -65.0, -55.0);
        Synapse synapse = new Synapse(0, 1, 0.15);
        NeuralNetwork network = new NeuralNetwork(List.of(pre, post), List.of(synapse));

        // Força o pré-sináptico acima de 0 mV: o próximo passo detecta o
        // cruzamento (evento) e o passo seguinte entrega o spike à sinapse.
        pre.setMembranePotential(20.0);
        network.step(DT);
        assertTrue(pre.isSpikedThisStep(), "cruzamento deveria gerar o evento");
        assertEquals(0.0, synapse.getConductance(), 1e-12);

        network.step(DT);
        double aposEntrega = synapse.getConductance();
        assertTrue(aposEntrega > 0.0, "spike deveria injetar condutância");

        // Enquanto o potencial de ação continua (fired=true), nenhum novo
        // evento pode reinjetar: a condutância só decai exponencialmente.
        network.step(DT);
        double esperado = aposEntrega * Math.exp(-DT / 5.0); // tau AMPA = 5 ms
        assertEquals(esperado, synapse.getConductance(), 1e-9,
                "condutância deveria apenas decair, sem nova injeção");
    }
}
