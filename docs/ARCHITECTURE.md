# Arquitetura inicial

- Android nativo em Java, sem dependências de terceiros na primeira iteração.
- minSdk 28 (Android 9), compatível com o Mate 9 MHA-AL00 informado.
- Coleta somente leitura; sem root, sem ADB embutido e sem escrita em sysfs.
- Toda leitura privilegiada ou ausente retorna indisponível, nunca um valor presumido.

## Componentes
- Diagnostics: coleta agregada dos relatórios R1-A, R1-B e R1-C.
- MainActivity: interface simples e cópia para área de transferência.
- Próxima etapa: separar coletores CPU/GPU, memória, bateria e térmica; acrescentar contexto EGL/OpenGL ES real.

## Limitações
- Frequências em /sys podem ser bloqueadas por SELinux/permissões do fabricante.
- reqGlEsVersion indica capacidade declarada, não o renderer ativo.
- API térmica pública não está disponível no API 28.
- Corrente e contador de energia podem retornar valores sentinela ou indisponíveis.
