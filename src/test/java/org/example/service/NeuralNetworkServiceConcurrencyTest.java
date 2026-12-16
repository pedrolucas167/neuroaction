package org.example.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Concorrência e dt do estímulo: o POST /thought não pode quebrar a
 * rede (antes avançava com dt=1 ms) e scheduler/GET/POST concorrentes
 * não podem gerar exceção nem snapshot rasgado.
 */
class NeuralNetworkServiceConcurrencyTest {

    private NeuralNetworkService newService() {
        NeuralNetworkService service = new NeuralNetworkService();
        service.init();
        return service;
    }

    private void assertStateSane(List<NeuronState> state) {
        assertEquals(1000, state.size());
        for (NeuronState neuron : state) {
            double v = neuron.membranePotential();
            assertFalse(Double.isNaN(v), "potencial NaN no neurônio " + neuron.id());
            assertTrue(v > -120.0 && v < 80.0,
                    "potencial fora da faixa plausível: " + v + " no neurônio " + neuron.id());
        }
    }

    @Test
    void estimuloPropagaComDtCorretoSemQuebrarARede() {
        NeuralNetworkService service = newService();

        String thought = service.stimulateAndInferThought("hyperactive");
        assertTrue(thought != null && !thought.isBlank());
        assertStateSane(service.getNetworkState());

        service.stimulateAndInferThought("silent");
        assertStateSane(service.getNetworkState());
    }

    @Test
    void acessoConcorrenteNaoGeraExcecaoNemSnapshotRasgado() throws Exception {
        NeuralNetworkService service = newService();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            // Scheduler: ticks de 40 sub-passos.
            Future<?> scheduler = pool.submit(() -> {
                for (int i = 0; i < 10; i++) {
                    service.advanceSteps(40);
                }
            });
            // GET /state + GET /thought em loop.
            Future<?> reader = pool.submit(() -> {
                for (int i = 0; i < 50; i++) {
                    assertStateSane(service.getNetworkState());
                    service.inferThought();
                }
            });
            // POST /thought concorrente.
            Future<?> poster = pool.submit(() -> {
                for (int i = 0; i < 5; i++) {
                    service.stimulateAndInferThought(i % 2 == 0 ? "alert" : "calm");
                }
            });

            scheduler.get(120, TimeUnit.SECONDS);
            reader.get(120, TimeUnit.SECONDS);
            poster.get(120, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertStateSane(service.getNetworkState());
    }
}
