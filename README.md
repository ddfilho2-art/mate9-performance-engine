# Mate 9 Performance Engine

Otimizador assistido e painel de manutenção para o Huawei Mate 9 MHA-AL00 (Kirin 960 / hi3660 / Mali-G71), Android 9 / EMUI 9.1.

## Objetivo do produto

A função principal é ajudar a melhorar o desempenho e a experiência de uso do aparelho. O diagnóstico técnico passa a ser uma área avançada, usada para medir condições e verificar resultados, e não a finalidade principal do aplicativo.

## Otimizações rootless da versão 1.0.0

- Painel que identifica gargalos práticos de armazenamento, RAM e bateria.
- Prioriza pouco espaço livre, em vez de recomendar “limpeza de RAM” sem efeito duradouro.
- Abre o Gerenciador/Otimizador nativo da Huawei quando disponível, para usar as rotinas oficiais de manutenção e bateria.
- Abre o gerenciador de armazenamento do Android para que o usuário escolha o que deseja remover.
- Lista aplicativos instalados pelo usuário e abre a tela de informações nativa de cada app para revisão de armazenamento, bateria e remoção.
- Orienta o uso manual do Modo de desempenho EMUI, quando disponível no firmware.
- Não apaga fotos, vídeos ou documentos automaticamente.
- Não encerra processos indiscriminadamente, nem promete aumento artificial de RAM.
- Não faz overclock, não altera clocks, governor, afinidade, kernel ou partições.

## Por que é assistido

Um aplicativo Android comum, sem root ou privilégio de sistema, não pode controlar livremente os clocks, governadores ou processos de todos os outros aplicativos. Essas operações são protegidas pelo Android e pelo firmware da Huawei. Por isso, as ações que exigem autoridade do sistema são entregues às telas nativas e confirmadas pelo usuário.

## Diagnóstico avançado

A bateria técnica permanece disponível em uma área secundária para verificar:
- Identificação do hardware, firmware e ABI.
- CPU, políticas cpufreq e observações de execução.
- RAM, bateria e armazenamento.
- EGL/OpenGL ES, renderer, versão, limites e extensões.
- Benchmarks sintéticos curtos de CPU, memória e GPU.

Os resultados não são FPS de jogos nem medições isoladas de largura de banda DRAM. Leituras indisponíveis são identificadas como tais.

## Build

Android Gradle Plugin e GitHub Actions. Um APK só deve ser distribuído depois que o workflow concluir com sucesso e o artefato for validado.

## Segurança

Rootless e sem permissões especiais. Nenhuma frequência, governor, kernel, partição ou configuração de sistema é modificada automaticamente. O usuário confirma as ações nas interfaces oficiais do Android/EMUI.
