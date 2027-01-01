# Mate 9 Performance Engine

Aplicativo Android independente para diagnóstico técnico e avaliação segura de desempenho do Huawei Mate 9 (MHA-AL00 / Kirin 960 / Mali-G71 MP8).

## Escopo inicial

- Primeira versão sem root e sem alteração de partições, kernel ou parâmetros do sistema.
- Diagnóstico somente leitura, respeitando as permissões disponíveis no Android 9 (API 28).
- Relatórios copiáveis R1-A a R1-E: dispositivo/firmware, CPU, memória/bateria/armazenamento, EGL/OpenGL ES real e bateria curta de desempenho CPU/memória/GPU com sensores térmicos best-effort.
- Toda leitura não disponível será identificada como indisponível ou restrita; o app não presumirá valores.

## Segurança

Este projeto não desbloqueia bootloader, não instala módulos, não altera frequências e não desativa serviços do fabricante. Recursos que exigirem ADB ou root serão apenas documentados para avaliação futura.

## Estado

Em desenvolvimento. Nenhum APK de produção foi publicado ainda.


## Versão 0.4.0 — bateria avançada R1-E

- CPU single-core e multicore em três rodadas, com média e variação.
- Memória: cópias de 64 KiB, 1 MiB e 8 MiB, com verificação amostral de integridade.
- GPU: shader fragment mais intenso em 256², 512² e 768², com `glFinish` a cada lote de 32 desenhos.
- Resultados são métricas sintéticas de comparação no mesmo aparelho; não equivalem a FPS nem a benchmarks padronizados.
- Testes curtos, sem root e sem modificar frequências, governor, kernel ou configurações do sistema.


## Versão 0.5.0 — monitoramento R1-F

- Durante cada rodada de CPU single-core e multicore, coleta snapshots das frequências atuais por núcleo via sysfs, em intervalo aproximado de 100 ms.
- Relata mínimo, média, máximo observado e quantidade de amostras por núcleo, identificando o grupo apenas pelo limite máximo de frequência observável.
- Não fixa afinidade, não controla frequências e não garante que a leitura instantânea corresponda ao clock efetivo durante todo o intervalo.
- A amostragem é best-effort: núcleos ou frequências sem permissão de leitura aparecem como indisponíveis.
- O monitor acrescenta uma pequena carga de leitura durante os testes; comparar preferencialmente versões que usem o mesmo método.


## Versão 0.6.0 — R1-F2 por política cpufreq

- Substitui a apresentação por núcleo por coleta de domínios/policies cpufreq, lendo cada policy uma única vez por amostra.
- Registra CPUs relacionadas/afetadas, governor e limites mínimo/máximo quando acessíveis.
- Em kernels sem `policyN`, usa os caminhos `cpuN/cpufreq` e tenta deduplicar links para um mesmo diretório real.
- Frequência atual continua sendo snapshot sysfs best-effort; não identifica a thread executada nem representa clock efetivo contínuo.
- Nenhum parâmetro é alterado; sem root e somente leitura.


## Versão 0.7.0 — R1-G térmico e memória repetível

- Diagnóstico térmico read-only: enumera zonas expostas em /sys/class/thermal, registra tipo e temperatura apenas quando a leitura e unidade são plausíveis; não presume que uma zona seja CPU ou GPU sem identificação explícita.
- Distingue zonas legíveis de zonas indisponíveis/restritas.
- Benchmark de memória passa a executar aquecimento curto e três rodadas temporizadas por tamanho (64 KiB, 1 MiB e 8 MiB).
- Relata mínimo, mediana, máximo, dispersão entre rodadas e integridade amostral.
- Resultados com dispersão acima de 15% recebem aviso de instabilidade.
- Mantém rootless, somente leitura e sem alteração de frequência, governor ou kernel.
