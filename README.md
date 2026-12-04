# Compile

from the root folder if it's the first time compiling:
```bash
mvn install -P CompileOnly -Dskip.yarn=false
```
Or if you already compiled other times:
```bash
mvn install -P CompileOnly
```

Repeat this after each code modification.
# Executing
Open 4 terminals in the root folder.


## Terminal 1: server
```bash
java -jar leshan-server-demo/target/leshan-server-demo-2.0.0-SNAPSHOT-jar-with-dependencies.jar
```

## Terminal 2: luminare 80 W
```
java -jar leshan-client-demo/target/leshan-client-demo-2.0.0-SNAPSHOT-jar-with-dependencies.jar -n lum1 -luminaire -pp 80
```
## Terminal 3: Presence detector
```bash
java -jar leshan-client-demo/target/leshan-client-demo-2.0.0-SNAPSHOT-jar-with-dependencies.jar -n presence1 -presence
```

## Terminale 4: budget energetico
```bash
java -jar leshan-client-demo/target/leshan-client-demo-2.0.0-SNAPSHOT-jar-with-dependencies.jar -n demand1 -demand
```

---
On http://localhost:8080 you should find the web server page with the devices connected.

At the start it will open up only the budget window.
The ones of luminare, presence detector and the logic connecting them are the parts to implement.