# Roadmap — Mate 9 Performance Engine

O produto é um motor de otimização do Mate 9. CPU/GPU e perfis operacionais são o núcleo; otimizações por aplicativo são complementares. Diagnósticos e benchmarks servem apenas para descobrir capacidades e comprovar resultados.

## P0 — inventário de controles reais

- [x] Confirmar MHA-AL00, Kirin 960 / hi3660, Mali-G71, Android 9 / EMUI 9.1.
- [x] Identificar policy0 (CPU0–3, máximo observado 1844 MHz) e policy4 (CPU4–7, máximo observado 2362 MHz).
- [x] Confirmar Mali-G71 e OpenGL ES 3.2.
- [x] Integrar Shizuku UserService e distinguir UID root (0) de shell/ADB (2000).
- [x] Implementar inventário CPU cpufreq e GPU devfreq somente leitura.
- [ ] Validar no MHA-AL00 quais nós e atributos aparecem no backend shell.
- [ ] Separar W_OK preliminar de confirmação de escrita efetiva; não escrever sem rollback aprovado.

## P1 — primeira otimização rootless por aplicativo

- [x] Integrar Package Manager compile speed-profile para pacote selecionado.
- [x] Integrar Package Manager compile --reset para restaurar o estado pós-instalação.
- [ ] Validar suporte do comando e resultado da compilação na EMUI 9.1.
- [ ] Registrar histórico por pacote e resultado efetivo.
- [ ] Avaliar impacto em abertura/execução sem confundir com FPS.

## P2 — motor principal CPU/GPU

- [ ] CapabilityDetector por parâmetro e backend.
- [ ] Confirmar acesso e limites de policy0/policy4 e GPU devfreq.
- [ ] Definir perfis Equilibrado, Desempenho e Jogos apenas com ajustes suportados.
- [ ] Implementar StateSnapshot persistente, ApplyTransaction, verificação e rollback.
- [ ] Avaliar restauração após crash, encerramento do Shizuku e reboot antes de habilitar perfis.
- [ ] Preservar thermal throttling, limites de corrente e proteções do firmware.
- [ ] Não alterar clocks/governors na primeira etapa rootless sem aprovação técnica e do usuário.

## P3 — otimizações complementares e experiência

- [ ] Avaliar AppOps/background por aplicativo, com seleção explícita e reversão.
- [ ] Não restringir mensageria, alarmes ou sincronização sem autorização explícita.
- [ ] Perfis temporários para jogos apenas quando o backend e o mecanismo de recuperação estiverem comprovados.
- [ ] Interface principal centrada em otimizações disponíveis, não em benchmarks.
- [ ] Relatórios antes/depois ficam em área avançada.

## Critérios para liberar um APK de otimização

- Cada botão executa uma ação real e explica seus efeitos.
- Nenhuma capacidade presumida a partir de leitura.
- Nenhum ajuste de kernel sem snapshot, confirmação pós-aplicação e rollback testado.
- Nenhuma desativação de proteções térmicas ou corrente.
- Build CI bem-sucedido, revisão de código e uma bateria consolidada no MHA-AL00.

## Limites permanentes

- Projeto Vulkan permanece separado.
- Sem instalação automática de root/módulos, alteração de bootloader, partições, firmware ou kernel.
- Sem RAM cleaner, encerramento indiscriminado de processos ou alegações falsas de FPS.
