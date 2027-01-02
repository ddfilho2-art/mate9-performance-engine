# Mate 9 Performance Engine

Aplicativo Android independente para diagnóstico técnico e avaliação segura de desempenho do Huawei Mate 9 MHA-AL00 (Kirin 960 / hi3660 / Mali-G71).

## Escopo e segurança

- Linha principal rootless e somente leitura.
- Não altera frequências, governor, afinidade, kernel, firmware, partições ou configurações do Android.
- Não requer root nem permissões especiais.
- Leituras indisponíveis são identificadas como indisponíveis/restritas; o aplicativo não inventa sensores nem frequências.
- Observações de frequência e posicionamento de threads são snapshots best-effort, não controle de escalonamento.

## Diagnósticos disponíveis

- R1-A: aparelho, firmware e ABI.
- R1-B: CPU e leituras sysfs best-effort.
- R1-C: RAM, bateria e armazenamento.
- R1-D: contexto EGL/OpenGL ES real, renderer, versão, limites e extensões.
- R1-F2: domínios cpufreq, CPUs relacionadas, governor e limites quando legíveis.
- R1-G: sensores térmicos acessíveis e temperatura da bateria, sem inferir associação CPU/GPU.

## Bateria consolidada v0.9.0 — R2-B / R2-C2 / R2-D

### CPU e escalonador
- Aquecimento prévio dos workers antes das rodadas medidas.
- Barreira de prontidão dos workers antes do início cronometrado.
- Cargas de 1, 2, 4 e 8 workers (limitadas ao número de processadores visíveis).
- Amostragem de policy cpufreq mantida durante as cargas.
- Observação best-effort do último CPU lógico reportado por thread via /proc/self/task/TID/stat.
- Distribuição das amostras por CPU lógico, separada por rodada.
- Não fixa afinidade e não afirma histórico completo de migração ou execução exclusiva em um cluster.

### Memória
- Cinco working sets: 64 KiB, 256 KiB, 1 MiB, 8 MiB e 16 MiB.
- Três rodadas de 150 ms por operação, com aquecimento de 120 ms.
- Ordem dos tamanhos alternada deterministicamente entre rodadas.
- Workloads separados de leitura sequencial, escrita sequencial e cópia (System.arraycopy).
- Três rodadas por operação, aquecimento, mediana, mínimo, máximo e dispersão.
- Verificação amostral de integridade.
- Taxa lógica e tráfego estimado são explicitamente diferenciados; não são apresentados como largura de banda DRAM isolada.

### GPU R2-D
- Mede separadamente o tempo de submissão de comandos no lado CPU e o tempo acumulado de espera em `glFinish` por lote.
- A espera de `glFinish` inclui conclusão do trabalho pendente e sincronização do driver; não representa tempo puro de GPU.
- Mantém três resoluções offscreen, shader e validação de erros GL.

### Execução consolidada
- Um único comando executa R1-A/B/C, R1-D EGL/OpenGL ES e R1-E CPU/memória/GPU/sensores.
- Exibe o relatório completo na tela e permite copiar ou salvar um único TXT.
- A bateria continua rootless e somente leitura; falhas de uma seção são registradas sem ocultar as demais.

### Relatórios
- Copiar relatórios individualmente ou em conjunto.
- Salvar o conjunto de relatórios como TXT pelo seletor de documentos do Android.

## Limitações importantes

- O campo processor do procfs é uma observação pontual do último CPU reportado; a amostragem não captura toda migração.
- scaling_cur_freq/cpuinfo_cur_freq são snapshots sysfs, não medição contínua do clock efetivo.
- O benchmark de CPU é sintético e não é uma pontuação padronizada.
- Testes de memória incluem runtime, caches, escalonador e custos do loop.
- Teste GPU offscreen não é FPS e não prevê desempenho em jogos.
- Sensores SoC/GPU podem estar inacessíveis no Android 9; temperatura da bateria não substitui temperatura interna.
- Resultados entre versões só devem ser comparados quando método, instrumentação e condições forem equivalentes.

## Build

O projeto usa Android Gradle Plugin e GitHub Actions para compilar APK debug. Um APK só deve ser distribuído depois que o workflow concluir com sucesso e o artefato for validado.

## Estado

Build v0.9.0 em validação CI: bateria consolidada de diagnóstico e desempenho; metodologia de memória R2-C2 e métricas separadas de submissão/espera GPU R2-D. Validação real no MHA-AL00 pendente.
