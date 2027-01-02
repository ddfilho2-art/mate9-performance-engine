# Roadmap — Mate 9 Performance Engine

O produto é um motor de otimização de desempenho do Mate 9. CPU/GPU e perfis operacionais são o núcleo. Diagnóstico/benchmark existe para descobrir capacidades e comprovar resultados; não é o objetivo.

## P0 — inventário de controles reais (sem modificar o aparelho)

- [x] Confirmar o alvo: MHA-AL00, Kirin 960 / hi3660, Mali-G71, Android 9 / EMUI 9.1.
- [x] Identificar policy0 (CPU0–3, máximo observado 1844 MHz) e policy4 (CPU4–7, máximo observado 2362 MHz).
- [x] Confirmar GPU Mali-G71 / OpenGL ES 3.2.
- [ ] Mapear dinamicamente nós CPU cpufreq e GPU devfreq, nomes, unidades, limites e estado atual.
- [ ] Verificar separadamente leitura e escrita como UID do app, shell ADB/Shizuku e root.
- [ ] Confirmar se governor, min/max CPU e frequência/governor GPU são graváveis; leitura não significa escrita.
- [ ] Identificar comandos/interfaces realmente presentes no EMUI 9.1; não importar comandos de Android mais recente sem validação.

## P1 — motor principal: perfis CPU/GPU

- [ ] Criar CapabilityDetector por parâmetro e backend.
- [ ] Criar AccessBackend: Android normal, shell ADB/Shizuku e root opcional.
- [ ] Criar StateSnapshot persistente com valores originais e limites.
- [ ] Implementar perfis Equilibrado, Desempenho e Jogos, compostos apenas por ajustes comprovadamente disponíveis.
- [ ] CPU: controlar policy0 e policy4 com limites moderados e validados, sem fixar todos os núcleos no máximo.
- [ ] GPU: controlar Mali-G71 por devfreq apenas se o nó correto e as permissões forem confirmados.
- [ ] Implementar ApplyTransaction: validar, aplicar uma mudança, reler, confirmar ou reverter.
- [ ] Implementar Restore/Rollback: retorno aos valores originais ao trocar perfil, sair do modo ou detectar falha.
- [ ] Preservar integralmente thermal throttling, limites de corrente e proteções do firmware.

## P2 — otimizações complementares sem root

- [ ] Avaliar ART/Dexopt por aplicativo: Android 9 possui Package Manager compile com filtro speed-profile e opção de reset; testar a compatibilidade EMUI via shell antes de liberar a função.
- [ ] Integrar Shizuku apenas como backend opcional; Android 9 exige inicialização pelo computador/ADB e reinicialização do serviço após reboot.
- [ ] Avaliar AppOps/background por aplicativo, com seleção explícita, exceções e reversão.
- [ ] Não matar processos aleatoriamente, não usar limpador de RAM e não restringir mensagens, alarmes ou sincronização sem autorização explícita.

## P3 — segurança, automação e experiência

- [ ] Guardião térmico/energético com leituras realmente disponíveis.
- [ ] Perfis temporários para jogos e restauração automática segura.
- [ ] Proteção de recuperação após crash/reboot.
- [ ] Histórico de cada ajuste: valor anterior, solicitado, efetivo, resultado e restauração.
- [ ] Interface principal com perfis Aplicar/Restaurar e acesso claramente identificado.
- [ ] Diagnóstico e relatório antes/depois em área avançada.

## Critérios obrigatórios para liberar um APK de otimização

- O botão executa uma mudança real; não abre Configurações como substituto.
- A permissão efetiva de escrita foi testada no MHA-AL00.
- Valores originais são persistidos e a restauração foi testada.
- Nenhum ajuste desativa proteção térmica ou força clock máximo contínuo.
- Se o firmware bloquear uma operação, ela aparece indisponível, sem simulação.
- Revisão do código e CI no PC; depois uma única bateria consolidada no Mate 9.

## Limites permanentes

- Projeto Vulkan permanece separado.
- Não alterar bootloader, partições, firmware, kernel ou drivers gráficos no fluxo normal.
- Não instalar root/módulos automaticamente.
- Não declarar ganho de FPS com base em draws/s ou benchmark sintético.
