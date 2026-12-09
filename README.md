# Classroom Polling and Voting System

A Java TCP client-server application for creating classroom polls, collecting
one vote per student, and showing live results. It includes Swing GUI and
command-line entry points.

## Requirements

- Java Development Kit 8 or newer
- Maven 3.8 or newer (optional)

## Build

Compile all source files:

```bat
javac -encoding UTF-8 -d out src\common\*.java src\server\*.java src\client\*.java src\gui\*.java
```

Or use Maven:

```bat
mvn test
```

## Run the GUI

Start the teacher/server window:

```bat
java -cp out server.ServerFrame
```

In the teacher window, enter a port (for example `5000`) and choose
**Start server**. Then create a poll by entering the question and one answer
option per line.

Start a student login window on another machine:

```bat
java -cp out gui.LoginFrame
```

Enter the student name, the teacher machine's IP address, and port `5000`.
The server and students must be able to reach one another over the network.

## Run from the command line

Teacher/server console:

```bat
java -cp out server.ServerMain 5000
```

Student console:

```bat
java -cp out client.ClientMain
```

## Protocol

Communication uses UTF-8 newline-delimited TCP messages. Commands and Base64
encoded fields are separated by `|`. Each student may submit only one vote for
each active poll.

## Project structure

- `src/common` - shared protocol and poll model
- `src/server` - TCP server and teacher interfaces
- `src/client` - student network client and interface
- `src/gui` - student login interface
