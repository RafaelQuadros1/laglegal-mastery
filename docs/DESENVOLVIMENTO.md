# Desenvolvimento

Java puro, compilado com `javac` pelo `build.ps1`. Não usa Maven nem Gradle. Código e comentários em inglês; textos para o jogador em português.

## Estrutura

```text
mastery\
├── src\laglegal\mastery\   código
├── resources\              plugin.yml e config.yml padrão
├── test\TreeTest.java      testes
├── docs\                   esta documentação
├── build.ps1               compila, testa e empacota
└── build\                  saída (fora do Git)
```

## Classes

`MasteryPlugin` é a entrada: registra listeners e comandos e concentra a lógica dos talentos no item. As classes com listeners ou tarefas recebem o plugin no construtor.

| Área | Classe | O que faz |
| --- | --- | --- |
| Talentos | `MasteryPlugin` | custos, isca, limite diário, `apply()`, espólio com raridade |
| | `Tree` | regras da árvore 5x5 |
| | `Stat`, `ToolType` | bônus; tipos de item, seus ramos e a página de cada NPC |
| | `Menu` | tela de maestria e de iscas |
| | `Combat`, `Blast`, `Crops`, `Shields` | efeitos dos talentos em combate, blocos, plantação e escudo |
| | `DailyLimit` | limite diário por árvore |
| Outros upgrades | `Altar`, `Abilities` | altar e habilidades especiais |
| Pesca | `Fishing`, `Bait` | bolsinhas, tridente e iscas |
| | `FisherBag`, `FisherStock` | Bolsa e Estoque do Pescador |
| | `AutoFishing` | `/pescaauto` |
| Lutas | `Bosses` | menu, salas, luta, espectadores e proteção da arena |
| | `ArenaRules` | escolha de ilha e tamanho das ondas |
| | `Colosseum` | constrói as ilhas e o salão |
| | `Elites`, `VanillaBosses` | raids dos elites e dos bosses vanilla |
| | `LootBags` | apaga bolsinhas vazias |
| Lobby e mundo | `Lobby`, `Overworld` | regras do hub e volta ao Overworld |
| | `Leaderboard`, `Dummy` | placares e Saco de Pancada |
| | `GroundCleaner`, `Kit` | limpeza do chão e `/kitmaestria` |

## Como os talentos são guardados

O item guarda só a lista de talentos adquiridos, em `talents`. O `apply()` refaz a partir dela os modificadores de atributo e as linhas "Maestria" da descrição. Assim, mudar um valor em `bonus:` vale na hora para efeitos lidos por evento, mas os **atributos** de um item antigo só mudam no próximo `apply()` (novo talento ou upgrade na bancada de ferraria).

O menu mostra cópias. O item nunca sai do inventário, então fechar a tela ou cair do server não perde nem duplica nada.

## Dados salvos

Tudo em persistent data, no namespace `laglegalmastery`.

| Onde | Chaves |
| --- | --- |
| Item | `talents`, `item_id`, `ability`, `bait`, `bait_count`, `ticket`, `bait_item`, `fisher_bag`, `loot_bag` |
| Jogador | `daily_<tipo>`, `stock_items`, `stock_level`, `altar_preset`, `overworld_position`, `boss_day`, `arena_spectator`, `bag_<isca>` (formato antigo, migrado ao abrir as iscas) |
| Projétil | `projectile_bonus`, `projectile_longshot`, `projectile_lightning` |
| Mundo | `islands` (lobby), `built_islands` (arenas) |
| Atributo de boss vanilla | `vboss_health` |

Cuidados para não estragar itens e jogadores existentes:

- Renomear uma dessas chaves perde o dado.
- Os talentos são salvos pela **posição na árvore**. Trocar a ordem dos ramos em `ToolType` muda os bônus de itens já feitos.
- Habilidades, iscas e tipos de item são salvos pelo **nome da constante** (`Ability`, `Bait`, `ToolType`). Renomear uma delas perde o que foi salvo com o nome antigo.

## Tags

As compartilhadas com o datapack estão no [contrato](https://github.com/RafaelQuadros1/laglegal/blob/main/docs/ARQUITETURA.md#contrato-entre-o-plugin-e-o-laglegal-mobs), junto com as dos NPCs. Só do plugin: `ll.vboss` (boss vanilla em luta), `ll.phase2` e `ll.phase3` (fase do elite).

## Testes

O `TreeTest` roda dentro do `build.ps1` e cobre as classes sem estado do Bukkit: `Tree`, `DailyLimit` e `ArenaRules`. Para rodar só ele, depois de um build:

```powershell
& ..\..\tools\jdk\jdk-25.0.5.1+2\bin\java.exe -ea -cp 'build\classes;build\test' TreeTest
```

O resto é testado no servidor. Regra nova que não dependa do Bukkit deve ir para uma classe testável.

## Receitas

**Novo bônus de talento**

1. Adicione em `Stat`, com o atributo ou `null`.
2. Coloque em um ramo de `ToolType`.
3. Adicione o valor em `bonus:` nos dois `config.yml`.
4. Sem atributo, aplique o efeito em um listener com `plugin.total(item, Stat.X)`.

**Novo boss na arena:** só config, em `arena.bosses` ([chaves](CONFIG.md#um-boss-arenabosseschave)), até o limite de 7 do menu. Ataque novo entra no `switch` de `Bosses.ability()`.

## Atualizar o Paper

`AutoFishing` usa classes internas do servidor (`CraftPlayer`, `ServerPlayer`), que mudam entre versões. Recompile contra a versão nova e teste `/pescaauto`.
