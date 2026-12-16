# NeuroAction API Documentation

## Overview

Backend de simulação de rede neural biológica baseado no modelo de **Hodgkin-Huxley (1952)**.
Fornece o estado em tempo real de 1000 neurônios para o frontend 3D (Three.js).

---

## Base URL

```
http://localhost:8080
```

---

## Endpoints

### GET `/brain/state`

Retorna o estado atual de todos os neurônios da rede neural.

- **Método**: `GET`
- **URL**: `/brain/state`
- **Autenticação**: Não requerida
- **CORS**: Habilitado para todas as origens

#### Response Body — `List<Neuron>`

```json
[
  {
    "id": 0,
    "membranePotential": -62.5,
    "threshold": -55.0,
    "restingPotential": -65.0,
    "fired": true,
    "lastSpikeTime": 1204.5,
    "timeSinceLastSpike": 0.025,
    "type": "EXCITATORY",
    "gateM": 0.052,
    "gateH": 0.596,
    "gateN": 0.317,
    "adaptation": 0.34
  }
]
```

#### Campos

| Campo               | Tipo      | Descrição                                                                 |
|---------------------|-----------|---------------------------------------------------------------------------|
| `id`                | `int`     | Identificador único do neurônio (0–999)                                   |
| `membranePotential` | `double`  | Potencial de membrana atual (mV). Varia de ~-77 a ~+40 durante spike     |
| `threshold`         | `double`  | Limiar nominal de disparo (mV). ~-55 mV                                  |
| `restingPotential`  | `double`  | Potencial de repouso (mV). ~-65 mV                                       |
| `fired`             | `boolean` | `true` durante todo o potencial de ação (nível; uso visual)                |
| `spikedThisStep`    | `boolean` | `true` só no passo em que o spike começou (evento; uso da rede/STDP)       |
| `lastSpikeTime`     | `double`  | Tempo da simulação do último spike (ms)                                   |
| `timeSinceLastSpike`| `double`  | Tempo decorrido desde o último spike (ms)                                 |
| `type`              | `string`  | `"EXCITATORY"` (80%) ou `"INHIBITORY"` (20%)                             |
| `gateM`             | `double`  | Gate de ativação Na⁺ [0,1] — velocidade de abertura do canal de sódio    |
| `gateH`             | `double`  | Gate de inativação Na⁺ [0,1] — lento, controla duração do spike          |
| `gateN`             | `double`  | Gate de ativação K⁺ [0,1] — repolarização da membrana                    |
| `adaptation`        | `double`  | Corrente de adaptação (µA/cm²) — reduz frequência de disparo com o tempo |

#### Exemplo de Requisição

```bash
curl -X GET http://localhost:8080/brain/state
```

#### Lógica Visual Sugerida (Frontend)

| Condição                         | Cor       | Escala |
|----------------------------------|-----------|--------|
| `fired == true`                  | 🔴 Vermelho | 1.3×   |
| `membranePotential > -60`        | 🟡 Amarelo  | 1.1×   |
| `membranePotential <= -60`       | 🟢 Verde    | 1.0×   |

---

### GET `/brain/thought`

Retorna o estado mental inferido da fração de neurônios em spike.

```json
{ "thought": "calmo" }
```

### POST `/brain/thought`

Aplica um estímulo externo correspondente ao estado mental pedido, avança a
simulação e retorna o novo estado inferido, no mesmo formato do GET.

#### Request Body

```json
{ "thought": "alerta" }
```

| Campo     | Tipo     | Descrição                                                                 |
|-----------|----------|---------------------------------------------------------------------------|
| `thought` | `string` | Estado desejado (ex.: `"calmo"`, `"alerta"`). O nome antigo `prompt` continua aceito como alias. |

```bash
curl -X POST http://localhost:8080/brain/thought \
  -H 'Content-Type: application/json' \
  -d '{"thought":"alerta"}'
```

---

## Modelo Biofísico

### Neurônio — Hodgkin-Huxley (1952)

Equação da membrana:

```
C_m · dV/dt = −g_Na·m³·h·(V−E_Na) − g_K·n⁴·(V−E_K) − g_L·(V−E_L) + I_syn − w + noise
```

- **Canais iônicos**: Na⁺ (despolarização), K⁺ (repolarização), Leak (estabilização)
- **Integração**: Runge-Kutta 4ª ordem (dt = 0.025 ms)
- **Adaptação**: Spike-frequency adaptation (reduz disparo repetitivo)
- **Ruído**: Corrente Gaussiana (1.5 µA/cm²) simulando atividade de fundo

### Sinapse — Condutância com Plasticidade

- **Modelo de corrente**: `I_syn = g(t) · (E_rev − V_post)`
- **Plasticidade de curto prazo**: Tsodyks-Markram (facilitação + depressão)
- **STDP**: Bi & Poo (1998) — potenciação/depressão dependente de timing
- **Tipos**: Excitatória (AMPA, E_rev=0mV) / Inibitória (GABA_A, E_rev=-80mV)

### Rede

- **1000 neurônios** — 800 excitatórios + 200 inibitórios
- **~50.000 sinapses** — conectividade esparsa aleatória (5%)
- **Atualização**: 40 sub-steps de 0.025ms a cada 50ms real

---

## Polling Recomendado

```javascript
// Fetch a cada 200ms para visualização em tempo real
setInterval(async () => {
  const res = await fetch('http://localhost:8080/brain/state');
  const neurons = await res.json();
  // Atualizar cena Three.js
}, 200);
```

---

## Notas

- O backend deve estar rodando antes de iniciar o frontend.
- Os campos `gateM`, `gateH`, `gateN` podem ser usados para visualizações avançadas dos canais iônicos.
- O campo `type` permite diferenciar visualmente neurônios excitatórios e inibitórios.
