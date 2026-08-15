travis-java-ant-example
=======================
[![Build Status](https://travis-ci.org/eraldosb/java-test.svg?branch=master)](https://travis-ci.org/eraldosb/java-test)

A base repository originally created as a simple Java + Ant sample.

## Nova interface LMS (proposta UX)

Foi adicionada uma proposta de LMS em `lms-ui/` inspirada na identidade visual do link enviado, com foco em usabilidade:

- Navegação lateral com busca por módulos.
- Cartões de progresso e visão rápida de desempenho.
- Área principal para aula selecionada com trilha semanal.
- Controles de acessibilidade (alto contraste e modo compacto).

### Como executar localmente

```bash
cd lms-ui
python3 -m http.server 4173
```

Depois, abra: `http://localhost:4173`

## Conector Garmin Connect

Em `src/cc/engeld/garmin/` há um cliente e CLI em Java puro (sem dependências
externas) para:

- Autenticar na sua conta Garmin Connect.
- Listar suas atividades recentes.
- Gravar (upload) na sua conta treinos estruturados — por exemplo, treinos
  criados em uma conversa com o Claude — a partir de um arquivo JSON.

### ⚠️ Avisos importantes

- A Garmin **não oferece uma API pública de autoatendimento** para uso
  pessoal (só o "Garmin Connect Developer Program", voltado a parcerias
  formais). Este conector usa o mesmo fluxo de login não-oficial (SSO +
  OAuth1/OAuth2) usado por projetos open-source como
  [garth](https://github.com/matin/garth) e
  [python-garminconnect](https://github.com/cyberjunky/python-garminconnect).
  Isso funciona hoje, mas **não é suportado oficialmente pela Garmin** e pode
  quebrar se eles mudarem o fluxo de login.
- Use apenas para acessar **sua própria conta**.
- Contas com **autenticação em dois fatores (MFA) não são suportadas** por
  este CLI simples — desative o MFA na conta Garmin usada aqui, ou não use
  este conector com ela.
- Suas credenciais nunca são gravadas no repositório: o `login` guarda a
  sessão (tokens, não a senha) em `~/.garmin-connect/tokens.json`, com
  permissões restritas a você. Esse diretório está no `.gitignore`.
- Os campos numéricos usados no payload de treino (tipo de esporte, tipo de
  passo, tipo de meta) foram obtidos por engenharia reversa de projetos da
  comunidade, já que a Garmin não documenta esse schema publicamente. `running`,
  `cycling` e as metas de tempo/distância são as combinações mais testadas;
  para outros esportes ou tipos de meta, veja os comentários em
  `src/cc/engeld/garmin/model/GarminIds.java`.

### Build

```bash
ant garmin-jar
```

Isso gera `build/jar/garmin-connect.jar`.

### Uso

```bash
# 1. Fazer login (pede usuário/senha interativamente e salva a sessão local)
java -jar build/jar/garmin-connect.jar login

# 2. Listar as atividades recentes
java -jar build/jar/garmin-connect.jar activities 10

# 3. Gravar um treino no Garmin Connect a partir de um JSON
java -jar build/jar/garmin-connect.jar upload-workout garmin-connect/examples/interval-run.json
```

Em ambientes não interativos (ex.: scripts), defina `GARMIN_USERNAME` e
`GARMIN_PASSWORD` como variáveis de ambiente antes de rodar `login`.

### Formato do JSON de treino

Este é o formato pensado para ser gerado a partir de um treino descrito em
uma conversa com o Claude e salvo em um arquivo `.json`:

```json
{
  "name": "Treino intervalado 5x1km",
  "sport": "running",
  "steps": [
    {"type": "warmup", "durationSec": 600},
    {
      "type": "repeat",
      "repeatCount": 5,
      "steps": [
        {
          "type": "interval",
          "durationSec": 240,
          "target": "pace_zone",
          "paceMinPerKm": "4:30",
          "paceMaxPerKm": "4:15"
        },
        {"type": "recovery", "durationSec": 120}
      ]
    },
    {"type": "cooldown", "durationSec": 600}
  ]
}
```

- `sport`: `"running"` ou `"cycling"` (para outros esportes, use
  `{"id": N, "key": "..."}` — veja `GarminIds.java`).
- Tipos de passo (`type`): `warmup`, `interval`, `recovery`, `cooldown`,
  `rest`, `repeat` (com `repeatCount` e `steps` aninhados).
  Cada passo (exceto `repeat`) precisa de `durationSec` **ou**
  `distanceMeters`.
  `target` é opcional (padrão: sem meta) — aceita `pace_zone`
  (`paceMinPerKm`/`paceMaxPerKm` no formato `"mm:ss"`), `heart_rate_zone`
  (`hrMinBpm`/`hrMaxBpm`), `cadence_zone` e `power_zone`.

Mais exemplos em `garmin-connect/examples/`.
