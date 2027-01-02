# Roadmap — Mate 9 Performance Engine

O objetivo é construir um motor que aplique otimizações reais ao Mate 9. Diagnósticos e benchmarks são componentes internos de validação, não o produto final.

## P0 — corrigir a direção e mapear capacidades

- [x] Confirmar o alvo: MHA-AL00, Kirin 960 / hi3660, Mali-G71, Android 9 / EMUI 9.1.
- [x] Medir e identificar policy0 (CPU0–3, máximo observado 1844 MHz) e policy4 (CPU4–7, máximo observado 2362 MHz).
- [x] Confirmar OpenGL ES 3.2 e renderer Mali-G71.
- [ ] Inventariar interfaces candidatas de controle e suas permissões no Android 9/EMUI 9.1.
- [ ] Separar controles Android comum, shell ADB/Shizuku e root.
- [ ] Validar leitura, escrita permitida e restauração em cada interface antes de desenvolver um botão.
- [ ] Marcar a versão 1.0.0 de atalhos de Configurações como obsoleta; não usar como entrega do produto.

## P1 — primeira otimização funcional sem root: ART/Dexopt

- [ ] Integrar Shizuku para o Android 9 com indicação de serviço ativo/parado e inicialização via PC/ADB.
- [ ] Listar aplicativos de usuário, permitir seleção explícita e excluir componentes essenciais do sistema.
- [ ] Verificar o suporte do firmware a Package Manager compile e identificar opções reais.
- [ ] Implementar otimização speed-profile por pacote, com progresso, retorno do comando e registro de estado.
- [ ] Implementar restauração por reset quando suportada e confirmar o resultado.
- [ ] Medir inicialização/abertura de apps selecionados antes/depois sem transformar o app inteiro em benchmark.

## P2 — motor transacional de ajustes

- [ ] Camada CapabilityDetector: detectar acesso real a cada parâmetro; não inferir escrita a partir de leitura.
- [ ] Camada AccessBackend: Android normal, shell ADB/Shizuku e root como backends independentes.
- [ ] StateSnapshot: registrar todos os valores originais antes de qualquer aplicação.
- [ ] ProfileEngine: perfis Equilibrado, Desempenho e Jogos com parâmetros individualmente aprovados.
- [ ] Aplicação transacional: validar entrada, aplicar uma mudança por vez, reler o valor e abortar em caso de divergência.
- [ ] RollbackManager: restaurar valores originais, inclusive em falha parcial ou troca de perfil.
- [ ] Histórico TXT/JSON de ações, permissões, valores anteriores e posteriores.

## P3 — otimizações do Kirin 960 / Mali-G71

- [ ] CPU policy0 e policy4: investigar min/max, governor e limites realmente graváveis.
- [ ] CPU: estabelecer perfis moderados; não travar todos os núcleos no máximo nem contornar o scheduler.
- [ ] GPU Mali-G71: investigar nó devfreq, frequência mínima/máxima, governor e permissões efetivas.
- [ ] Controlar transições CPU/GPU para jogos sem desativar thermal throttling.
- [ ] Testar estabilidade, temperatura disponível, consumo e desempenho sustentado.
- [ ] Se não houver interface segura de escrita no firmware original, documentar a limitação e não simular controle.

## P4 — otimização de uso e memória

- [ ] Investigar controles de standby/background que existam no Android 9 e que sejam acessíveis pelo backend autorizado.
- [ ] Permitir regras explícitas por aplicativo, com exclusões para mensageria, alarmes, sincronização e serviços essenciais.
- [ ] Não implementar limpador de RAM nem matar processos aleatoriamente.
- [ ] Avaliar otimizações perceptíveis da interface separadamente de ganhos de CPU/GPU.

## P5 — interface principal

- [ ] Tela principal centrada nos perfis e estado do motor, não nos benchmarks.
- [ ] Mostrar acesso disponível (Normal / Shizuku-ADB / Root) e quais controles estão efetivamente habilitados.
- [ ] Botões Aplicar, Restaurar e Recuperação segura.
- [ ] Mostrar custo esperado: bateria, aquecimento e estabilidade.
- [ ] Diagnóstico e relatórios ficam em área avançada.

## Critérios obrigatórios antes de liberar um APK de otimização

- Cada ajuste deve ser implementado, não um atalho para outra tela.
- Capacidade de escrita verificada no próprio dispositivo.
- Snapshot original e rollback testados.
- Proteção térmica e limites seguros preservados.
- Relatório mostra valores pedidos e valores realmente observados.
- Uma bateria consolidada no Mate 9 após o bloco funcional; sem microtestes para o usuário.

## Limites permanentes

- Projeto Vulkan permanece separado.
- Não alterar bootloader, partições, firmware, kernel ou drivers gráficos no fluxo normal.
- Não desbloquear root nem instalar módulos automaticamente.
- Nunca afirmar ganho de FPS com base em benchmark sintético.
