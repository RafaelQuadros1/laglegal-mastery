# Maestria, altar e habilidades

Três formas de melhorar um item. As três se somam no mesmo item.

## Talentos

Clique em um NPC para abrir o menu. Agachado, o clique no Ferreiro, no Lavrador e no Pescador abre as trocas normais.

Cada tipo de item tem uma árvore 5x5. O centro é grátis e já vem aberto. Um talento só pode ser aprendido se encostar, em cruz, em outro já adquirido.

- **Limite:** 10 talentos por item (`max-points`), de 24 na árvore.
- **Custo:** 8 níveis de XP por talento e 25 nos cantos (`cost`).
- **Cantos:** valem 3x um talento comum (`corner-multiplier`).
- **Mestre de Armas:** cobra também netherite scrap, 1 por talento e 3 nos cantos (`scrap`). Clique no scrap do inventário para colocá-lo no menu.

### Árvores

Cada lado da árvore dá um bônus. São 6 talentos por lado: 5 comuns e 1 canto.

| Item | NPC | Cima | Direita | Baixo | Esquerda |
| --- | --- | --- | --- | --- | --- |
| Espada | Ferreiro | Dano | Dano em área do golpe varrido | Roubo de vida | Velocidade de ataque |
| Picareta | Ferreiro | Eficiência de mineração | Chance de minério extra | Chance de explosão com coleta | Chance de não gastar durabilidade |
| Machado | Ferreiro | Dano | Chance de derrubar o tronco | Dano em alvo abaixo de metade da vida | Velocidade de ataque |
| Tridente | Mestre de Armas | Dano de arremesso | Chance de raio | Dano | Chance de não gastar durabilidade |
| Lança | Mestre de Armas | Dano | Dano em investida (correndo ou montado) | Alcance | Velocidade de ataque |
| Maça | Mestre de Armas | Dano em golpe de queda | Chance de onda de choque | Dano | Chance de não gastar durabilidade |
| Vara de pesca | Pescador | Fisgada mais rápida | Chance de pesca dupla | Chance extra de bolsinha | Chance de não gastar durabilidade |
| Arco | Arqueiro | Dano de arremesso | Dano a mais de 20 blocos | Chance de não gastar flecha | Chance de não gastar durabilidade |
| Besta | Arqueiro | Dano de arremesso | Chance de tiro triplo | Chance de atravessar mais um alvo | Chance de não gastar durabilidade |
| Enxada | Lavrador | Chance de colheita extra | Chance de replantar sozinho | Chance de colher em volta (3x3) | Chance de não gastar durabilidade |
| Pá | Lavrador | Eficiência de mineração | Chance de cavar 3x3 com coleta | Chance de achado ao cavar | Chance de não gastar durabilidade |
| Capacete | Armeiro | Vida máxima | Resistência da armadura | Fôlego debaixo d'água | Chance de não gastar durabilidade |
| Peitoral | Armeiro | Vida máxima | Armadura | Resistência a empurrão | Chance de não gastar durabilidade |
| Calças | Armeiro | Velocidade | Armadura | Vida máxima | Chance de não gastar durabilidade |
| Botas | Armeiro | Velocidade | Blocos de queda sem dano | Força do pulo | Chance de não gastar durabilidade |
| Escudo | Armeiro | Vida máxima | Resistência a empurrão | Chance de devolver dano ao bloquear | Chance de não gastar durabilidade |

### Valor de cada bônus

| Bônus | Chave em `bonus:` | Por talento | No canto |
| --- | --- | --- | --- |
| Dano | `damage` | +0,3 | +0,9 |
| Velocidade de ataque | `attack_speed` | +0,04 | +0,12 |
| Alcance | `reach` | +0,1 | +0,3 |
| Eficiência de mineração | `mining` | +1 | +3 |
| Dano em área do golpe varrido | `sweep` | +6% | +18% |
| Chance de não gastar durabilidade | `durability` | +4% | +12% |
| Roubo de vida | `lifesteal` | +1% | +3% |
| Chance de minério extra | `fortune` | +4% | +12% |
| Chance de explosão com coleta | `blast` | +1,5% | +4,5% |
| Chance de derrubar o tronco | `timber` | +5% | +15% |
| Dano em alvo abaixo de metade da vida | `execute` | +3% | +9% |
| Dano de arremesso | `projectile` | +3% | +9% |
| Chance de raio | `lightning` | +2% | +6% |
| Dano em investida (correndo ou montado) | `charge` | +4% | +12% |
| Dano em golpe de queda | `smash` | +4% | +12% |
| Chance de onda de choque | `shockwave` | +3% | +9% |
| Fisgada mais rápida | `bite` | +2,5% | +7,5% |
| Chance de pesca dupla | `double_catch` | +2% | +6% |
| Chance extra de bolsinha | `pouch` | +0,2% | +0,6% |
| Dano a mais de 20 blocos | `longshot` | +4% | +12% |
| Chance de não gastar flecha | `arrow_save` | +3% | +9% |
| Chance de tiro triplo | `multishot` | +2,5% | +7,5% |
| Chance de atravessar mais um alvo | `pierce` | +4% | +12% |
| Chance de colheita extra | `harvest` | +5% | +15% |
| Chance de replantar sozinho | `replant` | +10% | +30% |
| Chance de colher em volta (3x3) | `reap` | +3% | +9% |
| Chance de cavar 3x3 com coleta | `dig_area` | +1,5% | +4,5% |
| Chance de achado ao cavar | `find` | +1% | +3% |
| Vida máxima | `health` | +0,4 | +1,2 |
| Armadura | `armor` | +0,3 | +0,9 |
| Resistência da armadura | `toughness` | +0,3 | +0,9 |
| Resistência a empurrão | `steady` | +2% | +6% |
| Fôlego debaixo d'água | `breathing` | +0,3 | +0,9 |
| Velocidade | `speed` | +1,2% | +3,6% |
| Blocos de queda sem dano | `safe_fall` | +0,4 | +1,2 |
| Força do pulo | `jump` | +1,5% | +4,5% |
| Chance de devolver dano ao bloquear | `reflect` | +5% | +15% |

