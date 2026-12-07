# Virtual GO Plus — versão 0.7.0

## Objetivo

Expandir o perfil GATT experimental com UUIDs adicionais encontrados na descoberta do GO Plus original e melhorar a observação temporal dos pacotes recebidos.

## Características observadas

| Serviço | UUID da característica | Estado nesta versão |
|---|---|---|
| A | `21c50462-67cb-63a3-5c4c-82b5b9939aec` | WRITE / WRITE NO RESPONSE |
| A | `21c50462-67cb-63a3-5c4c-82b5b9939aed` | NOTIFY + CCCD |
| A | `21c50462-67cb-63a3-5c4c-82b5b9939aee` | UUID anunciado no GATT; propriedades ainda desconhecidas |
| A | `21c50462-67cb-63a3-5c4c-82b5b9939aef` | UUID anunciado no GATT; propriedades ainda desconhecidas |
| A | `21c50462-67cb-63a3-5c4c-82b5b9939af0` | UUID anunciado no GATT; propriedades ainda desconhecidas |
| B | `bbe87709-5b89-4433-ab7f-8b8eef0d8e38` | WRITE / WRITE NO RESPONSE |
| B | `bbe87709-5b89-4433-ab7f-8b8eef0d8e39` | NOTIFY + CCCD |
| B | `bbe87709-5b89-4433-ab7f-8b8eef0d8e3a` | UUID anunciado no GATT; propriedades ainda desconhecidas |

As quatro características extras são registradas com propriedades e permissões zeradas. Isso permite testar sua presença na descoberta sem fingir que sabemos se aceitam leitura, escrita ou notificação. Elas não são usadas como canais funcionais.

## Diagnóstico RX

- Numeração sequencial dos pacotes recebidos.
- Intervalo em milissegundos desde o pacote RX anterior.
- Contadores de pacotes e bytes mantidos.
- A medição é feita no relógio monotônico do Android; não representa timestamp do acessório.

## Limitações

A versão não implementa handshake/autenticação SFIDA, não contém chave individual nem decodifica os payloads criptográficos. A presença dos UUIDs adicionais não significa que o perfil esteja completo ou que o Pokémon GO reconhecerá o aplicativo. A próxima etapa depende de confirmar as propriedades/descritores exatos e entender os payloads da sequência de inicialização, sem publicar material secreto do acessório.
