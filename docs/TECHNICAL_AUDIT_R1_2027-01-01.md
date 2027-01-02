# Auditoria técnica consolidada — Mate 9 Performance Engine

Data: 2027-01-01  
Base analisada: branch `main`, versão `0.7.0` (versionCode 8)  
Dispositivo de referência: Huawei Mate 9 MHA-AL00, Kirin 960 / hi3660, Android 9 / API 28, Mali-G71 MP8.

## 1. Objetivo desta auditoria

Esta revisão consolida o estado do aplicativo e identifica mudanças estruturais necessárias antes de ampliar os benchmarks. O objetivo é deixar de produzir pequenas versões incrementais para cada ajuste e passar a desenvolver blocos maiores, com metodologia, instrumentação, validação e documentação coerentes.

Esta auditoria não altera clocks, governor, kernel, partições, firmware ou configurações do Android. A linha principal continua rootless e somente leitura.

## 2. Estado confirmado pelo dispositivo

- CPU com oito processadores lógicos visíveis.
- Dois domínios cpufreq expostos: policy0 (CPU 0–3, limite observado 533–1844 MHz) e policy4 (CPU 4–7, limite observado 903–2362 MHz).
- Governor reportado: interactive.
- GPU Mali-G71.
- Contexto EGL/OpenGL ES real previamente confirmado: OpenGL ES 3.2, driver ARM v1.r14p0.
- O aplicativo não tem acesso legível a /sys/class/thermal neste aparelho; temperatura da bateria é a única leitura térmica atualmente confirmada.
- Nenhum resultado atual prova frequência efetiva contínua, afinidade de thread, temperatura interna do SoC ou desempenho em FPS de jogos.

## 3. Leitura dos resultados R1-E v0.7.0

### CPU

Resultado enviado pelo usuário:
- Single-core: média 2.844.349 iterações/s; dispersão 4,8%.
- Multicore: média 18.990.682 iterações/s; dispersão 1,9%.

Em relação ao resultado v0.6.0 anteriormente registrado:
- Single-core: aproximadamente +0,85%.
- Multicore: aproximadamente +2,91%.

As diferenças são pequenas e ainda não devem ser chamadas de ganho real. O multicore mostrou boa repetibilidade nesta execução.

Durante o multicore, policy0 foi observada em média a 1694 MHz e policy4 a 1421 MHz. O policy4 não alcançou seu limite configurado de 2362 MHz nas amostras. Isso não demonstra throttling nem defeito: ainda não sabemos se a carga, o escalonador, a janela de amostragem ou a política dinâmica explicam o comportamento.

### Memória

- 64 KiB: dispersão de 15,8%, instável nesta execução.
- 1 MiB: dispersão de 0,1%.
- 8 MiB: dispersão de 0,9%.
- Integridade amostral: OK em todos.

Os buffers de 1 MiB e 8 MiB são referências mais repetíveis. A variação em 64 KiB precisa ser investigada, não descartada como defeito de hardware.

### GPU

A Mali-G71 executou os três workloads offscreen sem GL errors. O teste atual mede uma mistura de fragment shader, rasterização, submissão de comandos e sincronização. Não é FPS, não mede isoladamente o tempo de execução da GPU e não deve ser usado para estimar desempenho de jogos.

### Térmica

A temperatura da bateria permaneceu em 38 °C. O acesso às zonas térmicas foi negado ou não exposto ao processo. Não é correto inferir temperatura de CPU/GPU a partir da bateria.

## 4. Achados na implementação atual

### 4.1 CPU — precisa de uma metodologia mais rigorosa

1. Não há uma fase explícita de aquecimento/JIT antes das rodadas medidas. Em ART, compilação JIT e otimizações de execução podem afetar os primeiros resultados.
2. Não existe uma barreira de prontidão de todos os workers antes do início da janela medida. As threads são criadas antes, mas a liberação e o início da medição não formam uma barreira completa de workers prontos.
3. A taxa é calculada usando o tempo de parede até todas as threads terminarem, incluindo o pequeno período de conclusão após o deadline. O efeito é limitado, mas a definição deve ser explícita e consistente.
4. A amostragem de frequência é agregada por policy e por conjunto de rodadas. Não relaciona cada amostra a uma thread ou CPU específica.
5. O benchmark não registra em qual CPU lógico cada worker executou. Portanto, não permite separar quantitativamente A53 e A73.
6. O sampler de frequência acrescenta atividade e leituras sysfs durante a carga. É útil para observação, mas os resultados não são uma linha de base totalmente livre de instrumentação.
7. A ordem single-core antes de multicore é fixa. Aquecimento, temperatura e estado do sistema podem introduzir viés de ordem.

**Mudança proposta:** criar um executor de benchmark com aquecimento, workers prontos, barreira de início, relógio monotônico, contadores locais, coleta de tempo de CPU por thread e amostragem de CPU lógico por worker quando acessível. O resultado deve distinguir tempo de parede, tempo de CPU e localização observada, sem afirmar afinidade ou controle de cluster.

Uma via rootless a avaliar é ler, durante a execução, `/proc/self/task/<tid>/stat` para obter o último CPU lógico reportado para cada thread. Essa leitura precisa ser validada no Android 9 do Mate 9 e deve ser marcada como observação pontual, não como histórico completo de migração.

### 4.2 Memória — separar os tipos de tráfego

O teste atual executa `System.arraycopy` repetidamente entre dois arrays e reporta bytes lógicos copiados por segundo. Esse número não equivale diretamente à largura de banda física DRAM: cada cópia envolve leitura e escrita, e caches/otimizações da runtime participam.

