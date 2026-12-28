# Pesca

Os bônus de maestria da vara estão em [MAESTRIA.md](MAESTRIA.md#árvores).

## O que pode sair

| Evento | Chance por peixe | Config |
| --- | --- | --- |
| Pesca dupla | bônus da vara + isca | `bonus.double_catch`, `bait.spider_eye` |
| Tridente com 2 a 4 talentos | 0,1%, +25% desse valor por nível de Sorte do Mar | `fishing.trident-*` |
| Bolsinha do Pescador | 2% + bônus da vara + isca | `fishing.bundle-chance` |

Os sorteios são feitos nessa ordem. O tridente e a bolsinha substituem o peixe; a pesca dupla repete só o peixe original.

## Bolsinha do Pescador

São 3 sorteios na tabela; item repetido é pulado. Toda bolsinha traz também 1 **Ticket de Isca** (`fishing.tickets-per-bundle`). A bolsinha some quando é esvaziada.

A tabela depende da isca usada:

<details>
<summary><b>Sem isca</b></summary>

| Item | Quantidade | Chance por sorteio |
| --- | --- | --- |
| `emerald` | 2 a 5 | 30% |
| `iron_ingot` | 2 a 5 | 20% |
| `experience_bottle` | 2 a 6 | 20% |
| `amethyst_shard` | 2 a 4 | 15% |
| `ender_pearl` | 1 | 8% |
| `golden_apple` | 1 | 4% |
| `diamond` | 1 | 3% |

</details>

<details>
<summary><b>Pão</b></summary>

| Item | Quantidade | Chance por sorteio |
| --- | --- | --- |
| `diamond` | 2 a 4 | 25% |
| `emerald` | 10 a 20 | 25% |
| `gold_ingot` | 8 a 16 | 20% |
| `iron_block` | 2 a 4 | 15% |
| `experience_bottle` | 12 a 24 | 10% |
| `netherite_scrap` | 1 a 2 | 5% |

</details>

<details>
<summary><b>Olho de aranha</b></summary>

| Item | Quantidade | Chance por sorteio |
| --- | --- | --- |
| `gunpowder` | 12 a 20 | 23,3% |
| `blaze_rod` | 4 a 8 | 17,4% |
| `ghast_tear` | 2 a 4 | 11,6% |
| `breeze_rod` | 3 a 6 | 11,6% |
| `phantom_membrane` | 4 a 8 | 11,6% |
| `ender_pearl` | 2 a 4 | 11,6% |
| `shulker_shell` | 1 a 2 | 9,3% |
| `wither_skeleton_skull` | 1 | 3,5% |

</details>

<details>
<summary><b>Cenoura dourada</b></summary>

| Item | Quantidade | Chance por sorteio |
| --- | --- | --- |
| `diamond` | 3 a 6 | 22,7% |
| `netherite_scrap` | 1 a 3 | 17% |
| `golden_apple` | 2 a 4 | 17% |
| `heart_of_the_sea` | 1 | 13,6% |
| `echo_shard` | 2 a 4 | 11,4% |
| `nautilus_shell` | 3 a 6 | 11,4% |
| `netherite_upgrade_smithing_template` | 1 | 3,4% |
| `enchanted_golden_apple` | 1 | 3,4% |

</details>

## Iscas

Ficam na segunda página do menu do Pescador (setas). São pagas com Ticket de Isca.

| Isca | Bônus | Por ticket |
| --- | --- | --- |
| Pão | fisgada 15% mais rápida | 16 |
| Olho de aranha | +10% de pesca dupla | 16 |
| Cenoura dourada | +2% de bolsinha | 8 |

- A vara guarda até 64 de um tipo e gasta 1 por peixe.
- A espera pela fisgada nunca cai abaixo de 20% da normal.
- Isca trocada, retirada ou de uma vara que quebrou volta para a **Bolsa do Pescador**, uma bundle de até 64 iscas. O que não couber vai para o inventário ou para o chão.
- Isca não pode ser comida.

## Estoque do Pescador

Abre pelo botão de baú no menu do Pescador, onde também se compram os níveis. Recebe a pesca que não coube no inventário. Só dá para retirar. O conteúdo fica salvo nos dados do jogador.

| Nível | Espaços | Tickets para chegar |
| --- | --- | --- |
| 1 | 27 | inicial |
| 2 | 54 | 5 |
| 3 | 81 | 10 |
| 4 | 108 | 15 |
| 5 | 135 | 20 |
| 6 | 162 | 25 |
| 7 | 189 | 30 |

A lista `stock.prices` define os preços e o nível máximo.

## Pesca automática

`/pescaauto` com a vara na mão, olhando para a água. Usa a vara como um clique normal, então encantamentos, iscas, maestria e desgaste valem.

Desliga sozinha quando:

- o jogador se afasta mais de 0,5 bloco do ponto em que ligou, ou é teleportado;
- não há vara em nenhuma das mãos;
- a vara tem 5 usos ou menos;
- inventário e estoque estão cheios;
- o jogador morre ou sai do server.
