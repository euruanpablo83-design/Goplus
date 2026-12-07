# Virtual GO Plus

Aplicativo Android experimental para estudar BLE e reconstruir, de forma parcial, o perfil GATT observado em uma captura do Pokémon GO Plus original.

## Versão 0.5.0
- Dois serviços proprietários reconstruídos da captura.
- Canais WRITE e NOTIFY observados.
- CCCD separado por canal.
- Visualização HEX/ASCII dos pacotes recebidos.
- Notificações manuais de teste pelo canal A ou B.

**Limitação:** não implementa autenticação SFIDA/AES nem contém o material criptográfico individual do acessório. Não há garantia de reconhecimento pelo Pokémon GO, captura automática ou giro de PokéStops.

Consulte [docs/PROTOCOL_RESEARCH_0.5.md](docs/PROTOCOL_RESEARCH_0.5.md) para o mapeamento e as limitações.

## Compilar
O GitHub Actions executa `gradle assembleDebug` a cada push na branch `main` e publica o APK como artefato.
