package org.example.model;

/**
 * Hodgkin-Huxley neuron model (1952, Nobel Prize in Physiology).
 *
 * Simulates the biophysics of action potential generation through
 * voltage-gated ion channels in the neuronal membrane.
 *
 * ═══════════════════════════════════════════════════════════════
 * MEMBRANE EQUATION:
 *   C_m · dV/dt = −I_Na − I_K − I_L + I_syn − w + I_noise
 *
 * ION CHANNEL CURRENTS:
 *   I_Na = g_Na · m³ · h · (V − E_Na)     Sodium (depolarizing)
 *   I_K  = g_K  · n⁴ · (V − E_K)          Potassium (repolarizing)
 *   I_L  = g_L  · (V − E_L)               Leak (stabilizing)
 *
 * GATING KINETICS (x ∈ {m, h, n}):
 *   dx/dt = α_x(V)·(1 − x) − β_x(V)·x
 *
 * SPIKE-FREQUENCY ADAPTATION:
 *   dw/dt = (a·(V − E_L) − w) / τ_w
 *   On spike: w → w + b
 * ═══════════════════════════════════════════════════════════════
 *
 * Integration: 4th-order Runge-Kutta (O(dt⁴) accuracy).
 */
public class Neuron {

    private int id;

    // ── Hodgkin-Huxley state variables ──────────────────────────
    private double membranePotential;   // V  (mV)
    private double m;                   // Na⁺ activation gate    [0,1]
    private double h;                   // Na⁺ inactivation gate  [0,1]
    private double n;                   // K⁺  activation gate    [0,1]

    // ── Hodgkin-Huxley biophysical constants ────────────────────
    //    Units: µF/cm², mS/cm², mV
    private static final double C_M  = 1.0;       // Membrane capacitance
    private static final double G_NA = 120.0;     // Max Na⁺ conductance
    private static final double G_K  = 36.0;      // Max K⁺  conductance
    private static final double G_L  = 0.3;       // Leak conductance
    private static final double E_NA = 50.0;      // Na⁺ reversal potential
    private static final double E_K  = -77.0;     // K⁺  reversal potential
    private static final double E_L  = -54.387;   // Leak reversal potential

    // ── Spike-frequency adaptation parameters ───────────────────
    private double w;                              // Adaptation current (µA/cm²)
    private static final double A_ADAPT = 0.02;   // Subthreshold coupling
    private static final double B_ADAPT = 0.2;    // Spike-triggered increment
    private static final double TAU_W   = 100.0;  // Time constant (ms)

    // ── Neuron properties ───────────────────────────────────────
    private final double restingPotential;
    private final double threshold;
    private boolean fired;
    private boolean spikedThisStep;
    private double lastSpikeTime;
    private double timeSinceLastSpike;
    private boolean inSpike;
    private NeuronType type;

    // ── Stochastic background current ───────────────────────────
    private final java.util.Random rng = new java.util.Random();
    private static final double NOISE_AMPLITUDE = 1.5;  // µA/cm²

    // ── Neuron type (Dale's principle) ──────────────────────────
    public enum NeuronType {
        EXCITATORY,
        INHIBITORY
    }

    // ================================================================
    // Constructors
    // ================================================================

    public Neuron(int id, double restingPotential, double threshold) {
        this(id, restingPotential, threshold, NeuronType.EXCITATORY);
    }

    public Neuron(int id, double restingPotential, double threshold, NeuronType type) {
        this.id = id;
        this.restingPotential = restingPotential;
        this.threshold = threshold;
        this.type = type;
        this.membranePotential = restingPotential;
        this.fired = false;
        this.spikedThisStep = false;
        this.lastSpikeTime = -1000.0;
        this.timeSinceLastSpike = 1000.0;
        this.inSpike = false;
        this.w = 0.0;

        // Initialize gating variables to steady-state at V_rest
        //   x_∞(V) = α_x(V) / (α_x(V) + β_x(V))
        this.m = alphaM(restingPotential) / (alphaM(restingPotential) + betaM(restingPotential));
        this.h = alphaH(restingPotential) / (alphaH(restingPotential) + betaH(restingPotential));
        this.n = alphaN(restingPotential) / (alphaN(restingPotential) + betaN(restingPotential));
    }

    // ================================================================
    // Hodgkin-Huxley voltage-dependent rate functions
    //
    // Original formulation with shifted voltage convention:
    //   V = actual membrane potential (mV), not departure from rest.
    // L'Hôpital limits applied where denominators → 0.
    // ================================================================

