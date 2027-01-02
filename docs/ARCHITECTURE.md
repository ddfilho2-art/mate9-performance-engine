# Arquitetura — Mate 9 Performance Engine

## Princípio

O produto é um motor de otimização do MHA-AL00. Diagnóstico e benchmarks são instrumentos internos. Cada ação deve alterar algo real, apresentar o resultado e permitir restauração quando aplicável.

## Backends

- Android comum: somente APIs permitidas ao aplicativo.
- Shizuku UserService: executa código como UID shell/ADB (2000) ou root (0), conforme a forma como o servidor foi iniciado. Shell não é root e as permissões variam por Android, DAC e SELinux.
- Root: possibilidade futura e separada; não é necessário para abrir o aplicativo.

## Componentes atuais

- PrivilegedOptimizerService: identidade do processo, inventário CPU cpufreq/GPU devfreq e comandos ART permitidos.
- IOptimizerService: contrato AIDL para chamadas limitadas e explícitas.
- MainActivity: interface do motor, conexão Shizuku, seleção de aplicativos e área técnica avançada.
- Diagnostics, EglDiagnostics, PerformanceDiagnostics, CpuThreadSampler, ThermalDiagnostics: instrumentação R1/R2 preservada.

## Otimização ART

O serviço aceita somente:
- cmd package compile -m speed-profile <package>;
- cmd package compile --reset <package>.

O nome do pacote é validado e os argumentos são passados como vetor, sem shell concatenado. Não há compilação de todos os aplicativos, modo speed ou force. O Package Manager pode recusar a operação na EMUI; o resultado bruto e o código de saída são mostrados.

## Inventário CPU/GPU

O serviço descobre dinamicamente:
- /sys/devices/system/cpu/cpufreq/policyN;
- fallback /sys/devices/system/cpu/cpuN/cpufreq;
- /sys/class/devfreq/*.

Para cada nó, lê apenas atributos conhecidos, testa R_OK/W_OK pelo backend e consulta mode/uid/gid. W_OK não é prova conclusiva de escrita; nenhum write é tentado no inventário.

## Motor CPU/GPU — ainda não habilitado

Antes de adicionar qualquer perfil:
1. descobrir o nó e unidade exatos;
2. comprovar autorização de escrita;
3. salvar snapshot original;
4. validar limites e preservação das proteções térmicas;
5. aplicar um parâmetro por vez e reler;
6. testar restauração após sucesso, falha, crash e parada do Shizuku;
7. bloquear o perfil se a recuperação não for confiável.

## Segurança

- Não forçar clock máximo contínuo.
- Não desativar thermal throttling, limites de corrente ou proteções do firmware.
- Não mudar tensão, kernel, firmware, bootloader, partições ou drivers gráficos.
- Não usar limpador de RAM nem encerrar processos indiscriminadamente.
- Não executar comandos arbitrários vindos da interface.
- Não misturar com o projeto Mate 9 Vulkan Engine.
