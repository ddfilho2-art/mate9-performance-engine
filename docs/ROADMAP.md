# Roadmap

## R1 — diagnóstico rootless
- [x] Identificação de build e hardware declarado pelo Android
- [x] RAM, armazenamento e propriedades básicas da bateria
- [x] Leituras best-effort de frequência CPU
- [x] Relatórios copiáveis R1-A / R1-B / R1-C
- [ ] Build APK e validar compilação
- [ ] Testar no MHA-AL00 real e corrigir campos ausentes/sentinelas

## R1.1 — diagnóstico gráfico
- [ ] Contexto EGL/OpenGL ES e coleta de GL_VENDOR, GL_RENDERER, GL_VERSION
- [ ] Extensões OpenGL ES e limites básicos
- [ ] Separar frequência declarada de frequência efetivamente lida

## R2 — testes controlados
- [ ] Testes curtos de CPU, memória e GPU com duração limitada
- [ ] Monitoramento de estabilidade e temperatura sem presumir acesso a sensores privados
- [ ] Relatório antes/depois, sem aplicar ajustes automaticamente

## Futuro — acesso avançado
- [ ] Avaliar ADB/Shizuku para operações estritamente necessárias
- [ ] Pesquisa separada de bootloader/root; nenhum desbloqueio ou flash automático
