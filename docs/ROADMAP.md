# Roadmap

## R1 — diagnóstico rootless
- [x] Identificação de build e hardware declarado pelo Android
- [x] RAM, armazenamento e propriedades básicas da bateria
- [x] Leituras best-effort de frequência CPU
- [x] Relatórios copiáveis R1-A / R1-B / R1-C
- [x] Build APK e validação de compilação nas versões 0.1.0 a 0.4.1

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
- [x] Mínimo, média, máximo observado e número de amostras por núcleo
- [x] Identificação cautelosa dos grupos pelo máximo de frequência observável
- [ ] Validar no MHA-AL00 real quais arquivos sysfs são legíveis e se a amostragem captura ambos os clusters

## R2 — testes controlados
- [ ] Testes adicionais de CPU com análise de distribuição entre clusters
- [ ] Monitoramento de estabilidade e temperatura sem presumir acesso a sensores privados
- [ ] Relatórios comparativos antes/depois, sem aplicar ajustes automaticamente

## Futuro — acesso avançado
- [ ] Avaliar ADB/Shizuku para operações estritamente necessárias
- [ ] Pesquisa separada de bootloader/root; nenhum desbloqueio ou flash automático
