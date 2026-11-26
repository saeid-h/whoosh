# 0010. Boxing: balloons beside and above, and balls to dodge

- Status: accepted
- Date: 2026-11-25

## Context

The owner asked for a boxing game in version 1, as a silly balloon game, not fighting. Tracking gives each
point's place in the picture but no reliable depth, so a punch towards the TV looks like a hand standing
still. A TV adds delay, and a five-year-old must not be able to lose in Kid.

## Decision

- Blot's balloons wait at five places around the body: left and right at shoulder height, up left, up right
  and above the head. Never in front of the body, and never over the face. A hand faster than a set speed
  whose way since the last picture crosses a balloon pops it; either hand may pop any balloon.
- Sometimes two or three come at once, for a one-two. Three pops within a second are a combo.
- Every 9 s in Kid and 5 s in Hero, an ink ball shakes for a while with an arrow, then comes slowly: from
  the side at head height to duck under, or from above to lean away from. A glove in the way sends it back,
  without harm or colour. Dodging brings colour; being hit costs a heart in Hero and only a splash in Kid.
- The last 15 s are a giant Blot balloon that grows with every whole punch until it pops.
- Colour: 70 % from balloons, 15 % from dodging, 15 % from the giant; stars at 35, 60 and 85 %, as in the
  fruit game. Pace slows for a child who misses, and a slower balloon is worth more.
- A late TV makes balloons wait longer, widens hits, and slows the balls, as the fruit game does.
- The hands are round boxing gloves in the hero's suit colour with the left or right mark; no swords.

## Consequences

- Simulated over ten rounds each: in Kid, bopping everything gives 3 stars, two thirds 2 stars, a third or
  nothing 1 star, and a round cannot end early. In Hero, bopping and dodging everything gives 3 stars;
  missing half the balls ends the round after about 36 s. Nobody real has played it yet.
- Punches that only go forwards do nothing; the balloons' places make children punch sideways and up.
- A ball at head height may only be ducked under; a ball from above needs room above the head, so a tall
  player close to the camera gets side balls only.
