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