O teste de 64 KiB pode ser mais sensível a ruído de temporização, preempção, frequência e efeitos de cache. Três rodadas de 300 ms são insuficientes para caracterizar uma distribuição robusta.

**Mudança proposta:**
- separar leitura sequencial, escrita sequencial e cópia;
- usar aquecimento consistente e mais repetições curtas;
- registrar mediana, percentis, amplitude e coeficiente de variação;
- documentar bytes lógicos processados e estimativa de tráfego (leitura + escrita) separadamente;
- testar tamanhos de buffer em uma matriz que atravesse cache pequeno, cache maior e memória principal, sem afirmar tamanhos de cache ainda não confirmados;
- evitar alocações dentro das janelas cronometradas e registrar memória disponível antes/depois.

### 4.3 GPU — medir etapas diferentes

O teste atual chama `glFinish` a cada lote de 32 desenhos. Isso torna a conclusão dos lotes observável, mas mistura submissão, sincronização e execução. O lote pode ultrapassar o deadline, pois o prazo é verificado antes de cada lote.

**Mudança proposta:**
- manter um teste de throughput de comandos com definição clara;
- medir um modo sincronizado com lotes e deadline controlado;
- consultar suporte a `EXT_disjoint_timer_query` e usar temporização GPU somente se a extensão e o comportamento forem confirmados;
- registrar compilação/link do shader, erros GL, resolução, número de lotes e tempo;
- adicionar testes funcionais de recursos GLES separadamente do benchmark;
- não converter draws/s em FPS.

### 4.4 Térmica e contexto de execução

O aplicativo já reporta corretamente que os sensores SoC/GPU não estão acessíveis. Não há justificativa para contornar permissões ou presumir associações de zonas.

Para tornar os testes comparáveis, o relatório deve registrar:
- nível e temperatura da bateria;
- RAM disponível e sinalização low-memory;
- estado de carregamento e, quando disponível, corrente;
- versão do app, versão Android, build e renderer;
- horário e duração total;
- condições de validade e avisos.

O teste deve permitir marcar a execução como inadequada para comparação quando a bateria estiver muito baixa, o aparelho estiver carregando ou os indicadores de estado estiverem fora dos limites definidos.

## 5. Problemas de produto e manutenção

1. O relatório é copiado automaticamente, mas ainda não existe exportação confiável de TXT para armazenamento escolhido pelo usuário.
2. Os relatórios não têm um identificador de execução nem um formato estruturado para comparação automática.
3. Os resultados de versões diferentes não são comparáveis quando o método ou a instrumentação muda.
4. O README ainda descreve alguns itens como R1-A a R1-E e precisa ser alinhado ao escopo R1-F2/R1-G.
5. O roadmap registra R1-G como implementado, mas a validação térmica no aparelho continua limitada pelo acesso do sistema.
6. A interface atual é funcional, porém não apresenta uma visão consolidada de saúde do teste, validade, tendências e comparação.

## 6. Plano consolidado proposto — R2

### R2-A — infraestrutura de medição
- [ ] Criar metadados por execução e versão do benchmark.
- [ ] Separar preparação, aquecimento, medição e finalização.
- [ ] Introduzir barreira de prontidão e relógio monotônico comum.
- [ ] Registrar condições do aparelho antes e depois.
- [ ] Definir regras de validade e repetibilidade.

### R2-B — CPU e escalonador
- [ ] Medir tempo de parede e tempo de CPU por worker.
- [ ] Investigar leitura do último CPU lógico via procfs por TID.
- [ ] Correlacionar CPU lógico observado com policy0/policy4.
- [ ] Comparar carga single-thread, 2, 4 e 8 workers.
- [ ] Adicionar aquecimento JIT e controlar a ordem dos testes.
- [ ] Diferenciar limite configurado, frequência observada e CPU lógico observado.

### R2-C — memória
- [ ] Implementar leitura, escrita e cópia como métricas separadas.
- [ ] Aumentar repetições e apresentar mediana/percentis/CV.
- [ ] Avaliar tamanhos de buffers em diferentes escalas.
- [ ] Reportar throughput lógico sem chamar isso de largura de banda DRAM.

### R2-D — GPU
- [ ] Separar teste de submissão e teste sincronizado.
- [ ] Verificar suporte a timer queries sem assumir disponibilidade.
- [ ] Adicionar testes funcionais GLES 3.x selecionados.
- [ ] Registrar resultados e limitações de forma reproduzível.

### R2-E — relatórios e interface
- [ ] Exportar TXT usando o seletor de arquivos do Android.
- [ ] Criar formato estruturado interno para comparação.
- [ ] Exibir validade, avisos e comparação com execuções anteriores.
- [ ] Consolidar relatório técnico único.

## 7. Critérios de aceitação para a próxima entrega consolidada

- Nenhuma alteração de sistema, frequência, governor, kernel ou partição.
- Nenhum valor estimado apresentado como leitura real.
- Aquecimento e início de medição sincronizados.
- CPU lógico por worker reportado apenas quando observado e validado.
- Benchmarks de memória distinguem leitura, escrita e cópia.
- GPU distingue submissão/sincronização e não apresenta FPS fictício.
- Relatório contém contexto, versão do método, avisos e condições de validade.
- APK só é entregue após build CI bem-sucedido e validação do artefato.

## 8. Decisão de engenharia

Não iniciar uma sequência de pequenas alterações independentes. A próxima fase deve ser um bloco R2 integrado, começando pela infraestrutura de medição e pelo diagnóstico de CPU/escalonador. Memória, GPU, relatório e interface devem ser implementados sobre essa infraestrutura, com revisão conjunta antes do build.

O projeto Vulkan permanece fora do escopo desta auditoria e não deve ser modificado nem utilizado como dependência.
