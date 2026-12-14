# Android Auto — integração inicial (experimental)

O serviço nativo de projeção usa AndroidX Car App Library e compartilha o GPS, a sessão de rota e a voz com o ViaVox móvel. Não é espelhamento da interface Compose. A abertura do painel não inicia GPS. O host é validado por assinatura.

Disponível nesta etapa: painel de localização e velocidade, instruções textuais da rota ativa, repetição de voz, consultas ao redor/à frente, busca de destinos, confirmação e início/encerramento da rota utilizando o motor existente.

Durante uma rota ativa, NavigationTemplate renderiza tiles reais, posição e geometria da rota pela superfície do host. NavigationManager sincroniza a sessão, aceita cancelamento pelo host e envia instruções textuais e estimativas de tempo derivadas do trajeto. Limites: sem setas estruturadas de manobra, rotas simuladas de homologação, modo noturno específico para o carro, suporte a Android Automotive OS ou certificação Google Play. Esta etapa não constitui uma implementação completa da categoria de navegação para publicação. O GPS pode precisar ser iniciado no celular por restrições de permissões em segundo plano.

## Validação antes de integrar
- CI: assembleDebug e testDebugUnitTest. Não usa a chave persistente de publicação.
- DHU: conectar o telefone, confirmar a presença do ícone, abrir painel sem GPS, conceder permissão no telefone, iniciar GPS, buscar e confirmar destino parado, validar rota/voz no celular e no carro, cancelar rota, testar perda de GPS/rede e desconexão.
- Veículo real: distribuir por fonte confiável (Google Play, faixa de testes internos); a opção fontes desconhecidas não se aplica a apps Car App Library. Não confundir APK instalado manualmente com disponibilidade garantida no painel.
- Próxima etapa: manobras estruturadas, câmera adaptativa, modo noturno, simulação de homologação, teste DHU e critérios de qualidade para navegação.

Referências: https://developer.android.com/training/cars/apps/navigation e https://developer.android.com/training/cars/testing.

## Seletor de CICOM no mapa

No celular, o mapa tem seletor de CICOM com a mesma dinâmica do projeto Cicom: automática (destaca a CICOM onde o motorista está, sem máscara), manual de 1ª a 30ª (área em âmbar, máscara escura fora dela e zoom enquadrado), todas as áreas ou desligado. A seleção fica salva no aparelho. A superfície do Android Auto ainda não desenha os polígonos de CICOM — ela projeta tiles, posição e rota; levar o destaque da CICOM atual/selecionada para o painel é a próxima etapa dessa frente.
