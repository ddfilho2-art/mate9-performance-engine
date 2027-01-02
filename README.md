# Mate 9 Performance Engine

Motor de otimização de desempenho para o Huawei Mate 9 MHA-AL00 (Kirin 960 / hi3660 / Mali-G71, Android 9 / EMUI 9.1).

## Objetivo

Melhorar a execução dos aplicativos e, quando o firmware permitir, otimizar o uso dos domínios CPU e GPU. Diagnóstico e benchmarks são ferramentas internas de engenharia, não a função principal do produto.

## v0.10.0 — backend Shizuku e primeira ação de otimização

- Integração Shizuku API 13.1.5, com UserService no contexto do backend ADB/shell ou root.
- Identificação do UID e contexto SELinux do backend.
- Inventário somente leitura das políticas CPU cpufreq e dispositivos GPU devfreq, com valores, limites, permissões DAC/SELinux e distinção entre leitura e escrita.
- Otimização ART speed-profile para aplicativos de usuário selecionados, usando o Package Manager do Android 9.
- Restauração de compilação padrão por pacote com Package Manager compile --reset.
- Nenhuma escrita em sysfs, nenhuma alteração de frequência/governor e nenhuma modificação do kernel nesta versão.

## Próxima etapa do motor CPU/GPU

O Mate 9 já foi identificado com policy0 (CPU0–3, máximo observado 1844 MHz), policy4 (CPU4–7, máximo observado 2362 MHz) e Mali-G71. O inventário Shizuku deve confirmar quais interfaces são realmente acessíveis pelo backend. Não se assume que UID shell pode escrever em sysfs; isso depende de permissões Unix e SELinux do EMUI 9.1.

Somente parâmetros com capacidade de escrita comprovada, limites lidos, validação pós-aplicação e restauração segura poderão entrar nos perfis Equilibrado, Desempenho e Jogos.

## Limites e segurança

- O Android 9 não permite a aplicativos comuns controlar livremente CPU/GPU, governor ou processos de terceiros.
- Shizuku no Android 9 requer instalação e inicialização manual pelo computador/ADB; após reiniciar o telefone, o servidor precisa ser iniciado novamente.
- A permissão ADB não equivale a root.
- A checagem W_OK é preliminar e não prova que o driver aceitará uma escrita. Nesta versão não tentamos escrever nos nós do kernel.
- ART speed-profile atua somente no pacote escolhido; não promete ganho de FPS ou aumento de frequência.
- Não há limpador de RAM nem encerramento indiscriminado de processos.
- Não desativar thermal throttling, limites de corrente ou proteções do firmware.
- Não alterar bootloader, partições, firmware, kernel ou drivers gráficos.
- Não misturar com o repositório Mate 9 Vulkan Engine.

## Build e validação

O PC é o ambiente de compilação. O Mate 9 recebe builds consolidados, depois de revisão de código e CI. Os testes manuais do usuário devem ser agrupados por bloco funcional.
