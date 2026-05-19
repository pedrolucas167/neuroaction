# 🧠 NeuroAction

**Simulação biofísica de rede neural em tempo real**

Uma simulação computacional de um microcircuito cortical com 1000 neurônios,
baseada nas equações de Hodgkin-Huxley (1952), com sinapses de condutância,
plasticidade sináptica (STDP) e visualização 3D interativa.

> _"O cérebro é o único órgão que tenta entender a si mesmo."_

---

## 📖 Índice

1. [Como o Cérebro Funciona](#-como-o-cérebro-funciona)
2. [Do Biológico ao Matemático](#-do-biológico-ao-matemático)
3. [Modelo de Hodgkin-Huxley](#-modelo-de-hodgkin-huxley-1952)
4. [Canais Iônicos e Gates](#-canais-iônicos-e-gates)
5. [O Potencial de Ação](#-o-potencial-de-ação)
6. [Sinapses e Transmissão](#-sinapses-e-transmissão)
7. [Plasticidade Sináptica](#-plasticidade-sináptica)
8. [Arquitetura da Rede](#-arquitetura-da-rede)
9. [Métodos Numéricos](#-métodos-numéricos)
10. [Stack Tecnológica](#-stack-tecnológica)
11. [Como Rodar](#-como-rodar)

---

## 🧬 Como o Cérebro Funciona

O cérebro humano contém aproximadamente **86 bilhões de neurônios**, cada um
conectado a outros milhares por meio de **sinapses** — totalizando cerca de
**100 trilhões de conexões**. Toda percepção, pensamento e ação emerge da
atividade elétrica e química dessas células.

### O Neurônio Biológico

Um neurônio é uma célula eletricamente excitável composta por:

```
                    Dendritos (recebem sinais)
                         │
                         ▼
    ┌─────────────────────────────────────┐
    │           CORPO CELULAR             │
    │         (Soma / Núcleo)             │
    │                                     │
    │   Integra sinais elétricos de       │
    │   milhares de sinapses              │
    └──────────────┬──────────────────────┘
                   │
                   ▼
    ╔═════════════════════════════════════╗
    ║            AXÔNIO                   ║
    ║  Transmite o sinal elétrico         ║
    ║  (potencial de ação) a longas       ║
    ║  distâncias — até 1 metro           ║
    ╚══════════════┬══════════════════════╝
                   │
                   ▼
             Terminais Sinápticos
          (liberam neurotransmissores)
```

### A Membrana Celular — Uma Bateria Biológica

A membrana do neurônio separa dois meios com concentrações iônicas diferentes:

| Íon   | Dentro da célula | Fora da célula | Papel                    |
|-------|------------------|----------------|--------------------------|
| K⁺    | Alta (140 mM)    | Baixa (5 mM)   | Mantém potencial negativo|
| Na⁺   | Baixa (15 mM)    | Alta (145 mM)  | Gera o disparo           |
| Cl⁻   | Baixa (10 mM)    | Alta (110 mM)  | Inibição                 |
| Ca²⁺  | Muito baixa      | Alta (2 mM)    | Sinalização interna      |

Essa diferença de concentração cria um **potencial elétrico** através da
membrana. Em repouso, o interior da célula está a aproximadamente **−65 mV**
em relação ao exterior — é o **potencial de repouso**.

### Canais Iônicos — As Comportas

A membrana possui **canais iônicos** — proteínas que abrem e fecham em
resposta à voltagem, permitindo a passagem seletiva de íons:

```
    FECHADO                    ABERTO

    ██████████                ██    ██
    ██      ██                ██    ██
    ██  ██  ██    ──────►     ██    ██
    ██  ██  ██   (voltagem)   ██    ██
    ██      ██                ██    ██
    ██████████                ██    ██
                              
    Nenhum íon                Na⁺ entra
    passa                     na célula
```

- **Canal de Na⁺**: Abre rapidamente quando a membrana despolariza → entrada
  maciça de Na⁺ → mais despolarização (feedback positivo)
- **Canal de K⁺**: Abre mais lentamente → saída de K⁺ → repolarização
- **Canal de Leak**: Sempre parcialmente aberto → estabilização

### O Ciclo do Potencial de Ação

Quando a soma dos sinais recebidos ultrapassa o **limiar** (~−55 mV),
ocorre um **potencial de ação** — um pulso elétrico de ~1 ms:

```
    Potencial de Membrana (mV)
         │
    +40  │          ╱╲          ← Pico (Na⁺ inunda a célula)
         │         ╱  ╲
    +20  │        ╱    ╲
         │       ╱      ╲
      0  │      ╱        ╲
         │     ╱          ╲
   -20   │    ╱            ╲
         │   ╱              ╲
   -40   │  ╱                ╲     ← Repolarização (K⁺ sai)
         │ ╱                  ╲
   -55   │╱────────            ╲   ← Limiar
         │ Repouso              ╲──── Hiperpolarização
   -65   │─────────              ───── Repouso restaurado
         │
   -77   │                         ← Potencial de K⁺ (mínimo)
         └──────────────────────────── Tempo (ms)
              0    0.5   1.0   1.5   2.0
```

**Fases:**
1. **Repouso** (−65 mV): Canais fechados, equilíbrio eletroquímico
2. **Despolarização**: Canais Na⁺ abrem → V dispara para +40 mV
3. **Repolarização**: Canais Na⁺ inativam, canais K⁺ abrem → V cai
4. **Hiperpolarização**: Excesso de K⁺ saindo → V vai abaixo do repouso
5. **Recuperação**: Bombas Na⁺/K⁺ restauram concentrações

---

## 🔬 Do Biológico ao Matemático

### A Analogia do Circuito Elétrico

Hodgkin e Huxley (Prêmio Nobel, 1963) perceberam que a membrana pode ser
modelada como um **circuito elétrico RC** com condutâncias variáveis:

```
                    Exterior (0 mV)
                         │
            ┌────────────┼────────────┬────────────┐
            │            │            │            │
         ┌──┴──┐      ┌──┴──┐     ┌──┴──┐      ┌──┴──┐
         │     │      │     │     │     │      │     │
         │g_Na │      │g_K  │     │g_L  │      │C_m  │
         │m³·h │      │n⁴   │     │     │      │     │
         │     │      │     │     │     │      │     │
         └──┬──┘      └──┬──┘     └──┬──┘      └──┬──┘
            │            │            │            │
         ┌──┴──┐      ┌──┴──┐     ┌──┴──┐         │
         │E_Na │      │E_K  │     │E_L  │         │
         │+50  │      │-77  │     │-54.4│         │
         └──┬──┘      └──┬──┘     └──┬──┘         │
            │            │            │            │
            └────────────┴────────────┴────────────┘
                         │
                    Interior (V_m)
```

Cada componente:
- **C_m** = Capacitância da membrana (1 µF/cm²) — armazena carga
- **g_Na, g_K** = Condutâncias variáveis — controladas por gates
- **g_L** = Condutância de leak — sempre aberta
- **E_Na, E_K, E_L** = Potenciais de reversão (baterias de Nernst)

---

## ⚡ Modelo de Hodgkin-Huxley (1952)

### A Equação Mestre

A corrente total que flui pela membrana obedece à lei de Kirchhoff:

```
         dV
C_m · ──── = −I_Na − I_K − I_L + I_syn − w + I_noise
         dt
```

Onde cada corrente iônica é o produto de uma **condutância** (que depende da
voltagem) por uma **força motriz** (diferença entre V e o potencial de
reversão do íon):

```
I_Na = g̅_Na · m³ · h · (V − E_Na)     ← Corrente de Sódio
I_K  = g̅_K  · n⁴ · (V − E_K)          ← Corrente de Potássio
I_L  = g̅_L  · (V − E_L)               ← Corrente de Leak
```

### Parâmetros Biofísicos

| Parâmetro | Valor       | Unidade  | Significado Biológico                    |
|-----------|-------------|----------|------------------------------------------|
| C_m       | 1.0         | µF/cm²   | Capacitância — bicamada lipídica         |
| g̅_Na     | 120.0       | mS/cm²   | Condutância máxima do Na⁺                |
| g̅_K      | 36.0        | mS/cm²   | Condutância máxima do K⁺                 |
| g̅_L      | 0.3         | mS/cm²   | Condutância de leak (canais passivos)    |
| E_Na      | +50.0       | mV       | Potencial de Nernst do Na⁺               |
| E_K       | −77.0       | mV       | Potencial de Nernst do K⁺                |
| E_L       | −54.387     | mV       | Potencial de reversão do leak            |

---

## 🚪 Canais Iônicos e Gates

A genialidade de Hodgkin-Huxley foi modelar cada canal iônico com
**variáveis de gate** — partículas fictícias que representam a probabilidade
do canal estar aberto.

### Gate `m` — Ativação do Na⁺ (rápida)

Controla a **abertura** do canal de sódio. Responde rapidamente à
despolarização (~0.1 ms).

```
dm
── = α_m(V) · (1 − m) − β_m(V) · m
dt

         0.1 · (V + 40)
α_m = ─────────────────────
       1 − exp(−(V+40)/10)

β_m = 4 · exp(−(V+65)/18)
```

### Gate `h` — Inativação do Na⁺ (lenta)

Controla o **fechamento** do canal de sódio. Age mais lentamente que `m`,
garantindo que o spike seja breve.

```
dh
── = α_h(V) · (1 − h) − β_h(V) · h
dt

α_h = 0.07 · exp(−(V+65)/20)

              1
β_h = ─────────────────────
       1 + exp(−(V+35)/10)
```

### Gate `n` — Ativação do K⁺ (intermediária)

Controla a **abertura** do canal de potássio. Velocidade intermediária —
abre durante a repolarização.

```
dn
── = α_n(V) · (1 − n) − β_n(V) · n
dt

         0.01 · (V + 55)
α_n = ─────────────────────
       1 − exp(−(V+55)/10)

β_n = 0.125 · exp(−(V+65)/80)
```

### Dinâmica dos Gates Durante um Spike

```
         │  m (Na⁺ ativação)        h (Na⁺ inativação)
    1.0  │    ╱╲                    ╲
         │   ╱  ╲                    ╲
    0.8  │  ╱    ╲                    ╲
         │ ╱      ╲                    ╲────────────
    0.6  │╱        ╲                              recupera lentamente
         │          ╲
    0.4  │           ╲
         │            ╲───────
    0.2  │
         │  n (K⁺ ativação)
    0.0  │───╱╲──────────
         └──────────────────── t (ms)
             0   1   2   3   4

    • m sobe rápido (canal Na⁺ abre)    → despolarização
    • h desce lento (canal Na⁺ fecha)   → encerra o influxo de Na⁺
    • n sobe moderado (canal K⁺ abre)   → repolarização
    • A combinação m³·h cria um pulso breve de condutância Na⁺
```

### Por que m³ e n⁴?

Os expoentes representam o número de **subunidades** que precisam estar
abertas simultaneamente para o canal conduzir:

- **m³**: Canal de Na⁺ tem 3 subunidades de ativação
- **n⁴**: Canal de K⁺ tem 4 subunidades de ativação
- **h**: 1 partícula de inativação (portão lento)

A condutância efetiva do Na⁺ em qualquer instante é:

```
g_Na(t) = g̅_Na · [m(t)]³ · h(t)
```

Isso cria a dinâmica característica: ativação rápida (m sobe) seguida de
inativação lenta (h desce) = pulso breve e auto-terminante.

---

## ⚡ O Potencial de Ação

### Sequência de Eventos (no código)

```
1. V em repouso (~-65 mV)
   → m baixo, h alto, n baixo
   → g_Na ≈ 0, g_K ≈ 0

2. Corrente sináptica chega (I_syn > 0)
   → V começa a subir

3. V atinge ~-55 mV (limiar)
   → m começa a subir RÁPIDO
   → g_Na = 120 · m³ · h cresce explosivamente
   → I_Na = g_Na · (V - 50) é muito negativa (entrada de Na⁺)
   → V dispara para +40 mV               ← FEEDBACK POSITIVO

4. No pico (+40 mV):
   → h começa a cair (inativação lenta do Na⁺)
   → n começa a subir (ativação do K⁺)
   → g_K = 36 · n⁴ cresce
   → I_K = g_K · (V - (-77)) é positiva (saída de K⁺)
   → V começa a cair                     ← REPOLARIZAÇÃO

5. V cai abaixo do repouso (~-77 mV):
   → Hiperpolarização (excesso de K⁺ saindo)
   → h lentamente recupera, n lentamente fecha
   → V retorna a -65 mV                  ← REPOUSO RESTAURADO
```

### Spike-Frequency Adaptation

Neurônios reais não disparam indefinidamente com a mesma frequência.
Uma **corrente de adaptação** `w` reduz progressivamente a excitabilidade:

```
dw       a · (V − E_L) − w
── = ─────────────────────────
dt            τ_w

No spike: w → w + b    (incremento de adaptação)
```

Parâmetros: `a = 0.02`, `b = 0.2`, `τ_w = 100 ms`

Efeito: os primeiros spikes de uma sequência são rápidos, depois a
frequência cai — exatamente como neurônios corticais reais.

---

## 🔗 Sinapses e Transmissão

### Modelo de Condutância

Em vez de injetar corrente diretamente (modelo simplificado), usamos
o modelo **condutância-based** que é biologicamente realista:

```
I_syn = g_syn(t) · (E_rev − V_post)
```

- `g_syn(t)` — condutância sináptica, decai exponencialmente
- `E_rev` — potencial de reversão (depende do tipo de sinapse)
- `V_post` — potencial da membrana pós-sináptica

```
Quando o pré-sináptico dispara:
  g_syn → g_syn + w · u · x

Entre spikes:
  dg/dt = −g / τ_syn    (decaimento exponencial)
```

### Tipos de Sinapse

| Tipo         | Neurotransmissor | E_rev   | τ_syn | Efeito          |
|--------------|------------------|---------|-------|-----------------|
| Excitatória  | Glutamato (AMPA) | 0 mV    | 5 ms  | Despolariza      |
| Inibitória   | GABA (GABA_A)    | −80 mV  | 10 ms | Hiperpolariza    |

**Princípio de Dale**: Cada neurônio libera apenas **um tipo** de
neurotransmissor — 80% são excitatórios, 20% inibitórios.

### Por que Condutância e não Corrente Direta?

O modelo de condutância captura uma propriedade crucial: a corrente sináptica
depende do **estado** do neurônio pós-sináptico.

```
Se V_post = -65 mV (repouso):
  I_exc = g · (0 − (−65)) = +65g    → forte despolarização

Se V_post = -10 mV (quase no pico):
  I_exc = g · (0 − (−10)) = +10g    → efeito muito menor!
```

Isso é chamado **shunting inhibition** e é fundamental para o processamento
cortical real.

---

## 🧪 Plasticidade Sináptica

### Plasticidade de Curto Prazo — Tsodyks-Markram (1997)

Sinapses reais não transmitem com a mesma força em todo spike. O modelo
Tsodyks-Markram captura dois fenômenos:

**Facilitação** — spikes repetidos aumentam a liberação:
```
No spike: u → u + U · (1 − u)
Recuperação: du/dt = −u / τ_f     (τ_f = 20 ms)
```

**Depressão** — recursos sinápticos se esgotam:
```
No spike: x → x − u · x
Recuperação: dx/dt = (1 − x) / τ_d    (τ_d = 800 ms)
```

A transmissão efetiva é: `Δg = w · u · x`

```
    Eficácia sináptica durante trem de spikes:
    
    │  Facilitação dominante        Depressão dominante
    │    (U baixo)                    (U alto)
    │
    │     ╱─╲                       ╲
    │    ╱   ╲                       ╲─╲
    │   ╱     ╲─╲                       ╲─╲
    │  ╱         ╲─╲                       ╲──────
    │ ╱               ╲──
    └───────────────────── spikes →
```

### STDP — Spike-Timing-Dependent Plasticity (Bi & Poo, 1998)

A regra de aprendizado mais importante em neurociência computacional.
O **timing relativo** entre spikes pré e pós-sinápticos determina se
a sinapse fortalece ou enfraquece:

```
    Δw (mudança de peso)
    │
    │  LTP (potenciação)        "O que dispara junto,
    │    ╲                       conecta junto"
    │     ╲                       — Regra de Hebb
    │      ╲
    │       ╲
────┼────────╲──────────── Δt = t_post − t_pre
    │         ╲
    │          ╲
    │           LTD (depressão)
    │
    
    Δt > 0: Pré antes de Pós → Potenciação (LTP)
              Δw = +A⁺ · exp(−Δt/τ⁺)
    
    Δt < 0: Pós antes de Pré → Depressão (LTD)
              Δw = −A⁻ · exp(+Δt/τ⁻)
```

Parâmetros: `A⁺ = A⁻ = 0.005`, `τ⁺ = τ⁻ = 20 ms`

**Interpretação biológica**: Se o neurônio pré-sináptico contribuiu para
fazer o pós-sináptico disparar (pré antes de pós), a conexão é reforçada.
Caso contrário, é enfraquecida. Isso permite que a rede **aprenda**
associações causais.

---

## 🏗️ Arquitetura da Rede

### Microcircuito Cortical Simulado

```
    ┌──────────────────────────────────────────────────┐
    │                                                  │
    │   800 NEURÔNIOS EXCITATÓRIOS (glutamatérgicos)   │
    │   ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ●   │
    │   ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ● ●   │
    │       ↕ sinapses AMPA (E_rev = 0 mV)             │
    │       ↕ w = 0.15 mS/cm²                          │
    │                    ↕                              │
    │   200 NEURÔNIOS INIBITÓRIOS (GABAérgicos)        │
    │   ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○ ○     │
    │       ↕ sinapses GABA_A (E_rev = -80 mV)        │
    │       ↕ w = 0.60 mS/cm² (4× mais forte)         │
    │                                                  │
    │   Conectividade: 5% esparsa aleatória            │
    │   Total: ~50.000 sinapses                        │
    │                                                  │
    └──────────────────────────────────────────────────┘
```

### Balanço Excitação/Inibição

O cérebro opera em um regime de **balanço E/I** — a atividade excitatória
é equilibrada pela inibição, mantendo a rede em um estado dinâmico estável:

- **Excitação pura** → epilepsia (atividade descontrolada)
- **Inibição pura** → silêncio (sem atividade)
- **Balanço** → atividade esparsa e irregular (como o córtex real)

Na simulação: sinapses inibitórias são **4× mais fortes** (0.60 vs 0.15 mS/cm²)
para compensar a proporção 80/20, mantendo o balanço.

### Heterogeneidade

Neurônios reais não são idênticos. Na simulação, cada neurônio recebe:

```
V_rest  = −65 ± 2.0 mV   (variabilidade Gaussiana)
V_thresh = −55 ± 1.0 mV
```

Isso evita sincronização artificial e produz dinâmica irregular realista.

---

## 🔢 Métodos Numéricos

### Runge-Kutta de 4ª Ordem (RK4)

O sistema de EDOs de Hodgkin-Huxley é **rígido** (stiff) — os gates `m`
mudam 100× mais rápido que `h` e `n`. Usamos RK4 para precisão O(dt⁴):

```
Para cada variável y (V, m, h, n, w):

  k₁ = f(tₙ, yₙ)
  k₂ = f(tₙ + dt/2, yₙ + dt/2 · k₁)
  k₃ = f(tₙ + dt/2, yₙ + dt/2 · k₂)
  k₄ = f(tₙ + dt, yₙ + dt · k₃)

  yₙ₊₁ = yₙ + (dt/6) · (k₁ + 2k₂ + 2k₃ + k₄)
```

### Escolha do Timestep

```
dt = 0.025 ms

Justificativa:
- Gate m muda em ~0.1 ms → precisa dt ≤ 0.025 para capturar
- RK4 com dt=0.025 dá erro ~(0.025)⁴ ≈ 4×10⁻⁷ por step
- Euler precisaria dt ≤ 0.005 para mesma estabilidade
```

### Sub-stepping

Cada tick do scheduler (50 ms real) executa **40 sub-steps**:

```
Tempo biológico por tick = 40 × 0.025 ms = 1.0 ms
```

---

## 🛠️ Stack Tecnológica

### Backend (este repositório)

| Tecnologia    | Versão | Uso                                      |
|---------------|--------|------------------------------------------|
| Java          | 17     | Linguagem principal                      |
| Spring Boot   | 3.1    | Framework web + scheduler                |
| Maven         | —      | Build e dependências                     |

### Frontend (repositório separado)

| Tecnologia | Uso                                        |
|------------|--------------------------------------------|
| Next.js    | Framework React                            |
| Three.js   | Renderização 3D WebGL                      |
| React      | Interface e controles                      |

### Estrutura do Backend

```
src/main/java/org/example/
├── model/
│   ├── Neuron.java            ← Hodgkin-Huxley + RK4 + adaptação
│   ├── Synapse.java           ← Condutância + STDP + Tsodyks-Markram
│   └── NeuralNetwork.java     ← Pipeline de simulação + índices
├── service/
│   └── NeuralNetworkService.java  ← Init rede 1000 neurônios
├── simulation/
│   └── SimulationEngine.java  ← Scheduler com sub-stepping
└── controller/
    └── BrainController.java   ← REST API (GET /brain/state)
```

---

## 🚀 Como Rodar

### Pré-requisitos

- Java 17+
- Maven 3.8+

### Backend

```bash
# Clonar e entrar no diretório
cd NeuroAction

# Compilar
mvn clean compile

# Rodar
mvn spring-boot:run
```

O servidor inicia em `http://localhost:8080`.

### Verificar

```bash
curl http://localhost:8080/brain/state | head -c 200
```

### API

Consulte [`API_Documentation.md`](./API_Documentation.md) para detalhes
completos dos endpoints.

---

## 📚 Referências Científicas

1. **Hodgkin, A.L. & Huxley, A.F.** (1952). _A quantitative description of
   membrane current and its application to conduction and excitation in nerve._
   Journal of Physiology, 117(4), 500-544.

2. **Tsodyks, M.V. & Markram, H.** (1997). _The neural code between
   neocortical pyramidal neurons depends on neurotransmitter release
   probability._ PNAS, 94(2), 719-723.

3. **Bi, G. & Poo, M.** (1998). _Synaptic modifications in cultured
   hippocampal neurons: Dependence on spike timing, synaptic strength,
   and postsynaptic cell type._ Journal of Neuroscience, 18(24), 10464-10472.

4. **Izhikevich, E.M.** (2003). _Simple model of spiking neurons._
   IEEE Transactions on Neural Networks, 14(6), 1569-1572.

5. **Dayan, P. & Abbott, L.F.** (2001). _Theoretical Neuroscience:
   Computational and Mathematical Modeling of Neural Systems._ MIT Press.

---

<p align="center">
  <b>NeuroAction</b> — Simulando o universo dentro da sua cabeça.
</p>

