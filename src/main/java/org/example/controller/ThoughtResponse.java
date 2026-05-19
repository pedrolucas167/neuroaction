package org.example.controller;

public class ThoughtResponse {
    private String thought;

    public ThoughtResponse(String thought) {
        this.thought = thought;
    }

    public String getThought() {
        return thought;
    }

    public void setThought(String thought) {
        this.thought = thought;
    }
}
