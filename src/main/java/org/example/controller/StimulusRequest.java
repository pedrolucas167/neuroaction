package org.example.controller;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * Corpo do POST /brain/thought.
 *
 * O frontend envia { "thought": "..." } — mesmo nome do endpoint e do campo
 * da resposta (ThoughtResponse.thought). O nome antigo, "prompt", continua
 * aceito como alias para não quebrar clientes que já o usavam.
 */
public class StimulusRequest {

    @JsonAlias("prompt")
    private String thought;

    public StimulusRequest() {
    }

    public StimulusRequest(String thought) {
        this.thought = thought;
    }

    public String getThought() {
        return thought;
    }

    public void setThought(String thought) {
        this.thought = thought;
    }
}
