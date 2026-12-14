# Android Auto — integração inicial (experimental)

O serviço nativo de projeção usa AndroidX Car App Library e compartilha o GPS, a sessão de rota e a voz com o ViaVox móvel. Não é espelhamento da interface Compose. A abertura do painel não inicia GPS. O host é validado por assinatura.

Disponível nesta etapa: painel de localização e velocidade, instruções textuais da rota ativa, repetição de voz, consultas ao redor/à frente, busca de destinos, confirmação e início/encerramento da rota utilizando o motor existente.

Durante uma rota ativa, NavigationTemplate renderiza tiles reais, posição e geometria da rota pela superfície do host. NavigationManager sincroniza a sessão, aceita cancelamento pelo host e envia instruções textuais e estimativas de tempo derivadas do trajeto. As instruções de rota levam seta estruturada de manobra (tipo OSRM preservado no passo da rota, inclusive número da saída da rotatória) e o mapa do carro tem modo noturno (host em modo noite ou 18:30-05:30 local, com o mesmo filtro de tiles do celular quando não há chave CARTO). Limites: sem rotas simuladas de homologação, suporte a Android Automotive OS ou certificação Google Play. Esta etapa não constitui uma implementação completa da categoria de navegação para publicação. O GPS pode precisar ser iniciado no celular por restrições de permissões em segundo plano.

## Validação antes de integrar
- CI: assembleDebug e testDebugUnitTest. Não usa a chave persistente de publicação.
- DHU: conectar o telefone, confirmar a presença do ícone, abrir painel sem GPS, conceder permissão no telefone, iniciar GPS, buscar e confirmar destino parado, validar rota/voz no celular e no carro, cancelar rota, testar perda de GPS/rede e desconexão.
- Veículo real: distribuir por fonte confiável (Google Play, faixa de testes internos); a opção fontes desconhecidas não se aplica a apps Car App Library. Não confundir APK instalado manualmente com disponibilidade garantida no painel.
- Próxima etapa: câmera adaptativa, simulação de homologação, teste DHU e critérios de qualidade para navegação.

Referências: https://developer.android.com/training/cars/apps/navigation e https://developer.android.com/training/cars/testing.

## Seletor de CICOM no mapa

No celular, o mapa tem seletor de CICOM com a mesma dinâmica do projeto Cicom: automática (destaca a CICOM onde o motorista está, sem máscara), manual de 1ª a 30ª (área em âmbar, máscara escura fora dela e zoom enquadrado), todas as áreas ou desligado. A seleção fica salva no aparelho.

No Android Auto, a tela inicial abre direto no mapa (MapWithContentTemplate em hosts Car API 7+; hosts antigos mantêm o painel) com a CICOM onde o motorista está fixada: setores em âmbar, máscara escura fora da área e zoom enquadrado nela. Ao sair da área fixada — 3 correções de GPS consecutivas fora dela, para não disparar com oscilação na divisa — o app avisa por voz e na tela, dizendo a CICOM atual; a borda fica vermelha até voltar, e o retorno também é avisado. O botão "Fixar CICOM atual" move a área fixada para onde o motorista está. Durante rota ativa o zoom volta ao de navegação, mantendo o destaque da área.
