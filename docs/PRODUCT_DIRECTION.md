# Direção de produto — Mate 9 Performance Engine

## Definição

O Mate 9 Performance Engine é um motor de otimização de desempenho para o Huawei Mate 9 MHA-AL00. O núcleo do produto é aplicar perfis e ajustes reais de CPU/GPU e otimizações complementares do Android. Diagnóstico e benchmarks são infraestrutura para descobrir o que pode ser alterado e verificar os resultados.

## Alvo já conhecido

- Kirin 960 / hi3660, oito núcleos.
- Duas políticas cpufreq lidas no aparelho: policy0 (CPU0–3, máximo observado 1844 MHz) e policy4 (CPU4–7, máximo observado 2362 MHz).
- GPU Mali-G71, driver ARM v1.r14p0, OpenGL ES 3.2.
- Android 9 / EMUI 9.1 / API 28.
- Esses valores são leituras; ainda não demonstram permissão de escrita.

## Prioridade de desenvolvimento

1. Descobrir quais parâmetros CPU/GPU podem ser modificados em cada nível de acesso.
2. Construir o motor de perfis CPU/GPU com snapshot, aplicação transacional, verificação e rollback.
3. Acrescentar recursos complementares sem root (ART/Dexopt e controles por aplicativo) quando a compatibilidade for verificada.
4. Manter benchmarks/relatórios como validação interna, nunca como tela ou objetivo principal.

## Níveis de acesso

### Android comum
Permite somente operações concedidas a aplicativos normais. Não pode controlar livremente CPU/GPU, governor, sysfs ou processos de outros apps. Não apresentar controles indisponíveis como botões funcionais.

### ADB/Shizuku (shell)
Permite operações de shell autorizadas pelo firmware. Em Android 9, Shizuku precisa ser iniciado via computador/ADB e reiniciado após reboot. Identidade shell não é root; escrita em sysfs depende de permissões e SELinux e precisa ser provada em cada interface.

### Root opcional
Backend separado, somente se root estiver funcional e autorizado. CPU policy0/policy4 e GPU devfreq só entram em perfil se o nó correto permitir escrita e restauração. Não assumir caminhos fixos nem aplicar presets universais.

## Perfis do motor

- Equilibrado: comportamento conservador e foco em estabilidade/consumo.
- Desempenho: ajustes moderados para tarefas pesadas quando suportados.
- Jogos: ajustes temporários para carga gráfica e CPU, com proteção térmica ativa.
Cada perfil deve mostrar seus ajustes reais, custo provável e estado efetivamente aplicado. O motor não pode apenas trocar rótulos na interface.

## Otimizações complementares

Android 9 contém comando Package Manager compile com filtros como speed-profile e opção de reset. A otimização ART por aplicativo é uma função complementar possível, usando Shizuku/ADB se suportado pelo EMUI. Não deve substituir o trabalho principal de CPU/GPU.

## Ciclo obrigatório por ajuste

1. Descobrir parâmetro, unidade, limites, valor atual e permissões.
2. Confirmar que o backend atual pode escrever e reler o valor.
3. Salvar snapshot original persistente.
4. Validar limites térmicos e energéticos.
5. Aplicar mudança, reler e confirmar.
6. Reverter imediatamente se houver divergência ou erro.
7. Restaurar valores originais ao trocar perfil, sair do modo ou ocorrer falha.
8. Registrar a operação e o resultado.

## Segurança e limites

- Não forçar frequência máxima contínua.
- Não desabilitar thermal throttling, limites de corrente ou proteções do firmware.
- Não mudar tensão/undervolting/overclock na primeira implementação.
- Não alterar kernel, firmware, bootloader, partições ou drivers gráficos.
- Não usar limpador de RAM nem encerramento indiscriminado de processos.
- Não simular permissões nem ganhos.
- Se a restauração segura não for possível, o ajuste não é habilitado.

## Organização do trabalho

O PC é o ambiente de desenvolvimento e compilação. O Mate 9 recebe builds consolidados, depois de revisão de código e CI. Não solicitar microtestes repetidos. O projeto Mate 9 Vulkan Engine permanece completamente separado.
