# The game over Wi-Fi

2 to 4 players on the same Wi-Fi play one normal game, each on their own computer. One of them opens a
room and gets a code, and the others join with it.

## The idea

Every computer runs the whole game. At the start the host sends one random number, the **seed**. All the
luck of a game comes from it, so the board, the dice, the questions and the surprises are the same on all
the computers. After that only what the players do is sent. For example `0 ROLL 6 3` means that player 0
rolled 6 and 3, and every computer does the same thing in its own game.

```mermaid
sequenceDiagram
    participant A as Guest 1
    participant H as Host
    participant B as Guest 2
    A->>H: JOIN code, name, colour
    B->>H: JOIN code, name, colour
    H->>A: START seed, players
    H->>B: START seed, players
    Note over A,B: everybody has the same game
    H->>A: 0 ROLL 6 3
    H->>B: 0 ROLL 6 3
    Note over A,B: later, in the turn of Guest 1
    A->>H: 1 ROLL 2 4
    H->>B: 1 ROLL 2 4
```

## The classes

| Class | What it does | Now |
| --- | --- | --- |
| `RoomCode` | the 28 digits: the address and the port of the host, and a random part that nobody can guess | ready |
| `Connection` | the connection to one other computer (a TCP socket); a thread waits for the messages | ready |
| `Room` | what the host and the guests have in common: the list of messages, building the game from the seed | ready |
| `Host` | opens the room, lets in only who has the code, passes on what each player does | ready |
| `Guest` | joins a room | ready |
| `OnlineGame` | the game on this computer: who plays here, is it my turn, what the others sent | step 1 is next |

## What changes on the screens

This is a suggestion with no new page and no new button in the menu. If you think of a better way, go for it.

| Screen | What changes |
| --- | --- |
| New game page | A choice at the top: *this computer*, *open a room* or *join a room*. This computer: as today. Open a room: level, number of players, my name and colour. Join a room: the code, my name and colour. |
| New game page, waiting | Who is already here (name and colour), and a button to leave. The host also sees the code, with a button to copy it. When the last player joins, the game opens on all the computers. |
| Game screen | It looks the same. The dice and the pawns work only in my turn. In the turn of another player the hint says who we are waiting for, and I see their dice roll and their pawn walk. The window of a question or a surprise opens only for the player who has to act; the others see the result in the list of moves. |
| Leaving a game | The question before leaving says that the game ends for everybody. When somebody else left, a message says who it was, and the menu opens. |
| End page | It looks the same. Both buttons close the room. |

Another way is a separate page with its own button in the menu. It does not touch the New game page, which #48
changes too, but it is one more screen.

## The next steps

### 1. `OnlineGame`: send and repeat

- Listen to the game (`GameListener`), as the screen and the sounds do. When the player of this computer
  did something, send it: `room.send("0", "ROLL", "6", "3")`.
- `showNext(mover)` takes the next message from `toDo` and does the same thing in our game:

| Message | In our game |
| --- | --- |
| `ROLL` | `game.roll()` |
| `MOVE` | `mover.accept(game.legalMoveFor(pawn))` |
| `ANSWER` | `game.answer(choice)` |
| `SURPRISE` | `game.getSurprises().resolveSurprise()` |
| `PUSH` | `game.getSurprises().moveOpponent(pawn)` |
| `BOOST` | `game.getSurprises().rollUltraBoost()` |
| `LEFT` | `room.end(...)` with the name of who left |

- Our game has to report the same dice and the same square as the message. If it does not, the games are not
  the same any more: `room.end(...)`.

### 2. Opening and joining a room (the New game page)

- Open: `new Host(level, players, name, colour, questions, listener)`, and show `getCode()`.
- Join: `new Guest(new RoomCode(text), name, colour, listener)`.
- A name that is not allowed, or a text that is not a code, is an `IllegalArgumentException` with a message
  for the player. What happens later comes to `Room.Listener`: `waiting`, `started`, `closed`.

### 3. The game screen (`GameController`)

- Play `online.getGame()` instead of building a new game.
- Rolling, pressing a pawn, and the windows of a question and a surprise: only when `online.isMyTurn()`.
- A Swing timer calls `online.showNext(...)` about 20 times a second, except while the dice roll, a pawn walks
  or a window is open.
- Leaving the game calls `room.close()`. When the room is closed, say why and go back to the menu.

## Nice to have: the computer takes over

When a player leaves, the game ends for everybody. After the computer player (#48) is merged, it can take over
instead:

- A guest left: the computer of the host plays for that seat, and sends the moves like all the others. For the
  other players nothing changes. `chooseMove`, `chooseAnswer` and `chooseTarget` of `ComputerPlayer` are what is
  needed.
- The host left: the game ends, because everybody is connected through the host.

It comes last, after a whole game works on two computers.

## Good to know

- The player who has to act is not always the one whose turn it is: a pawn that a surprise pushed back can
  get a question, and its owner answers. `isMyTurn()` already knows this.
- All the luck has to come from the seed. A `new Random()` inside the game would make the games different.
- Everything of a room is done on the Swing thread. Other threads only wait for messages.
- When the game is over, the host keeps the room open until its player leaves the last page. This way the
  last move reaches everybody.
- When the messages or the rules change, raise `Room.VERSION`: different versions cannot play together.

`RoomTest` opens and joins rooms on one computer, over real connections. `build.sh` and `build.bat` run it.