    /** α_m(V) = 0.1·(V+40) / (1 − exp(−(V+40)/10)) */
    private static double alphaM(double v) {
        double dv = v + 40.0;
        if (Math.abs(dv) < 1e-7) return 1.0;
        return 0.1 * dv / (1.0 - Math.exp(-dv / 10.0));
    }

    /** β_m(V) = 4·exp(−(V+65)/18) */
    private static double betaM(double v) {
        return 4.0 * Math.exp(-(v + 65.0) / 18.0);
    }

    /** α_h(V) = 0.07·exp(−(V+65)/20) */
    private static double alphaH(double v) {
        return 0.07 * Math.exp(-(v + 65.0) / 20.0);
    }

    /** β_h(V) = 1 / (1 + exp(−(V+35)/10)) */
    private static double betaH(double v) {
        return 1.0 / (1.0 + Math.exp(-(v + 35.0) / 10.0));
    }

    /** α_n(V) = 0.01·(V+55) / (1 − exp(−(V+55)/10)) */
    private static double alphaN(double v) {
        double dv = v + 55.0;
        if (Math.abs(dv) < 1e-7) return 0.1;
        return 0.01 * dv / (1.0 - Math.exp(-dv / 10.0));
    }

    /** β_n(V) = 0.125·exp(−(V+65)/80) */
    private static double betaN(double v) {
        return 0.125 * Math.exp(-(v + 65.0) / 80.0);
    }

    // ================================================================
    // Ion channel currents
    // ================================================================

    /** I_Na = g_Na · m³ · h · (V − E_Na) */
    private double iNa(double v, double mG, double hG) {
        return G_NA * mG * mG * mG * hG * (v - E_NA);
    }

    /** I_K = g_K · n⁴ · (V − E_K) */
    private double iK(double v, double nG) {
        return G_K * nG * nG * nG * nG * (v - E_K);
    }

    /** I_L = g_L · (V − E_L) */
    private double iL(double v) {
        return G_L * (v - E_L);
    }

    // ================================================================
    // ODE system derivatives
    // ================================================================

    /** dV/dt = (1/C_m)·(−I_Na − I_K − I_L + I_syn − w + noise) */
    private double dvdt(double v, double mG, double hG, double nG,
                        double iSyn, double wA, double noise) {
        return (1.0 / C_M) * (-iNa(v, mG, hG) - iK(v, nG) - iL(v) + iSyn - wA + noise);
    }

    /** dm/dt = α_m·(1−m) − β_m·m */
    private static double dmdt(double v, double mG) {
        return alphaM(v) * (1.0 - mG) - betaM(v) * mG;
    }

    /** dh/dt = α_h·(1−h) − β_h·h */
    private static double dhdt(double v, double hG) {
        return alphaH(v) * (1.0 - hG) - betaH(v) * hG;
    }

    /** dn/dt = α_n·(1−n) − β_n·n */
    private static double dndt(double v, double nG) {
        return alphaN(v) * (1.0 - nG) - betaN(v) * nG;
    }

    /** dw/dt = (a·(V − E_L) − w) / τ_w */
    private double dwdt(double v, double wA) {
        return (A_ADAPT * (v - E_L) - wA) / TAU_W;
    }

    // ================================================================
    // 4th-order Runge-Kutta integration
    //
    // Solves the coupled ODE system [V, m, h, n, w] with O(dt⁴)
    // accuracy, essential for the stiff H-H dynamics during the
    // rapid Na⁺ channel activation (~0.1 ms timescale).
    // ================================================================

