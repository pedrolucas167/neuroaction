package org.example.model;

/**
 * Conductance-based synapse with biophysical plasticity mechanisms.
 *
 * ═══════════════════════════════════════════════════════════════
 * SYNAPTIC CURRENT (conductance-based):
 *   I_syn = g(t) · (E_rev − V_post)
 *   dg/dt = −g / τ_syn          (exponential decay)
 *   On presynaptic spike: g += w · u · x
 *
 * SHORT-TERM PLASTICITY (Tsodyks-Markram, 1997):
 *   du/dt = −u / τ_f                        Facilitation recovery
 *   dx/dt = (1 − x) / τ_d                   Depression recovery
 *   On presynaptic spike:
 *     u → u + U·(1 − u)                     Facilitation step
 *     Δg = w · u · x                        Effective transmission
 *     x → x − u·x                           Depression step
 *
 * SPIKE-TIMING-DEPENDENT PLASTICITY (Bi & Poo, 1998):
 *   Δt = t_post − t_pre
 *   Δt > 0 → Δw = +A⁺ · exp(−Δt/τ⁺)       Potentiation (LTP)
 *   Δt < 0 → Δw = −A⁻ · exp(+Δt/τ⁻)       Depression   (LTD)
 * ═══════════════════════════════════════════════════════════════
 */
public class Synapse {

    private int sourceNeuronId;
    private int targetNeuronId;

    // ── Synaptic weight (mS/cm²) ───────────────────────────────
    private double weight;
    private static final double W_MAX = 10.0;
    private static final double W_MIN = 0.0;

    // ── Conductance dynamics ────────────────────────────────────
    private double conductance;             // g(t) — current conductance
    private final double tauSyn;            // τ_syn — decay time constant (ms)
    private final double reversalPotential; // E_rev (mV)

    // ── Synapse type ────────────────────────────────────────────
    public enum SynapseType {
        EXCITATORY,    // E_rev =   0 mV  (AMPA/NMDA-like glutamatergic)
        INHIBITORY     // E_rev = −80 mV  (GABA_A-like GABAergic)
    }
    private final SynapseType synapseType;

    // ── STDP parameters (Bi & Poo, 1998) ────────────────────────
    private static final double A_PLUS   = 0.005;   // LTP amplitude
    private static final double A_MINUS  = 0.005;   // LTD amplitude
    private static final double TAU_PLUS = 20.0;    // LTP time window (ms)
    private static final double TAU_MINUS = 20.0;   // LTD time window (ms)

    // ── Short-term plasticity (Tsodyks-Markram, 1997) ───────────
    private double u;           // Utilization (facilitation variable)
    private double x;           // Available resources (depression variable)
    private final double tauF;  // Facilitation recovery time (ms)
    private final double tauD;  // Depression recovery time (ms)
    private final double U;     // Baseline release probability

    // ── Axonal conduction delay ─────────────────────────────────
    private final double delay; // (ms)

    // ================================================================
    // Constructors
    // ================================================================

    /**
     * Full biophysical constructor.
     *
     * @param sourceNeuronId  presynaptic neuron ID
     * @param targetNeuronId  postsynaptic neuron ID
     * @param weight          synaptic weight (mS/cm²)
     * @param type            EXCITATORY or INHIBITORY
     */
    public Synapse(int sourceNeuronId, int targetNeuronId, double weight, SynapseType type) {
        this.sourceNeuronId = sourceNeuronId;
        this.targetNeuronId = targetNeuronId;
        this.weight = weight;
        this.synapseType = type;
        this.conductance = 0.0;

        if (type == SynapseType.EXCITATORY) {
            this.tauSyn = 5.0;               // AMPA-like fast decay
            this.reversalPotential = 0.0;    // Excitatory reversal
            this.tauF = 20.0;                // Short facilitation
            this.tauD = 800.0;               // Slow depression
            this.U = 0.5;                    // Moderate release probability
        } else {
            this.tauSyn = 10.0;              // GABA_A-like slower decay
            this.reversalPotential = -80.0;  // Inhibitory reversal
            this.tauF = 20.0;
            this.tauD = 800.0;
            this.U = 0.25;                   // Lower release probability
        }

        this.u = U;
        this.x = 1.0;
        this.delay = 1.0 + Math.random() * 2.0;  // 1–3 ms random axonal delay
    }

