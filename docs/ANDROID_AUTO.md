# Android Auto — integração inicial (experimental)

O serviço nativo de projeção usa AndroidX Car App Library e compartilha o GPS, a sessão de rota e a voz com o ViaVox móvel. Não é espelhamento da interface Compose. A abertura do painel não inicia GPS. O host é validado por assinatura.

Disponível nesta etapa: painel de localização e velocidade, instruções textuais da rota ativa, repetição de voz, consultas ao redor/à frente, busca de destinos, confirmação e início/encerramento da rota utilizando o motor existente.

Limites: não há mapa renderizado no painel, integração de manobras com o cluster, NavigationTemplate, suporte a Android Automotive OS nem certificação Google Play. Esta etapa não constitui uma implementação completa da categoria de navegação para publicação. O GPS pode precisar ser iniciado no celular por restrições de permissões em segundo plano.

## Validação antes de integrar
- CI: assembleDebug e testDebugUnitTest. Não usa a chave persistente de publicação.
- DHU: conectar o telefone, confirmar a presença do ícone, abrir painel sem GPS, conceder permissão no telefone, iniciar GPS, buscar e confirmar destino parado, validar rota/voz no celular e no carro, cancelar rota, testar perda de GPS/rede e desconexão.
- Veículo real: distribuir por fonte confiável (Google Play, faixa de testes internos); a opção fontes desconhecidas não se aplica a apps Car App Library. Não confundir APK instalado manualmente com disponibilidade garantida no painel.
- Próxima etapa: mapa real sobre SurfaceCallback, NavigationTemplate e NavigationManager, orientação de manobras/ETA, teste DHU e critérios de qualidade para navegação.

Referências: https://developer.android.com/training/cars/apps/navigation e https://developer.android.com/training/cars/testing.
