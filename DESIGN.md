# Whoosh design

How Whoosh looks and behaves. Values live in the tokens in `core/ui`; a surface that needs a colour,
size or duration that is not a token adds the token first.

## The idea

A silly ink blob called Blot drank the colours of the comic city. The players step into the comic as
heroes and bring the colour back by moving. The picture they see of themselves starts in black and
white and fills with colour as they play.

Everything is our own. Other motion games may share a mechanic, never a name, character, picture,
level, mode, tune or look.

## Principles

- **The player is the star.** The camera picture fills the screen; the game happens around the body.
- **Readable from across the room.** Few, large, bold shapes. A television picture sent over Wi-Fi is
  compressed, so detail is lost first.
- **No reading needed.** Picture, motion, sound and voice carry the meaning. Text is for parents.
- **Every move gets an answer.** A hit answers in the same frame with ink, paint and sound.
- **Never mean.** Misses are quiet. Kid level cannot be lost.

## Look

| Element | Rule |
| --- | --- |
| Ink | Outlines in `ink`, thicker on the silhouette than inside |
| Halftone | Dots in shadows and at the picture's edge; dot size fixed on screen |
| Shading | Two flat steps plus a small highlight; no gradients on objects |
| Paint | Bright, multicoloured splats with a wet highlight; never red drips |
| Bursts | Star-shaped comic bursts for combos and finales only, so they stay special |
| Opponents | Silly, round and harmless |

## Colour roles

| Role | Use |
| --- | --- |
| `ink`, `paper` | Lines, and the black-and-white world |
| `left`, `right` | The player's left hand is blue, the right hand orange, everywhere; always paired with a shape (circle for left, diamond for right) |
| `p1` to `p4` | Players 1 to 4 (3 and 4 only in a party): red, green, sky blue, purple |
| `good`, `quiet` | Reward, and a calm miss |
| `paint1` to `paint6` | Fruit and paint colours |

Meaning is never carried by colour alone.

## Type

| Use | Font | Size at 1080p |
| --- | --- | --- |
| Titles, scores, bursts (Latin) | a bold comic display face, SIL OFL | 96 and up |
| Titles, scores, bursts (Persian) | Lalezar, SIL OFL | 96 and up |
| Parent text on the phone | system font; Vazirmatn for Persian | 16 sp and up |

Nothing on the TV is smaller than 48 px at 1080p. Persian is laid out right to left; the mirrored
picture and left/right hand colours do not change with language.

## Heroes

Lion, owl, robot and triceratops; names are placeholders. What a hero wears goes round the face, never over
it. Parts face outwards and are tested for it: an inside-out part shows only its outline. The four must
stay apart in silhouette: pointed mane, round ruff with tufts, square helmet with aerial, frill with horns.

| Hero | Off a moving hand | Call |
| --- | --- | --- |
| Lion | tufts of mane | growl |
| Owl | sinking feathers | hoot |
| Robot | square pixels | beeps |
| Triceratops | footprints | low horn |

In Juice Storm each hand holds the hero's toy sword: gold with a mane, a feather, a stick of square lights, a
horn. Short, thick, round and wet with juice; never a knife or anything that looks real. It cuts fruit as
well, but only the hand meets ink.

In Bop Blot each hand wears a round boxing glove in the hero's suit colour, with the hand's mark on its back.

The ribbon and the mark on a hand say left or right and are the same for every hero. A call is quiet and
short; in the beat game it comes only with a boom. One player also wears a cape in the hero's suit colour,
always behind them; it comes off when the phone is hot.

## Hands and menus

- Choose by holding a hand on a target; a ring fills for 1.2 s. Moving off cancels.
- Targets are at least 220 px wide at 1080p and at least 40 px apart. They stand in the same fixed
  places on every menu, never where the player happens to be: players step to them. They are at
  shoulder height or above, where raised hands are; nothing to choose is in the lower part of the
  picture, where a hanging hand would choose by accident.
- Where a choice has a default (how many, kid or hero, the hero, the song), a shrinking ring around it
  shows it taking itself after 10 s with nobody choosing; a hand on any choice starts the wait over.
  The hub and the screen after a round have no default.
- Pause needs a 2 s hold and then a confirmation. A phone tap always works too.
- Keep the outer 5 % of the TV picture free of anything that matters.

## Screens the child sees

Every screen has these states: looking for players, ready, and a friendly "can't see you" with a
picture of what to do (step back, come closer, more light, turn the phone).

| Screen | Notes |
| --- | --- |
| Hub | One large picture card per game, four to a page in a row at shoulder height; the comic book above the head, and beside it an arrow that turns the page |
| One, two or a party | One silhouette, two, or a crowd of four; two players and a party ask to turn the phone around; a party picks no heroes |
| Step in | A ring on the floor per player; locks when the upper body is seen and still |
| Hero pick | Each player's 3D hero copies their moves |
| Countdown, round, stars | No loading screens between them |
| Boxing | Balloons with faces wait beside and above the player, never in front; an ink ball shakes with an arrow before it comes |
| Running | The path's edges run beside the player; what crosses the path shows only near the feet or above the head; arrows on the edges say up, down or aside |
| Freeze | The music stops, the hero grows with a burst behind and a ring that runs out; stars circle whoever froze |
| Dance turns | Eyes mean watch, a dancer means you; four dots count the beats; an arrow points at whoever dances |
| Comic panel | The panel fills with the colours just won |

## Parent panel

On the phone, by touch, in plain Material 3: volumes, music choice, language, levels, connecting a TV, TV test, songs
from the phone, credits, delete recordings. Dim while a game runs on the TV.

With the remote setting on (off by default) and a TV connected, the phone shows the TV's choices as
circles in the same places and colours, with a sign or name. Touching one chooses it (ADR 0011).

## Motion and safety

- No full-screen flash faster than three per second, and no strobing patterns.
- Slow motion is at most 0.25 s and never slows music.
- The camera crop is fixed during a round so the picture does not swim.
- Nothing asks a child to run, spin, jump backwards or step towards the TV.

## Content

The owner's rules: no political content in music, art or text; no ads, purchases or online features.

Design defaults for a five-year-old, which the owner can change: toy swords of the owner's choosing instead of
realistic weapons, paint instead of blood, opponents that are silly instead of frightening, balloons
instead of a person to punch.
