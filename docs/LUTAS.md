# Lutas

## Arena

### Caminho do jogador

1. A **Porta do Arrependimento** (warden do hub, `arena.portal`) leva ao lobby das ilhas, no mundo `bosses_ilhas`.
2. O **Juiz da Treta** abre o menu: solo ou grupo, boss e mapa.
3. A luta acontece numa ilha própria do mundo `bosses_arenas`.
4. No fim, todos voltam ao lobby das ilhas em 10 s.

Requisito: nível 20 (`arena.min-level`). No grupo, até 4 jogadores (`players-per-arena`); a sala fecha se o líder sair ou não iniciar em 10 minutos.

### Ilhas

São 12 prontas (`arena.count`), a 500 blocos uma da outra, 3 de cada tema: Deserto, Fornalha, Geleira e Abismo. Se todas as de um tema estiverem ocupadas, o plugin constrói outra. O mundo guarda quais já existem.

### Bosses

| Boss | Chave | Mob | Vida | Dano | Ataques | Ajudantes |
| --- | --- | --- | --- | --- | --- | --- |
| Golias | `golias` | `zombie` | 340 | 10 | `slam`, `pull` | 4 `zombie` |
| Rei Esqueleto | `skeleton_king` | `skeleton` | 383 | 8 | `volley`, `meteor` | 3 `stray` |
| Rainha Aranha | `spider_queen` | `spider` | 468 | 12 | `web`, `leap` | 5 `cave_spider` |
| Devorador | `devourer` | `ravager` | 765 | 18 | `leap`, `slam` | 3 `vindicator` |
| Lorde das Cinzas | `ash_lord` | `wither_skeleton` | 595 | 14 | `fire`, `meteor` | 4 `blaze` |
| Arquimago | `archmage` | `evoker` | 510 | 14 | `lightning`, `levitate` | 3 `vindicator` |
| O Abismo | `abyss` | `warden` | 870 | 24 | `darkness`, `pull`, `meteor` | 3 `skeleton` |

