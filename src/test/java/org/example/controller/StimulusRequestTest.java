package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Contrato do POST /brain/thought: o frontend envia { "thought": ... }.
 * Antes o backend esperava "prompt", o valor chegava null e trocar o
 * estado mental no HUD nunca funcionava.
 */
class StimulusRequestTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void aceitaThoughtComoEnviadoPeloFrontend() throws Exception {
        StimulusRequest request = mapper.readValue(
                "{\"thought\":\"alerta\"}", StimulusRequest.class);
        assertEquals("alerta", request.getThought());
    }

    @Test
    void aceitaPromptComoAliasLegado() throws Exception {
        StimulusRequest request = mapper.readValue(
                "{\"prompt\":\"calmo\"}", StimulusRequest.class);
        assertEquals("calmo", request.getThought());
    }
}
