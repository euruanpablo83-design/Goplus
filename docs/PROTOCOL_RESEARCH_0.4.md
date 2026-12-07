# Virtual GO Plus — versão 0.4.0

Laboratório Android BLE experimental para estudar periféricos GATT e inspecionar pacotes.

## Novidades
- Captura de escritas recebidas via GATT.
- Exibição do tamanho, bytes HEX e representação ASCII.
- Histórico de até 40 eventos.
- Envio manual de notificações de teste em HEX (até 20 bytes por pacote).
- Indicação simples de alguns prefixos documentados; não é um decodificador completo.

## Limitação importante: Pokémon GO Plus original
O Pokémon GO Plus original usa serviços BLE Battery, LED/Button e Certification (SFIDA). A documentação pública descreve um handshake AES e material individual do dispositivo (blob/chave e endereço Bluetooth). Capturas BLE por si só não revelam a chave secreta. Portanto, esta versão **não autentica no Pokémon GO e não é um GO Plus funcional**.

As UUIDs atualmente usadas pelo app (prefixo 7f5100...) são UUIDs experimentais para testes com nRF Connect; não são as UUIDs oficiais SFIDA do acessório original.

## Referências públicas
- Tinyhack, Reverse Engineering Pokémon GO Plus: https://tinyhack.com/2018/11/21/reverse-engineering-pokemon-go-plus/
- yohanes/pgpemu: https://github.com/yohanes/pgpemu
- durnerj/PoGo-Plus-BLE: https://github.com/durnerj/PoGo-Plus-BLE (sniffs históricos; o README relata que a implementação não completava o handshake)
- spezifisch/pgpemu: https://github.com/spezifisch/pgpemu

## Próxima etapa
Obter uma captura HCI do GO Plus original pareado com Pokémon GO. Para uma emulação fiel também será necessário o material específico do próprio dispositivo. Não colocar chaves privadas em repositório público.
