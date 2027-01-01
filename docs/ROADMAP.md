# Roadmap

## R1 — diagnóstico rootless
- [x] Identificação de build e hardware declarado pelo Android
- [x] RAM, armazenamento e propriedades básicas da bateria
- [x] Leituras best-effort de frequência CPU
- [x] Relatórios copiáveis R1-A / R1-B / R1-C
- [x] Build APK e validação de compilação nas versões 0.1.0 a 0.5.0

## R1.1 — diagnóstico gráfico
- [x] Contexto EGL/OpenGL ES e coleta de GL_VENDOR, GL_RENDERER, GL_VERSION
- [x] Extensões OpenGL ES e limites básicos
- [x] Separar frequência declarada de frequência efetivamente lida

## R1-E — bateria curta de desempenho
- [x] CPU single-core e multicore em três rodadas
- [x] Cópias de memória com integridade amostral
- [x] Renderização GPU offscreen em múltiplas resoluções
- [x] Relatórios com limites metodológicos explícitos

## R1-F — observação de frequência por núcleo
- [x] Amostragem sysfs aproximada a cada 100 ms durante cargas CPU
- [x] Coleta por domínio/policy cpufreq, evitando contar políticas compartilhadas como núcleos independentes
- [x] CPUs relacionadas/afetadas, governor e limites mínimo/máximo quando legíveis
- [x] Fallback por caminhos cpuN/cpufreq com deduplicação por caminho canônico
- [ ] Validar no MHA-AL00 real a descoberta das policies e a legibilidade dos atributos

## R2 — testes controlados
- [ ] Testes adicionais de CPU com análise de distribuição entre clusters
- [ ] Monitoramento de estabilidade e temperatura sem presumir acesso a sensores privados
- [ ] Relatórios comparativos antes/depois, sem aplicar ajustes automaticamente

## Futuro — acesso avançado
- [ ] Avaliar ADB/Shizuku para operações estritamente necessárias
- [ ] Pesquisa separada de bootloader/root; nenhum desbloqueio ou flash automático
