# config.yml

O servidor lê `server\plugins\LagLegalMastery\config.yml`. O arquivo `resources\config.yml` deste repositório é o padrão que vai dentro do jar.

- **Mudou um valor:** edite o arquivo do servidor e reinicie.
- **Chave nova ou alterada no código:** atualize os dois arquivos, mantendo os valores do servidor.
- **Chave que falta no arquivo do servidor:** vale o valor do jar. Por isso, apagar uma seção não desliga o recurso.
- **Exceções:** sem estas chaves vale um padrão do código, diferente do jar: `arena.summons-per-day` = 2, `arena.world` = `bosses` e `altar.caps.*` = 0 (o altar não sobe o encantamento). Não as remova.

## Maestria

| Chave | Padrão | O que faz |
| --- | --- | --- |
| `max-points` | 10 | talentos por item, de 24 |
| `items-per-day` | 0 | itens diferentes por árvore que cada jogador pode melhorar por dia; 0 = sem limite |
| `xp-multiplier` | 3 | multiplica todo XP vanilla ganho |
| `cost.node`, `cost.corner` | 8, 25 | níveis de XP por talento comum e de canto |
| `scrap.node`, `scrap.corner` | 1, 3 | netherite scrap cobrado pelo Mestre de Armas |
| `corner-multiplier` | 3 | quantas vezes o canto é mais forte |
| `bonus.*` | [tabela](MAESTRIA.md#valor-de-cada-bônus) | valor de um talento comum |
| `blast.disabled-worlds` | `hub`, `bosses`, `bosses_ilhas` | mundos sem explosão, derrubada, colheita 3x3 e escavação 3x3 |

## Pesca

| Chave | Padrão | O que faz |
| --- | --- | --- |
| `stock.prices` | 5, 10, 15, 20, 25, 30 | tickets para cada nível do estoque; o tamanho da lista define o nível máximo |
| `fishing.bundle-chance` | 0.02 | chance de bolsinha |
| `fishing.tickets-per-bundle` | 1 | tickets em cada bolsinha (até 16) |
| `fishing.trident-chance` | 0.001 | chance de tridente |
| `fishing.trident-luck-bonus` | 0.25 | aumento dessa chance por nível de Sorte do Mar |
| `fishing.trident-talents-min`, `-max` | 2, 4 | talentos do tridente |
| `fishing.loot` | lista | tabela sem isca |
| `fishing.loot_bread`, `_spider_eye`, `_golden_carrot` | lista | tabela de cada isca |
| `bait.*` | 0.15, 0.10, 0.02 | bônus de cada isca |
| `bait_per_ticket.*` | 16, 16, 8 | iscas por ticket |

## Lobby

| Chave | O que faz |
| --- | --- |
| `leaderboard`, `leaderboard-level`, `leaderboard-hours`, `leaderboard-deaths` | posição de cada placar (`world`, `x`, `y`, `z`) |
| `dummy` | posição do Saco de Pancada |

## Altar

| Chave | Padrão | O que faz |
| --- | --- | --- |
| `altar.world`, `x`, `y`, `z` | hub, 71 105 7 | bloco do altar |
| `altar.xp-levels` | 15 | níveis de XP, antes do multiplicador |
| `altar.costs.<encantamento>` | [tabela](MAESTRIA.md#tetos-e-custos) | itens por nível, antes do multiplicador |
| `altar.caps.<encantamento>` | [tabela](MAESTRIA.md#tetos-e-custos) | nível máximo; encantamento fora da lista não sobe |

## Habilidades

| Chave | Padrão | O que faz |
| --- | --- | --- |
| `abilities.min-level` | 50 | nível exigido |
| `abilities.chance` | 0.35 | chance das habilidades de acerto e de bloqueio |
| `abilities.nether-stars` | 1 | preço em nether stars |
| `abilities.xp-levels` | 30 | preço em níveis de XP |
| `abilities.npc` | hub | posição do Padrinho Sinistro |

## Arena

| Chave | Padrão | O que faz |
| --- | --- | --- |
| `arena.world` | `bosses_ilhas` | lobby das ilhas |
| `arena.fight-world` | `bosses_arenas` | mundo das lutas |
| `arena.floor-y` | 100 | altura do piso das ilhas |
| `arena.solo-countdown`, `group-countdown` | 15, 5 | segundos de preparação |
| `arena.count` | 12 | ilhas prontas (1 a 24) |
| `arena.players-per-arena` | 4 | jogadores por luta |
| `arena.health-per-extra-player` | 0.5 | vida a mais por jogador extra |
| `arena.portal` | hub | posição da Porta do Arrependimento |
| `arena.min-level` | 20 | nível exigido |
| `arena.summons-per-day` | 0 | invocações por jogador por dia; 0 = sem limite |
| `arena.health-per-level`, `damage-per-level` | 0.02, 0.01 | aumento por nível acima do mínimo |

### Um boss (`arena.bosses.<chave>`)

O menu mostra os 7 primeiros da lista, e já existem 7. Para um oitavo, aumente `MAX_BOSSES` em `Bosses.java` e confira o layout do menu.

| Chave | O que faz |
| --- | --- |
| `name`, `icon` | nome e ícone no menu |
| `type` | mob usado, em minúsculas |
| `health`, `damage`, `scale` | vida, dano e tamanho |
| `xp` | XP vanilla ao matar, só se um jogador der o último golpe |
| `abilities` | [ataques](LUTAS.md#ataques), em ordem; o primeiro é o único da fase 1 |
| `rolls` | sorteios de loot por jogador |
| `minions.type`, `minions.count` | ajudantes |
| `loot` | tabela de loot |

## Formato das tabelas de loot

Uma linha por item: `material mínimo máximo peso`. A chance é o peso dividido pela soma dos pesos.

```yaml
loot:
  - "emerald 8 16 30"
  - "ticket 1 3 15"
```

`ticket` é o Ticket de Isca e só funciona no loot da arena.
