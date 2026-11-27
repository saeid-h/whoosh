# 0013. Party mode: up to four, who come and go

- Status: accepted
- Date: 2026-11-26

## Context

The owner wants a party mode: however many people are there, coming and going, the game should play
with them. ADR 0012 made tracking follow people rather than halves of the picture, with a search
for whoever is missing, so a player can join or leave at any time. The games, though, gave each
player a fixed slice of the picture by number, and shared colour by the number of players chosen. With
two people in a game for four, three stars could not be reached.

## Decision

- **Choosing a party:** next to one and two players there is a party, for up to four, with the rear
  camera like two. Nobody picks a hero: players 1 and 2 keep theirs, and players 3 and 4 get heroes the
  others do not wear, so that four turns at picking keep nobody waiting.
- **Step-in:** a party starts as soon as one player is there, and the picture is framed round whoever
  is there then. Others join during the round. Nobody is called back when they leave.
- **Fair colour:** in every game, a thing's colour is shared among the players there at the time,
  never divided by the number chosen. Players who come and go change how much each thing is worth,
  not how much colour a round can bring. This also stops penalising two players when one steps out.
- **Places:**
  - Where a game gives each player a part of the picture (fruit and boxing), each part reaches halfway
    to the next player's, wherever they stand.
  - A part too narrow for a fruit or a balloon puts it in its middle.
  - A part too narrow for an ink ball from the side sends it from above, or not at all.
  - Giants take as many hits as there are players when they appear.
- **Games:**
  - The beat game plays every phrase together in a party; turns would leave players waiting for
    absent ones.
  - Notes for absent players count neither way.
  - The dance game has no player leaders in a party; the hero leads.
- **Colours:** players 3 and 4 are sky blue and purple. Their scores show beside players 1 and 2
  once they have scored.

## Consequences

- Simulated: a party of four with two present wins three stars in fruit, boxing, the runner and
  freeze dance.
- Five to seven pose models run for a party (four followers, three searches while someone is
  missing). Heat at four players over a session is not measured.
- Nobody real has played a party. Whether four fit in the rear camera's picture at play distance,
  and whether crowded parts are big enough, need a test with four people.
