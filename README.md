# Mate 9 Performance Engine

Motor de otimização de desempenho para o Huawei Mate 9 MHA-AL00 (Kirin 960 / hi3660 / Mali-G71, Android 9 / EMUI 9.1).

## Objetivo principal

Aplicar perfis e ajustes reais de desempenho no próprio aparelho, com controle explícito do usuário, verificação dos parâmetros antes/depois, proteção térmica e possibilidade de restaurar exatamente os valores anteriores.

O diagnóstico não é o produto final. Os módulos R1/R2 de CPU, memória, GPU, EGL, bateria e temperatura são infraestrutura interna para detectar capacidades, escolher ajustes compatíveis e comprovar seus efeitos.

## Estado atual honesto

- As versões 0.1.0–0.9.0 construíram uma base de identificação e medição do Mate 9.
- A versão 1.0.0 com atalhos para telas de Configurações foi uma direção incorreta e está sendo retirada.
- Ainda não existe um motor de ajustes de CPU/GPU validado no MHA-AL00.
- Não distribuir APK como "otimizador" até existirem ações reais, verificadas e reversíveis.

## Alvo técnico do aparelho

- CPU: 8 núcleos; o sistema expôs dois domínios cpufreq: policy0 (CPU0–3, até 1844 MHz) e policy4 (CPU4–7, até 2362 MHz).
- GPU: ARM Mali-G71; driver ARM v1.r14p0; OpenGL ES 3.2 confirmado.
- Sistema: Android 9 / EMUI 9.1 / API 28.
- Os valores observados são leituras do aparelho, não autorização de escrita.

## Arquitetura por nível de acesso

1. Android comum (sem privilégio): somente recursos oficialmente concedidos ao aplicativo. Não alegar controle global de CPU, GPU, governor ou processos.
2. ADB/Shizuku (shell): avaliar comandos e permissões realmente disponíveis no Android 9/EMUI 9.1. Não presumir que o UID shell pode escrever em sysfs ou no Power HAL.
3. Root (opcional, se futuramente disponível): backend separado para parâmetros de kernel que aceitem escrita, com leitura prévia, limites conservadores, rollback e proteção térmica. Nunca exigir root para abrir o app.

## Entregas do verdadeiro motor

- Perfis selecionáveis (Equilibrado, Desempenho e Jogos), com descrição do efeito e custo de bateria/temperatura.
- Detecção da capacidade e autorização de cada ajuste antes de habilitá-lo.
- Ajustes aplicáveis ao Kirin 960 e à Mali-G71 somente quando o firmware/kernel permitir.
- Captura dos valores originais, aplicação transacional, confirmação pós-escrita, histórico e botão Restaurar.
- Proteção térmica e energética; nunca desabilitar thermal throttling ou limites de segurança.
- Relatório antes/depois como comprovação secundária, não como objetivo principal.

## Regras permanentes

- Não misturar com o repositório Mate 9 Vulkan Engine.
- Não trocar driver gráfico, kernel, firmware, bootloader ou partições como parte de um perfil normal.
- Não usar "RAM cleaner", encerramento indiscriminado de processos ou resultados sintéticos como falsa otimização.
- Não forçar clocks máximos continuamente nem desligar mecanismos térmicos.
- Toda alteração deve ser explícita, reversível e auditável.
- Um ajuste que não possa ser lido, aplicado e restaurado com segurança fica indisponível, não simulado.

## Desenvolvimento e validação

O PC é o ambiente de desenvolvimento e compilação. O Mate 9 recebe apenas builds consolidados, depois de revisão de código e validação CI. Os testes no aparelho devem ser uma bateria integrada após um bloco funcional, sem microtestes repetidos.