### Como alguns bônus funcionam

| Bônus | Detalhe |
| --- | --- |
| Explosão com coleta | quebra o 3x3x3 em volta com a picareta; os drops vão para o inventário |
| Derrubar o tronco | até 32 troncos ligados ao primeiro, para cima e para os lados |
| Minério extra | +1 item; não vale quando o bloco dropa ele mesmo (Silk Touch, ancient debris) |
| Raio | só visual, com +5 de dano; não queima nada |
| Onda de choque | 40% do dano em monstros a até 3 blocos |
| Não gastar flecha | só no arco |
| Devolver dano | metade do golpe bloqueado, só contra mobs |
| Achado ao cavar | sílex, argila, osso, pepita de ferro ou de ouro |

Explosão, derrubada, colheita 3x3 e escavação 3x3 não acontecem nos mundos de `blast.disabled-worlds`, na proteção do spawn nem fora da borda do mundo. Os blocos são quebrados em nome do jogador, então proteções, Fortune e desgaste valem normalmente.

### O que acontece com os talentos

- **Upgrade para netherite:** mantém os talentos.
- **Conserto na grade de craft:** bloqueado, porque criaria um item novo sem talentos.
- **Vara com isca na bigorna (segundo item) ou no rebolo:** bloqueado, para não perder a isca.

## Altar dos Encantamentos

Sobe um nível por clique em um encantamento que o item **já tem**, até o teto de `altar.caps`.

1. Com o item na mão, fale com a Dona Gambiarra e escolha o encantamento. O menu mostra o preço.
2. Jogue as oferendas no altar (a lodestone de `altar.x/y/z`). O que cair a até 2,5 blocos é puxado para cima dele.
3. Clique no altar com o item na mão.

### Preço

O preço é multiplicado pelos níveis acima do máximo vanilla. Até um nível acima do máximo, o multiplicador é 1.

| Parte | Quantidade |
| --- | --- |
| Lápis-lazúli | 16 × multiplicador |
| Itens do encantamento | tabela abaixo × multiplicador |
| Níveis de XP | 15 × multiplicador (`altar.xp-levels`) |
| Netherite scrap | multiplicador − 2, a partir do multiplicador 3 |
| Nether star | 1, a partir do multiplicador 5 |

Exemplo: Sharpness VI pede 16 lápis, 4 diamantes, 8 blaze powder e 15 níveis. Sharpness X pede 80 lápis, 20 diamantes, 40 blaze powder, 3 netherite scrap, 1 nether star e 75 níveis.

Itens renomeados ou especiais (como o Ticket de Isca) nunca são consumidos.

### Tetos e custos

