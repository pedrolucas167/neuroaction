package org.example.controller;

import org.example.service.NeuronState;
import org.example.service.NeuralNetworkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/brain")
@CrossOrigin(origins = "*")
public class BrainController {

    private final NeuralNetworkService neuralNetworkService;

    @Autowired
    public BrainController(NeuralNetworkService neuralNetworkService) {
        this.neuralNetworkService = neuralNetworkService;
    }

    @GetMapping("/state")
    public List<NeuronState> getBrainState() {
        return neuralNetworkService.getNetworkState();
    }

    @GetMapping("/thought")
    public ThoughtResponse inferThought() {
        String thought = neuralNetworkService.inferThought();
        return new ThoughtResponse(thought);
    }

    @PostMapping("/thought")
    public ThoughtResponse stimulateBrain(@RequestBody StimulusRequest stimulus) {
        // Estímulo, propagação curta com dt=0,025 ms e inferência,
        // atomicamente no service (antes: 50 passos de 1 ms, dt 40x
        // maior que o permitido pelo modelo, sem sincronização).
        String newThought = neuralNetworkService.stimulateAndInferThought(stimulus.getThought());
        return new ThoughtResponse(newThought);
    }
}