    /**
     * Advance the neuron state by one timestep using RK4 integration.
     *
     * @param synapticCurrent  total conductance-based synaptic input (µA/cm²)
     * @param dt               integration step size (ms)
     * @param globalTime       current simulation time (ms)
     */
    public void update(double synapticCurrent, double dt, double globalTime) {
        double noise = NOISE_AMPLITUDE * rng.nextGaussian();

        double v0 = membranePotential, m0 = m, h0 = h, n0 = n, w0 = w;

        // ── k1 ──
        double kv1 = dvdt(v0, m0, h0, n0, synapticCurrent, w0, noise);
        double km1 = dmdt(v0, m0);
        double kh1 = dhdt(v0, h0);
        double kn1 = dndt(v0, n0);
        double kw1 = dwdt(v0, w0);

        // ── k2 ──
        double v2 = v0 + 0.5 * dt * kv1;
        double m2 = m0 + 0.5 * dt * km1;
        double h2 = h0 + 0.5 * dt * kh1;
        double n2 = n0 + 0.5 * dt * kn1;
        double w2 = w0 + 0.5 * dt * kw1;
        double kv2 = dvdt(v2, m2, h2, n2, synapticCurrent, w2, noise);
        double km2 = dmdt(v2, m2);
        double kh2 = dhdt(v2, h2);
        double kn2 = dndt(v2, n2);
        double kw2 = dwdt(v2, w2);

        // ── k3 ──
        double v3 = v0 + 0.5 * dt * kv2;
        double m3 = m0 + 0.5 * dt * km2;
        double h3 = h0 + 0.5 * dt * kh2;
        double n3 = n0 + 0.5 * dt * kn2;
        double w3 = w0 + 0.5 * dt * kw2;
        double kv3 = dvdt(v3, m3, h3, n3, synapticCurrent, w3, noise);
        double km3 = dmdt(v3, m3);
        double kh3 = dhdt(v3, h3);
        double kn3 = dndt(v3, n3);
        double kw3 = dwdt(v3, w3);

        // ── k4 ──
        double v4 = v0 + dt * kv3;
        double m4 = m0 + dt * km3;
        double h4 = h0 + dt * kh3;
        double n4 = n0 + dt * kn3;
        double w4 = w0 + dt * kw3;
        double kv4 = dvdt(v4, m4, h4, n4, synapticCurrent, w4, noise);
        double km4 = dmdt(v4, m4);
        double kh4 = dhdt(v4, h4);
        double kn4 = dndt(v4, n4);
        double kw4 = dwdt(v4, w4);

        // ── RK4 combination ──
        membranePotential += (dt / 6.0) * (kv1 + 2.0 * kv2 + 2.0 * kv3 + kv4);
        m += (dt / 6.0) * (km1 + 2.0 * km2 + 2.0 * km3 + km4);
        h += (dt / 6.0) * (kh1 + 2.0 * kh2 + 2.0 * kh3 + kh4);
        n += (dt / 6.0) * (kn1 + 2.0 * kn2 + 2.0 * kn3 + kn4);
        w += (dt / 6.0) * (kw1 + 2.0 * kw2 + 2.0 * kw3 + kw4);

        // Clamp gating variables to biophysical range [0, 1]
        m = Math.max(0.0, Math.min(1.0, m));
        h = Math.max(0.0, Math.min(1.0, h));
        n = Math.max(0.0, Math.min(1.0, n));

        // ── Spike detection ──
        // A spike is detected when V crosses 0 mV upward (action potential peak).
        // `fired` is a LEVEL: it stays true for the whole action potential
        // (until V falls below -10 mV) and drives the visual state / API.
        // `spikedThisStep` is an EVENT: true only on the single step where
        // the upward crossing happens. Synapses and STDP must react to the
        // event, otherwise one spike is counted dozens of times.
        timeSinceLastSpike += dt;
        spikedThisStep = false;
        if (!inSpike && membranePotential >= 0.0) {
            fired = true;
            spikedThisStep = true;
            inSpike = true;
            lastSpikeTime = globalTime;
            timeSinceLastSpike = 0.0;
            w += B_ADAPT;   // Adaptation boost on each spike
        } else if (inSpike && membranePotential < -10.0) {
            inSpike = false;
            fired = false;
        } else if (!inSpike) {
            fired = false;
        }
    }

    /** Backward-compatible overload. */
    public void update(double synapticCurrent, double dt) {
        update(synapticCurrent, dt, 0.0);
    }

    // ================================================================
    // Getters — API-compatible (id, membranePotential, threshold,
    //           restingPotential, fired) plus new biophysical fields.
    // ================================================================

    public int getId()                    { return id; }
    public double getMembranePotential()  { return membranePotential; }
    public double getThreshold()          { return threshold; }
    public double getRestingPotential()   { return restingPotential; }
    public boolean isFired()              { return fired; }
    /** True only on the step where the spike started (edge, not level). */
    public boolean isSpikedThisStep()     { return spikedThisStep; }
    public double getLastSpikeTime()      { return lastSpikeTime; }
    public double getTimeSinceLastSpike() { return timeSinceLastSpike; }
    public NeuronType getType()           { return type; }
    public double getGateM()              { return m; }
    public double getGateH()              { return h; }
    public double getGateN()              { return n; }
    public double getAdaptation()         { return w; }

    public void setMembranePotential(double membranePotential) {
        this.membranePotential = membranePotential;
    }
}
