package org.example.controller;

public class StimulusRequest {
    private String prompt;

    public StimulusRequest() {
    }

    public StimulusRequest(String prompt) {
        this.prompt = prompt;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }
}
