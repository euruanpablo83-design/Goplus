# Virtual GO Plus — versão 0.5.0

Laboratório Android BLE experimental. Esta versão substitui os UUIDs de teste da 0.4.0 por um perfil GATT parcial reconstruído da captura HCI do Pokémon GO Plus original fornecida pelo usuário.

## Perfil observado na captura

Foram observados dois serviços proprietários e tráfego ATT nos seguintes handles de valor:

| Serviço | UUID do serviço | Operação observada | UUID da característica |
|---|---|---|---|
| A | `21c50462-67cb-63a3-5c4c-82b5b9939aeb` | Write no handle 0x0016 | `21c50462-67cb-63a3-5c4c-82b5b9939aec` |
| A | idem | Notify no handle 0x0018 | `21c50462-67cb-63a3-5c4c-82b5b9939aed` |
| B | `bbe87709-5b89-4433-ab7f-8b8eef0d8e37` | Write no handle 0x0022 | `bbe87709-5b89-4433-ab7f-8b8eef0d8e38` |
| B | idem | Notify no handle 0x0024 | `bbe87709-5b89-4433-ab7f-8b8eef0d8e39` |

Descritores CCCD foram observados nos handles 0x0019 e 0x0025. A ordem e os handles acima descrevem o periférico capturado; o Android não permite fixar os mesmos handles no GATT Server do app. Clientes devem descobrir os serviços e características por UUID.

## Novidades 0.5.0
- Dois serviços GATT proprietários observados na captura.
- Características de escrita e notificação para os dois canais observados.
- CCCD independente para habilitar notificações em cada canal.
- Registro de pacotes recebidos com canal, tamanho, HEX e ASCII.
- Envio manual de notificações de teste selecionando o canal A ou B.
- Histórico ampliado para 60 eventos.
- Respostas ATT de escrita separadas de qualquer resposta do protocolo da aplicação; o app não inventa ACK SFIDA.

## O que a captura ainda não prova
A sequência inicial de escritas no canal B e notificações subsequentes foi observada durante a conexão real. Mais tarde houve escritas no canal A e notificações periódicas de três bytes. A sessão também continha pareamento BLE/SMP. Não atribuímos significado definitivo a cada payload nem afirmamos que um pacote específico representa captura, giro ou autenticação.

## Limitações
Esta versão implementa somente uma estrutura GATT parcial. Não implementa o handshake/autenticação SFIDA, não contém a chave/material criptográfico individual do acessório e não reproduz os estados operacionais completos. Os UUIDs foram reconstruídos a partir da captura, mas propriedades/fluxos não observados não foram inventados. O anúncio BLE atual anuncia apenas o serviço A, pois dois UUIDs de 128 bits não cabem juntos em um anúncio legacy de 31 bytes. O Android atribui handles próprios ao servidor.

**Não é possível afirmar que a 0.5.0 será reconhecida pelo Pokémon GO ou que capturará Pokémon/girará PokéStops.** O objetivo é avançar o laboratório GATT e permitir testes controlados com nRF Connect e aparelhos compatíveis.

## Referências públicas
- Tinyhack, Reverse Engineering Pokémon GO Plus: https://tinyhack.com/2018/11/21/reverse-engineering-pokemon-go-plus/
- yohanes/pgpemu: https://github.com/yohanes/pgpemu
- durnerj/PoGo-Plus-BLE: https://github.com/durnerj/PoGo-Plus-BLE
- spezifisch/pgpemu: https://github.com/spezifisch/pgpemu

## Segurança
Não publicar endereços Bluetooth, dumps SMP, chaves ou blobs individuais do acessório. Os payloads da captura do usuário não foram incluídos neste repositório.
