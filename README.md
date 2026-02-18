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
- Botão **Carregar demo** para recarregar o estado da demonstração.

## Rodar o demo na sua máquina

### Opção 1 (recomendada): script pronto

Na raiz do projeto:

```bash
./run-demo.sh
```

Se quiser outra porta:

```bash
./run-demo.sh 8080
```

### Opção 2 (manual)

```bash
cd lms-ui
python3 -m http.server 4173
```

Depois, abra no navegador:

- `http://localhost:4173` (ou a porta que você escolheu)
