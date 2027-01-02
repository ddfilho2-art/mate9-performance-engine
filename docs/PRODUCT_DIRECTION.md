# Direção de produto — Mate 9 Performance Engine

## Definição

O Mate 9 Performance Engine é um aplicativo de otimização de desempenho do Huawei Mate 9, não um aplicativo de diagnóstico. Seu resultado principal deve ser a aplicação controlada de ajustes que melhorem responsividade, desempenho sustentado e experiência em jogos, dentro das permissões reais do aparelho.

## O que já foi construído

As versões R1/R2 desenvolveram instrumentos de leitura e benchmark para mapear o Kirin 960, os dois domínios cpufreq, a Mali-G71, OpenGL ES, memória, bateria e sinais térmicos disponíveis. Isso é infraestrutura para o motor futuro. Não é, por si só, otimização.

## Três níveis de execução

### 1. Aplicativo Android sem privilégio
Pode executar somente operações permitidas às aplicações comuns. Não pode assumir controle global de CPU/GPU, governor, sysfs ou processos de terceiros. A interface não deve apresentar ações impossíveis neste nível.

### 2. ADB/Shizuku com identidade shell
Pode dar acesso a operações de shell que o Android 9 realmente autoriza. Shizuku em Android 10 ou inferior depende de inicialização via computador/ADB e precisa ser reiniciado após reboot segundo o guia oficial. Mesmo como shell, a escrita em sysfs depende de permissões Unix e SELinux do firmware; deve ser testada, não presumida.

### 3. Root opcional
Se o aparelho vier a ter root funcional, um backend separado pode controlar interfaces de kernel graváveis. Deve guardar o estado original, aplicar perfis conservadores, verificar o resultado, monitorar limites térmicos acessíveis e restaurar o estado em falha. Root não será requisito para abrir o app.

## Profile Engine

Perfis planejados: Equilibrado, Desempenho e Jogos. Cada perfil será composto por ajustes pequenos, explicáveis e reversíveis. Não haverá preset universal cego. O motor seleciona somente parâmetros que o dispositivo expõe e que o backend atual pode alterar.

## Segurança operacional

- Salvar snapshot e hash/identificador de estado antes de aplicar.
- Validar limites e unidades de cada parâmetro.
- Aplicar sequencialmente, reler e confirmar.
- Se uma etapa falhar, desfazer as anteriores na ordem inversa.
- Não desativar thermal throttling, limites de corrente ou mecanismos de proteção.
- Não forçar frequência máxima contínua.
- Restaurar valores ao trocar perfil e fornecer ação manual de recuperação.
- Registrar qualquer ajuste, resultado, falha e rollback.

## Uso do diagnóstico

Os módulos R1/R2 permanecem internos/avançados. Servem para inventariar capacidades, estabelecer baseline e verificar resultados antes/depois. O usuário não deve precisar rodar benchmarks a cada pequeno commit; cada ciclo será validado no PC e entregue em bateria consolidada no aparelho.

## Proibições de produto

Não apresentar menus de Configurações como otimização. Não incluir botões placebo. Não vender encerramento indiscriminado de apps ou "RAM cleaner" como ganho. Não atribuir FPS a draws/s. Não misturar com Mate 9 Vulkan Engine.
