# Arquitetura — Mate 9 Performance Engine

## Princípio de produto

O aplicativo é um motor de otimização de desempenho do MHA-AL00. Diagnósticos e benchmarks dão suporte à decisão e à validação; não são a finalidade principal.

A arquitetura não pode prometer um ajuste apenas porque consegue ler seu valor. Cada controle exige evidência independente de permissão de escrita, confirmação após aplicação e restauração comprovada.

## Componentes

### Núcleo de otimização (a implementar)

- CapabilityDetector: inventaria os parâmetros e identifica se cada um pode ser lido, escrito e restaurado no ambiente atual.
- AccessBackend: interface independente para Android normal, ADB/Shizuku (identidade shell) e root. A capacidade é avaliada por operação, não por um rótulo genérico de acesso.
- StateSnapshot: captura valores originais, unidades, limites, permissões e identificador da sessão antes de qualquer mudança.
- ProfileEngine: transforma os perfis Equilibrado, Desempenho e Jogos em um conjunto explícito de ajustes compatíveis com o aparelho e o backend.
- ApplyTransaction: valida valores, aplica uma mudança de cada vez, relê o parâmetro e aborta se o estado real divergir do esperado.
- RollbackManager: desfaz mudanças parciais em ordem inversa e oferece restauração manual do snapshot.
- SafetyGuard: impede aplicação fora dos limites, considera temperatura da bateria e telemetria térmica disponível, não desativa thermal throttling e aplica limites conservadores.
- ActionJournal: registra perfil, autorização, parâmetro, valor anterior, valor solicitado, valor observado, resultado e rollback.

### Instrumentação existente (R1/R2)

- Diagnostics: identificação do aparelho, firmware, CPU, RAM, bateria e armazenamento.
- EglDiagnostics: contexto EGL/OpenGL ES, renderer, versão, limites e extensões.
- PerformanceDiagnostics: cargas sintéticas CPU, memória e GPU.
- CpuThreadSampler: observação best-effort de execução dos workers.
- ThermalDiagnostics: somente sensores térmicos efetivamente acessíveis.

Esses componentes permanecem como telemetria interna/área avançada. O motor não deve exigir uma bateria de benchmarks em toda inicialização nem obrigar o usuário a testar cada microalteração.

## Níveis de acesso

### Android comum

Executa apenas operações concedidas a aplicativos normais. Não controla livremente CPU/GPU, governor, sysfs ou processos de outros apps. Não apresentar controles indisponíveis como botões funcionais.

### ADB/Shizuku (shell)

Permite executar apenas operações para as quais a identidade shell realmente tenha autorização. Android 9 exige inicialização de Shizuku pelo computador/ADB; após reiniciar, a inicialização deve ser refeita. A permissão shell não significa root e não garante escrita em interfaces sysfs protegidas por permissões ou SELinux.

### Root opcional

Backend separado, somente se root estiver funcional e autorizado. Mesmo com root, cada nó do kernel deve ser identificado e validado antes de habilitar controles. Não assumir caminhos ou unidades fixos sem descoberta no MHA-AL00.

## Alvo de controle do MHA-AL00

- CPU policy0: CPUs 0–3; faixa observada 533–1844 MHz.
- CPU policy4: CPUs 4–7; faixa observada 903–2362 MHz.
- GPU: ARM Mali-G71; identificar dinamicamente o nó devfreq e seus atributos antes de considerar qualquer ajuste.
- Android 9 / EMUI 9.1 / API 28.

As faixas acima foram lidas no aparelho. Elas não comprovam que o processo consegue escrevê-las.

## Ciclo obrigatório para cada ajuste

1. Descobrir o parâmetro e ler valor, unidade, mínimo, máximo e permissões.
2. Confirmar que o backend atual tem autorização efetiva de escrita e restauração.
3. Capturar snapshot original persistente.
4. Validar a proposta e seus limites de segurança.
5. Aplicar uma mudança isolada.
6. Relê-la e confirmar o valor realmente aplicado.
7. Se falhar, restaurar imediatamente e registrar o erro.
8. Ao trocar perfil, sair do modo ou acionar Restaurar, retornar ao snapshot original.
9. Manter um caminho de recuperação caso o aplicativo seja encerrado ou o aparelho reinicie.

## Segurança

- Não forçar frequência máxima contínua.
- Não desabilitar thermal throttling, limites de corrente ou proteções do firmware.
- Não mudar tensão, undervolting ou overclock na primeira implementação.
- Não alterar kernel, firmware, bootloader, partições ou drivers gráficos no fluxo normal.
- Não usar limpador de RAM nem encerramento indiscriminado de processos.
- Não simular permissões ou ganhos.
- Se a restauração não puder ser garantida, o ajuste não entra no perfil.

## Build e validação

O PC é o ambiente principal de desenvolvimento. Entregar um APK de otimização somente depois que o motor transacional e pelo menos um conjunto de ajustes tiverem sido implementados e validados no dispositivo. A validação no Mate 9 será feita em uma bateria integrada por ciclo de desenvolvimento.
