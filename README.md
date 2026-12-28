# LagLegalMastery

Plugin Paper do servidor [LagLegal](https://github.com/RafaelQuadros1/laglegal). Cuida da maestria de itens, do altar, da pesca, das lutas e do lobby.

Funciona em Paper **26.3** com Java **25**. Este repositório entra no `laglegal` como submodule, em `plugins-src\mastery`.

## O que ele faz

| Área | Resumo | Detalhes |
| --- | --- | --- |
| Maestria | árvore de talentos para 16 tipos de item, paga em níveis de XP | [MAESTRIA.md](docs/MAESTRIA.md) |
| Altar | sobe encantamentos acima do máximo vanilla | [MAESTRIA.md](docs/MAESTRIA.md#altar-dos-encantamentos) |
| Habilidades | uma habilidade especial por item, no nível 50 | [MAESTRIA.md](docs/MAESTRIA.md#habilidades-especiais) |
| Pesca | bolsinhas, iscas, estoque e pesca automática | [PESCA.md](docs/PESCA.md) |
| Arena | sete bosses em ilhas próprias, solo ou em grupo | [LUTAS.md](docs/LUTAS.md#arena) |
| Raids | elites e bosses vanilla com três fases | [LUTAS.md](docs/LUTAS.md#elites) |
| Lobby e mundo | regras do hub, placares, `/overworld`, limpeza do chão | [LOBBY.md](docs/LOBBY.md) |

Referências: [CONFIG.md](docs/CONFIG.md) (cada chave do `config.yml`) e [DESENVOLVIMENTO.md](docs/DESENVOLVIMENTO.md) (código, dados salvos e testes).

## Comandos

| Comando | Quem | O que faz |
| --- | --- | --- |
| `/overworld`, `/mundo` | todos, só no hub | volta para a última posição no Overworld |
| `/pescaauto` | todos | liga e desliga a pesca automática |
| `/kitmaestria <jogador>` | permissão `minecraft.command.give` | equipa o jogador com o melhor equipamento com maestria |

## Dependências

- **Multiverse-Core:** cria os mundos `hub`, `bosses_ilhas` e `bosses_arenas`. O plugin carrega antes dele, porque fornece o gerador de mundo vazio.
- **[laglegal-mobs](https://github.com/RafaelQuadros1/laglegal-mobs):** calcula o nível do jogador (`ll.lv50`) e faz nascer os elites. Sem ele o plugin liga, mas ninguém passa no nível mínimo da arena e das habilidades, e não há elites.

Os nomes compartilhados com o datapack estão no [contrato](https://github.com/RafaelQuadros1/laglegal/blob/main/docs/ARQUITETURA.md#contrato-entre-o-plugin-e-o-laglegal-mobs). Mudar um deles pede commit nos dois repositórios.

## Compilar

Precisa de um JDK 25 e do clone completo do `laglegal`: o `build.ps1` usa os jars de `..\..\server`, que só existem depois que o servidor ligou uma vez.

```powershell
.\build.ps1 -Jdk ..\..\tools\jdk\jdk-25.0.5.1+2
```

O script compila, roda o `TreeTest` e gera `build\LagLegalMastery.jar`. A pasta `build\` é apagada a cada execução.

## Instalar

1. Desligue o servidor.
2. Copie `build\LagLegalMastery.jar` para `server\plugins\`.
3. Ligue o servidor.

Nunca troque o jar com `/reload`. O config usado é `server\plugins\LagLegalMastery\config.yml`; o jar só o cria quando ele não existe.
