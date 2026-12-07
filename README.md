# Virtual GO Plus

Aplicativo Android experimental para estudar Bluetooth Low Energy (BLE) no Samsung Galaxy S24.

## Estado atual

- [x] Estrutura Android/Kotlin inicial
- [x] Tela de diagnóstico BLE
- [x] Teste de publicidade BLE periférica
- [ ] Servidor GATT experimental
- [ ] Análise do protocolo legítimo do Pokémon GO Plus original
- [ ] Avaliação de compatibilidade e autenticação Plus+

**Importante:** esta versão não se identifica como Pokémon GO Plus/Plus+ e não captura Pokémon nem gira PokéStops. O UUID anunciado é apenas de teste. Compatibilidade com o Pokémon GO não está garantida.

## Compilar

O GitHub Actions executa `gradle assembleDebug` a cada push na branch `main` e publica o APK como artefato da execução.