| Encantamento | Vanilla | Teto | Itens por nível |
| --- | --- | --- | --- |
| `sharpness` | 5 | 10 | 4 `diamond`, 8 `blaze_powder` |
| `smite` | 5 | 10 | 2 `diamond`, 32 `bone` |
| `bane_of_arthropods` | 5 | 10 | 2 `diamond`, 32 `string` |
| `power` | 5 | 10 | 4 `diamond`, 64 `arrow` |
| `efficiency` | 5 | 10 | 3 `diamond`, 32 `redstone` |
| `unbreaking` | 3 | 10 | 2 `diamond`, 16 `iron_ingot` |
| `fortune` | 3 | 5 | 12 `diamond`, 16 `emerald` |
| `looting` | 3 | 5 | 8 `diamond`, 16 `emerald` |
| `luck_of_the_sea` | 3 | 5 | 2 `nautilus_shell`, 16 `cod` |
| `lure` | 3 | 5 | 1 `nautilus_shell`, 16 `salmon` |
| `protection` | 4 | 5 | 8 `diamond`, 16 `obsidian` |
| `fire_protection` | 4 | 6 | 8 `magma_cream`, 16 `iron_ingot` |
| `blast_protection` | 4 | 6 | 16 `gunpowder`, 8 `obsidian` |
| `projectile_protection` | 4 | 6 | 32 `arrow`, 16 `iron_ingot` |
| `feather_falling` | 4 | 6 | 32 `feather`, 8 `slime_ball` |
| `respiration` | 3 | 5 | 4 `pufferfish`, 16 `prismarine_shard` |
| `fire_aspect` | 2 | 4 | 6 `blaze_rod`, 8 `magma_cream` |
| `knockback` | 2 | 3 | 16 `slime_ball` |
| `punch` | 2 | 3 | 16 `slime_ball`, 16 `string` |
| `sweeping_edge` | 3 | 5 | 2 `diamond`, 32 `iron_ingot` |
| `thorns` | 3 | 5 | 32 `cactus`, 8 `prismarine_crystals` |
| `soul_speed` | 3 | 5 | 32 `soul_sand`, 16 `gold_ingot` |
| `swift_sneak` | 3 | 5 | 2 `echo_shard` |
| `frost_walker` | 2 | 3 | 8 `blue_ice` |
| `impaling` | 5 | 10 | 2 `diamond`, 16 `prismarine_shard` |
| `loyalty` | 3 | 5 | 6 `ender_pearl` |
| `riptide` | 3 | 4 | 2 `nautilus_shell`, 16 `prismarine_crystals` |
| `quick_charge` | 3 | 4 | 32 `redstone`, 16 `string` |
| `piercing` | 4 | 7 | 64 `arrow`, 16 `iron_ingot` |
| `density` | 5 | 8 | 6 `breeze_rod`, 2 `diamond` |
| `breach` | 4 | 6 | 6 `breeze_rod`, 8 `obsidian` |
| `wind_burst` | 3 | 4 | 12 `breeze_rod`, 4 `diamond` |
| `lunge` | 3 | 4 | 4 `breeze_rod`, 16 `iron_ingot` |

## Habilidades especiais

O Padrinho Sinistro atende jogadores de nível 50 (`abilities.min-level`). Cada item guarda uma habilidade. Custa 1 nether star e 30 níveis de XP; trocar paga de novo.

| Item | Opções |
| --- | --- |
| Espada | Chama Infernal, Prisão de Gelo, Sede de Sangue |
| Machado | Quebra-Armadura, Fúria, Ritmo Frenético |
| Picareta | Toque de Forja, Veia Rica, Ritmo Frenético |
| Pá | Garimpo, Ímã, Ritmo Frenético |
| Enxada | Colheita Farta, Alma da Terra, Ímã |
| Arco | Impacto Explosivo, Marca do Caçador, Prisão de Gelo |
| Besta | Impacto Explosivo, Veneno, Atordoamento |
| Tridente | Trovão, Maré, Prisão de Gelo |
| Lança | Sangramento, Arremesso, Sede de Sangue |
| Maça | Terremoto, Trovão, Fúria |
| Escudo | Repulsão, Baluarte, Guarda Gélida |

Armaduras e varas não têm habilidade.

### Ao acertar (35% de chance, `abilities.chance`)

Golpes dados antes de o ataque recarregar 60% e golpes varridos não contam.

| Habilidade | Efeito |
| --- | --- |
| Chama Infernal | incendeia o alvo por 4 s; os outros monstros a até 3 blocos levam 4 de dano e pegam fogo |
| Prisão de Gelo | Slowness V e Weakness I por 3 s |
| Quebra-Armadura | +4 de dano e Weakness I por 4 s |
| Impacto Explosivo | 5 de dano nos outros monstros a até 3 blocos |
| Marca do Caçador | +4 de dano e o alvo brilha por 8 s |
| Veneno | Poison II por 4 s |
| Atordoamento | Blindness I e Slowness IV por 3 s |
| Trovão | +6 de dano |
| Maré | puxa o alvo e cura 1 coração |
| Sangramento | Wither II por 3 s |
| Arremesso | joga o alvo para o alto |
| Terremoto | joga para o alto os outros monstros a até 3 blocos |

### Ao matar

| Habilidade | Efeito |
| --- | --- |
| Sede de Sangue | cura 2 corações e dá Strength I por 5 s |
| Fúria | Strength I e Speed II por 5 s |

### Ao bloquear com o escudo (35% de chance)

| Habilidade | Efeito |
| --- | --- |
| Repulsão | empurra monstros a até 4 blocos |
| Baluarte | Absorption II por 8 s |
| Guarda Gélida | Slowness V no atacante por 3 s |

### Ao quebrar blocos

| Habilidade | Efeito |
| --- | --- |
| Ritmo Frenético | Haste II por 5 s |
| Toque de Forja | ferro, ouro e cobre brutos já saem fundidos |
| Veia Rica | 15% de dobrar o drop de um minério |
| Garimpo | 3% de achar pepita de ouro, sílex ou esmeralda |
| Ímã | os drops vão direto para o inventário |
| Colheita Farta | 25% de dobrar a colheita madura |
| Alma da Terra | colher plantação madura recupera 1 ponto de fome |
