# Roadmap — Mate 9 Performance Engine

## R1 — diagnóstico rootless
- [x] Identificação de build, hardware, ABI e sistema.
- [x] RAM, armazenamento e propriedades básicas da bateria.
- [x] EGL/OpenGL ES real, renderer, versão, limites e extensões.
- [x] Observação de frequência por domínios cpufreq.
- [x] Diagnóstico térmico best-effort, sem presumir sensores inacessíveis.
- [x] Relatórios copiáveis.

## R2-B — CPU e escalonador (v0.8.0)
- [x] Aquecimento dos workers antes das rodadas.
- [x] Barreira de prontidão e início sincronizado.
- [x] Cargas de 1, 2, 4 e 8 workers.
- [x] Observação best-effort do último CPU lógico por worker via procfs.
- [x] Distribuição das amostras por CPU lógico, por rodada.
- [x] Frequências e policies cpufreq coletadas em paralelo.
- [ ] Validar no MHA-AL00 a leitura do campo processor em /proc/self/task/TID/stat.
- [ ] Comparar distribuição observada dos workers com policy0/policy4.

## R2-C — memória (v0.8.0)
- [x] Separar leitura sequencial, escrita sequencial e cópia.
- [x] Cobrir 64 KiB, 256 KiB, 1 MiB e 8 MiB.
- [x] Três rodadas, aquecimento, mediana, amplitude e dispersão.
- [x] Integridade amostral.
- [ ] Validar repetibilidade no aparelho em condições controladas.
- [ ] Avaliar tamanhos adicionais após observar os resultados reais.

## R2-D — GPU
- [ ] Separar explicitamente throughput de submissão e execução sincronizada.
- [ ] Verificar suporte a timer queries e disjoint timer sem presumir disponibilidade.
- [ ] Adicionar testes funcionais GLES 3.x separados do benchmark.
- [ ] Validar repetibilidade no MHA-AL00.

## R2-E — relatórios e interface
- [x] Exportar conjunto de relatórios em TXT pelo seletor de documentos Android.
- [ ] Adicionar identificador de execução e metadados de contexto.
- [ ] Comparação automática entre execuções com método equivalente.
- [ ] Indicadores de validade e avisos na interface.

## Futuro — acesso avançado
- [ ] Avaliar ADB/Shizuku somente para dados que não possam ser obtidos rootless.
- [ ] Pesquisa separada de bootloader/root; nenhum desbloqueio ou flash automático.

## Segurança permanente
- Nenhuma alteração de frequência, governor, afinidade, kernel, firmware, partição ou configuração do sistema na linha rootless.
- Não inferir sensores, frequências ou capacidades que não tenham sido observados.
- Não converter resultados sintéticos em FPS de jogos.
- O projeto Vulkan é independente e não faz parte deste repositório.
