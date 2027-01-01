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
| `OnlineGame` | the game on this computer: sends what the player here does, and repeats what the others did | ready |

## What changes on the screens

| Screen | What changes |
| --- | --- |
| New game page | A choice at the top: *this computer*, *open a room* or *join a room*. This computer: as today. Open a room: level, number of players, my name and colour. Join a room: the code, my name and colour. |
| New game page, waiting | Who is already here (name and colour), and a button to leave. The host also sees the code, with a button to copy it, chooses a person or the computer for every free place, and can start without waiting; the places that are still free are left out. When the last player joins, the game opens on all the computers. |
| Game screen | It looks the same. The dice and the pawns work only in my turn. In the turn of another player the hint says who we are waiting for, and I see their dice roll and their pawn walk. The window of a question or a surprise opens only for the player who has to act; the others see the result in the list of moves. |
| Leaving a game | The question before leaving says what happens to the others: the computer plays on, or the game ends for everybody. When the game ended, a message says who left, and the menu opens. |
| End page | It looks the same. Both buttons close the room. |

## Opening and joining a room (`RoomPanel`, `RoomController`)

- For the player the New game page is one page with a choice at the top (`GameMode`). In the code the two rooms
  are a card of their own, `RoomPanel`, so the form of a game on this computer hardly changes.
- Open: `new Host(level, players, name, colour, questions, listener)`, and the page shows `getCode()`.
- Join: `new Guest(new RoomCode(text), name, colour, listener)`. The code is typed in `CodeField`, in boxes of four digits.
- Start before everybody came: `host.startNow(computers)`. The computers get the last seats, and the host chooses for them.
- A wrong name or a text that is not a code is told at its field, before anything is opened or sent. What only
  the host knows (a wrong code, a colour or a name that is taken, a full room) comes back in `closed`, and the
  form is shown again with what was typed.
- `RoomController` is the `Room.Listener`. In `started` it gives the room to the game screen
  (`MainController.startOnline`). In `closed` it shows the reason on the page, or in a game calls
  `MainController.roomClosed`.

## How the game screen does it (`GameController`)

- `start(room, online)` plays `online.getGame()` instead of building a new game.
- Rolling, pressing a pawn, and the windows of a question and a surprise: only when `isMyTurn()`.
- A Swing timer calls `showOthers()`, except while the dice roll, a pawn walks or a window is open. It does the
  next thing that another player did.
- `leaveRoom()` is called when the player goes back to the menu or to a new game, not when the game ends.
- That a player left is the only thing that does not wait for an open window (`isLeavingNext()`). If the game ends,
  the question or the surprise is closed, and then the message says who left.

## When a player leaves

- **A guest lost the connection, or was not heard for 20 seconds (`LOST`):** the game stops for everybody and waits for one minute.
  The program of the guest tries to come back alone; if it was closed, the same code and the same name also work.
  The host sends the seed and everything that happened (`history`), the guest does it all at once (`catchUp`), and the
  game goes on (`BACK`). The host can also decide not to wait.
- **The minute is over, or a guest left (`LEFT`):** the computer plays on for this player. Only the program of the
  host chooses (`playsForComputers()`), and it sends the moves with the seat of who left, like all the others. On
  the other computers nothing changes, and the list of moves says what happened.
- **The host left:** everybody is connected through the host, so a game with two or more other people ends with a
  message. If only one person is left, this person goes on alone against the computer.
- The answers of the computer are not counted in the statistics of the questions.
- Somebody else with the code of a game that already started is refused. A connection that is silent for less than
  20 seconds is not a problem: nobody notices it.

## Good to know

- The player who has to act is not always the one whose turn it is: a pawn that a surprise pushed back can
  get a question, and its owner answers. `isMyTurn()` already knows this.
- All the luck has to come from the seed. A `new Random()` inside the game would make the games different.
- Everything of a room is done on the Swing thread. Other threads only wait for messages.
- When the game is over, the host keeps the room open until its player leaves the last page. This way the
  last move reaches everybody.
- When the messages or the rules change, raise `Room.VERSION`: different versions cannot play together.

`RoomTest` opens and joins rooms on one computer, over real connections, and `OnlineGameTest` plays whole games.
`RoomPageTest` opens, joins and leaves rooms on the screens. `build.sh` and `build.bat` run them.
