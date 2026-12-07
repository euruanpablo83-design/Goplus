# Virtual GO Plus

Aplicativo Android experimental para estudar BLE e reconstruir, de forma parcial, o perfil GATT observado em uma captura do Pokémon GO Plus original.

## Versão 0.7.0
- Preserva os dois serviços e os canais WRITE/NOTIFY validados nas versões anteriores.
- Inclui quatro UUIDs adicionais observados na descoberta GATT, mantidos como características opacas até confirmar suas propriedades.
- Mostra sequência e intervalo temporal entre pacotes recebidos.
- Mantém MTU, contadores RX/TX, estado CCCD e histórico de diagnóstico.

**Limitação:** não implementa autenticação SFIDA/AES nem contém o material criptográfico individual do acessório. Não há garantia de reconhecimento pelo Pokémon GO, captura automática ou giro de PokéStops.

Consulte [docs/PROTOCOL_RESEARCH_0.7.md](docs/PROTOCOL_RESEARCH_0.7.md) para o mapeamento e as limitações.

## Compilar
O GitHub Actions executa `gradle assembleDebug` a cada push na branch `main` e publica o APK como artefato.
