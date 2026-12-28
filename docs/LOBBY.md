# Lobby e mundo

## Regras do hub

Classe `Lobby`, no mundo `hub`:

- Quem chega ao hub, ao entrar no server ou vindo de outro mundo, vai para adventure 1 s depois.
- Operador em creative continua em creative, em qualquer mundo.
- Não há fome. Só void, `/kill` e outros jogadores causam dano. O PvP, porém, é bloqueado fora do plugin, por Multiverse, gamerule e WorldGuard.

## Volta ao Overworld

A última posição no Overworld é salva quando o jogador sai de lá por teleporte ou desconecta. `/overworld` e o portal do hub levam a ela; sem posição salva, ao spawn. O comando só funciona no hub, para não virar fuga.

## Placares

Quatro top 10 flutuantes, atualizados a cada 5 s: kills de players, nível, horas jogadas e mortes. Cada um tem a própria seção (`leaderboard*`) no `config.yml`; apagar a seção do config do servidor **não** o esconde, porque o valor padrão do jar volta a valer.

## Saco de Pancada

Boneco que não morre e mostra o dano de cada golpe na barra de ação e no nome. Posição em `dummy`.

## Limpeza do chão

A cada 1 hora remove os itens soltos em todos os mundos, com aviso 30 s antes. Ficam:

- bolsinhas reservadas para um dono;
- itens a até 10 blocos de onde um jogador morreu nos últimos 5 minutos.

Os tempos são constantes em `GroundCleaner.java`, não estão no config.

## XP vanilla

Todo XP verde ganho é multiplicado por 3 (`xp-multiplier`), já que talentos, altar e habilidades são pagos com ele.

## Kit de admin

`/kitmaestria <jogador>` equipa o jogador com netherite, encantamentos no teto do altar e 10 talentos por item. Itens do mesmo tipo que ele já tem são melhorados no lugar. O que não couber cai no chão.
