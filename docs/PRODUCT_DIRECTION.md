# Direção de produto — Mate 9 Performance Engine

## Definição

O Mate 9 Performance Engine é um motor de otimização de desempenho para o Huawei Mate 9 MHA-AL00. O núcleo do produto é melhorar responsividade e desempenho sustentado em aplicativos e jogos; CPU/GPU são o foco principal. Diagnósticos e benchmarks são ferramentas internas para descobrir capacidades e comprovar resultados.

## Alvo conhecido

- Kirin 960 / hi3660, oito núcleos.
- policy0 (CPU0–3, máximo observado 1844 MHz) e policy4 (CPU4–7, máximo observado 2362 MHz).
- GPU Mali-G71, driver ARM v1.r14p0, OpenGL ES 3.2.
- Android 9 / EMUI 9.1 / API 28.

## Primeira camada operacional

- Shizuku fornece um backend shell/ADB opcional no Android 9; precisa ser iniciado manualmente pelo computador e reiniciado após reboot.
- ART speed-profile é uma ação complementar por aplicativo.
- O motor enumera interfaces CPU/GPU dinamicamente e verifica permissões sem escrever nelas.
- O app não chama atalhos de Configurações e não apresenta capacidade não comprovada como botão de otimização.

## Próxima prioridade

Confirmar quais controles CPU policy0/policy4 e GPU devfreq podem ser controlados com o backend disponível. Depois implementar perfis reais, com snapshot, limites, verificação e restauração. Se o firmware impedir escrita shell, o controle correspondente ficará indisponível nesta fase; não se simula root.

## Perfis planejados

- Equilibrado: foco em responsividade e consumo razoável.
- Desempenho: ajustes moderados quando suportados.
- Jogos: ajustes temporários para CPU/GPU com mecanismos térmicos intactos.

## Segurança

- Não forçar frequência máxima contínua.
- Não desativar thermal throttling, limites de corrente ou proteções do firmware.
- Não alterar tensão, bootloader, partições, firmware, kernel ou driver gráfico.
- Não usar limpador de RAM nem encerramento indiscriminado de processos.
- Não misturar com o projeto Mate 9 Vulkan Engine.
