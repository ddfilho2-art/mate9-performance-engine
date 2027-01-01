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