    /** Backward-compatible constructor (defaults to excitatory). */
    public Synapse(int sourceNeuronId, int targetNeuronId, double weight) {
        this(sourceNeuronId, targetNeuronId, weight, SynapseType.EXCITATORY);
    }

    // ================================================================
    // Conductance dynamics
    // ================================================================

    /**
     * Exponential decay of synaptic conductance.
     * Exact solution: g(t+dt) = g(t) · exp(−dt/τ)
     */
    public void updateConductance(double dt) {
        conductance *= Math.exp(-dt / tauSyn);
    }

    /**
     * Called on presynaptic spike.
     * Applies Tsodyks-Markram short-term plasticity before
     * incrementing conductance.
     */
    public void onPresynapticSpike() {
        // Facilitation: u → u + U·(1−u)
        u += U * (1.0 - u);
        // Effective transmission modulated by STP
        double effectiveWeight = weight * u * x;
        conductance += Math.max(0.0, effectiveWeight);
        // Depression: x → x − u·x
        x -= u * x;
        x = Math.max(0.0, x);
    }

    /**
     * Recover short-term plasticity variables between spikes.
     *   du/dt = −u / τ_f
     *   dx/dt = (1 − x) / τ_d
     */
    public void recoverPlasticity(double dt) {
        u += dt * (-u / tauF);
        u = Math.max(0.0, Math.min(1.0, u));
        x += dt * ((1.0 - x) / tauD);
        x = Math.max(0.0, Math.min(1.0, x));
    }

    /**
     * Compute synaptic current using conductance model.
     * I_syn = g(t) · (E_rev − V_post)
     * Sign convention: positive current depolarizes postsynaptic neuron.
     */
    public double computeCurrent(double postsynapticVoltage) {
        return conductance * (reversalPotential - postsynapticVoltage);
    }

    // ================================================================
    // STDP — Spike-Timing-Dependent Plasticity
    // ================================================================

    /**
     * Apply STDP weight update based on relative spike timing.
     *
     * @param preSpikeTime  time of presynaptic spike (ms)
     * @param postSpikeTime time of postsynaptic spike (ms)
     */
    public void applySTDP(double preSpikeTime, double postSpikeTime) {
        double deltaT = postSpikeTime - preSpikeTime;
        double deltaW;

        if (deltaT > 0) {
            // Pre before post → Long-Term Potentiation (Hebbian)
            deltaW = A_PLUS * Math.exp(-deltaT / TAU_PLUS);
        } else if (deltaT < 0) {
            // Post before pre → Long-Term Depression (anti-Hebbian)
            deltaW = -A_MINUS * Math.exp(deltaT / TAU_MINUS);
        } else {
            return;
        }

        weight = Math.max(W_MIN, Math.min(W_MAX, weight + deltaW));
    }

    // ================================================================
    // Weight modulation (used by AI service)
    // ================================================================

    /**
     * Multiply synaptic weight by a factor, clamped to [W_MIN, W_MAX].
     */
    public void modulateWeight(double factor) {
        weight = Math.max(W_MIN, Math.min(W_MAX, weight * factor));
    }

    // ================================================================
    // Getters
    // ================================================================

    public int getSourceNeuronId()      { return sourceNeuronId; }
    public int getTargetNeuronId()      { return targetNeuronId; }
    public double getWeight()           { return weight; }
    public double getConductance()      { return conductance; }
    public double getReversalPotential(){ return reversalPotential; }
    public SynapseType getSynapseType() { return synapseType; }
    public double getDelay()            { return delay; }
}