Vida e dano são os da base, no nível 20 e solo. O loot está em [DROPS.md](https://github.com/RafaelQuadros1/laglegal/blob/main/docs/DROPS.md#bosses-da-arena).

- **Nível:** cada nível acima do 20 de quem invocou soma 2% de vida e 1% de dano no golpe.
- **Grupo:** cada jogador extra soma 50% da vida.
- **Teto:** 1024 de vida, limite do próprio jogo.

### Fases

| Fase | Começa | Intervalo entre ataques | O que muda |
| --- | --- | --- | --- |
| 1 | início | 8 s | usa só o primeiro ataque da lista |
| 2 | abaixo de 66% da vida | 7 s | usa todos os ataques; 1 em cada 3 é a explosão em área |
| 3 | abaixo de 33% da vida | 5 s | explosão em 1 de cada 2; ganha Speed II e Strength I |

Em cada troca o boss fica 2 s invulnerável, empurra quem está a menos de 8 blocos e chama ajudantes. Todo ataque é avisado 2 s antes. O alvo do boss muda a cada 4 a 8 s.

**Ajudantes por onda:** metade da quantidade da tabela na fase 1, três quartos na 2 e tudo na 3 (arredondado para cima), mais 1 por jogador extra. O total vivo nunca passa da quantidade da tabela mais 1 por jogador extra.

### Ataques

O dano usa metade do valor `damage` do boss, sem o aumento por nível. `slam`, `web`, `fire`, `darkness`, `pull` e `levitate` atingem todos a até 12 blocos do boss.

| Chave | O que faz |
| --- | --- |
| `slam` | dano e empurrão |
| `volley` | leque de 5 flechas |
| `web` | Slowness III e Poison I por 4 s |
| `fire` | dano e fogo por 4 s |
| `lightning` | raio onde o alvo estava, 1 s depois; dano 1,5x |
| `leap` | salta no alvo |
| `darkness` | Darkness por 5 s e Wither por 3 s |
| `meteor` | explosão onde cada jogador estava, 1,5 s depois; dano 1,5x |
| `pull` | puxa para perto do boss |
| `levitate` | Levitation II por 2 s |

A **explosão em área** marca um anel vermelho de 8 blocos e acerta 2 s depois, com o dano cheio de `damage`.

### Derrota e saída

- Quem morre em grupo assiste como spectator, preso à ilha, e recebe loot se o grupo vencer.
- A luta acaba se ninguém ficar de pé, ou se a ilha passar 10 s vazia.
- Quem desconecta sai da luta e volta ao lobby das ilhas quando entrar de novo.
- Quem cai da ilha é colocado de volta nela.

### Proteções

Em `bosses_ilhas` e `bosses_arenas` ninguém quebra ou coloca blocos (exceto operador em creative), explosões não destroem e não há PvP, nem por poção ou vara. No lobby das ilhas nada causa dano, exceto `/kill`.

## Elites

O [laglegal-mobs](https://github.com/RafaelQuadros1/laglegal-mobs/blob/main/docs/ELITES.md) faz o elite nascer, com vida, equipamento e habilidade. O plugin cuida da raid em volta dele.

| Momento | O que acontece |
| --- | --- |
| Jogador a até 24 blocos | barra de vida do elite |
| Jogador a até 16 blocos | a raid começa: 3 ajudantes, +1 por jogador perto, +1 a cada 10 níveis |
| Abaixo de 66% da vida | fase 2: Speed I, +2 ajudantes, explosão em área liberada |
| Abaixo de 33% da vida | fase 3: Speed II e Strength I |
| Elite e ajudantes mortos | cada jogador que bateu e está online recebe uma bolsinha |

- **Ataque especial:** a cada 9, 7 ou 5 s, conforme a fase, avisado 1 s antes. Esqueletos atiram um leque de flechas; os outros saltam. A explosão em área (raio de 6 blocos, 10 de dano na fase 2 e 12 na 3) avisa 2 s antes.
- **Ajudantes:** husk, esqueleto ou aranha no Overworld; wither skeleton, magma cube ou blaze no Nether; endermite ou esqueleto no End. Cada nível do jogador mais forte soma 12% de vida, 6% de dano e 0,3 de armadura (no 50: 7x a vida, 4x o dano).
- **Raid perdida:** depois de o elite morrer, 60 s sem ninguém a 48 blocos.
- **Ajudante que some** sem ser morto (chunk descarregado) é reposto.
- Elites, bosses e ajudantes não se machucam entre si.
- A raid não é salva: se o servidor reiniciar, um elite vivo começa outra.

### Espólio

A bolsinha leva o drop da loot table do datapack. Além disso, cada peça que o elite usava tem 12% de chance de vir, com raridade sorteada pelo nível de quem recebe:

| Raridade | Talentos | Encantamento | Nível 10 | Nível 50 |
| --- | --- | --- | --- | --- |
| Comum | 1 a 2 | I | 73% | 37% |
| Raro | 3 a 4 | II | 20% | 40% |
| Épico | 5 a 6 | III | 6% | 18% |
| Lendário | 7 a 8 | IV | 1% | 5% |

O encantamento é Unbreaking na arma e Protection na armadura. Com o inventário cheio, a bolsinha cai no chão reservada para o dono e não expira.

## Bosses vanilla

Wither, Ender Dragon, Warden e Elder Guardian entram em luta quando um jogador os acerta.

| Boss | Fase 1 | Fase 2 soma | Fase 3 soma |
| --- | --- | --- | --- |
| Wither | investida | chuva de caveiras | wither skeletons |
| Ender Dragon | meteoros, phantoms | puxão | endermen |
| Warden | escuridão a até 24 blocos | onda de choque (9 blocos, 14 de dano) | mergulha e emerge onde o alvo está |
| Elder Guardian | raio com 1 s de aviso | puxão para o fundo, em quem está na água | guardians |

- **Fases:** trocam em 66% e 33% da vida. Os ataques saem a cada 9, 8 e 6 s, com aviso 2 s antes.
- **Vida:** +2% por nível do jogador mais forte e +50% por jogador extra. O aumento é feito uma vez e fica no boss.
- **Dano:** +1% por nível.
- **Elder Guardian:** o nível já conta pelo datapack; aqui só soma o de jogadores extras.
- **Ajudantes:** no máximo 8 vivos. Não dropam nada.
- **Blocos:** nenhum desses ataques quebra ou queima blocos.

**Tempestade do Fim (dragão):** 3 s de aviso e 20 s de bolas de fogo pela ilha. Acontece aos 30 s de luta, em cada troca de fase e 75 s depois do fim da anterior. Enquanto dura, o dragão não usa outros ataques.

**Cristais:** a cada troca de fase o dragão repõe até 2 cristais destruídos.

**Fim da luta:** com mais de 30 s sem jogadores por perto (64 blocos; 200 no dragão), a luta é encerrada e os ajudantes somem. A vida do boss **não** volta. Os drops são os do vanilla.
