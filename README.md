# Virtual GO Plus

Aplicativo Android experimental para estudar BLE e reconstruir, de forma parcial, o perfil GATT observado em uma captura do Pokémon GO Plus original.

## Versão 0.6.0
- Mantém os dois serviços proprietários e os canais WRITE/NOTIFY testados na 0.5.0.
- Painel de diagnóstico com MTU negociado, pacotes/bytes recebidos e notificações enfileiradas, confirmadas ou com falha.
- Leitura e validação dos descritores CCCD de cada canal.
- Limite de envio manual calculado pelo MTU atual.
- Histórico ampliado para 100 eventos e opção para zerar contadores.

**Limitação:** não implementa autenticação SFIDA/AES nem contém o material criptográfico individual do acessório. Não há garantia de reconhecimento pelo Pokémon GO, captura automática ou giro de PokéStops.

Consulte [docs/PROTOCOL_RESEARCH_0.6.md](docs/PROTOCOL_RESEARCH_0.6.md) para o mapeamento e as limitações.

## Compilar
O GitHub Actions executa `gradle assembleDebug` a cada push na branch `main` e publica o APK como artefato.
