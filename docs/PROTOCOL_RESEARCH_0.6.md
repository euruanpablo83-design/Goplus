# Virtual GO Plus — versão 0.6.0

Laboratório Android BLE experimental. Esta versão preserva o perfil GATT parcial da 0.5.0 e acrescenta instrumentação para observar o comportamento da conexão com clientes BLE de teste.

## Perfil observado

| Serviço | UUID do serviço | Operação | UUID da característica |
|---|---|---|---|
| A | `21c50462-67cb-63a3-5c4c-82b5b9939aeb` | Write | `21c50462-67cb-63a3-5c4c-82b5b9939aec` |
| A | idem | Notify | `21c50462-67cb-63a3-5c4c-82b5b9939aed` |
| B | `bbe87709-5b89-4433-ab7f-8b8eef0d8e37` | Write | `bbe87709-5b89-4433-ab7f-8b8eef0d8e38` |
| B | idem | Notify | `bbe87709-5b89-4433-ab7f-8b8eef0d8e39` |

## Novidades 0.6.0

- Exibe MTU negociado e limite de payload ATT usado no envio manual de notificações.
- Conta pacotes e bytes recebidos nos canais de escrita.
- Separa notificações enfileiradas, confirmadas pelo stack BLE e notificações com falha.
- Responde a leituras do descritor CCCD com o estado atual de cada canal.
- Valida os valores habilitado/desabilitado do CCCD.
- Histórico de até 100 eventos e botão para zerar os contadores.

A confirmação de notificação pelo stack BLE indica apenas o resultado de entrega na camada Bluetooth; não prova que o aplicativo Pokémon GO aceitou ou interpretou o conteúdo.

## Limitações e segurança

Esta versão ainda não implementa o handshake/autenticação SFIDA, não contém a chave/material criptográfico individual do acessório e não reproduz os estados operacionais completos. O anúncio BLE continua divulgando apenas o serviço A, pois dois UUIDs de 128 bits não cabem juntos em um anúncio legacy de 31 bytes. O Android atribui handles próprios ao servidor GATT.

Não foram inventados significados para os payloads capturados. Não publicar endereços Bluetooth, dumps SMP, chaves ou blobs individuais do acessório. Os payloads da captura do usuário não foram incluídos no repositório.

**Não há garantia de reconhecimento pelo Pokémon GO, captura automática ou giro de PokéStops.**
