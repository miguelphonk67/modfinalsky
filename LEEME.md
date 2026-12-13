# Sky Squid Game Utils (Forge 1.20.1)

## Compilar
- Con Java 17: `./gradlew build` (Windows: `gradlew.bat build`). El jar queda en `build/libs/` (skysquidutils-forge-1.20.1-1.0.0.jar).
- Sin instalar nada: sube la carpeta a un repo de GitHub (incluida `.github`) y descarga el jar en Actions > build > Artifacts.

## Instalar
1. En servidor y en cada jugador: este mod, Morpher (versión Forge 1.20.1) y GeckoLib.
2. Al iniciar, el mod copia `downed.animation.json` a `morpher/animations/` (si no existe).
3. Haz `/morpher reload`.

## Cómo se juega
- Al morir, el jugador queda tumbado (/kill y el vacío sí matan).
- Un golpe o clic derecho a un tumbado: te subes encima y empieza el duelo.
- Pulsa la tecla mostrada cuando el aro blanco esté en la zona roja. Un intento por ronda.
- Gana quien acierte más. Empate: hasta 3 rondas extra; si sigue, gana el tumbado.
- Si gana el tumbado: se levanta con 75% de vida y el atacante pierde 1 corazón.
- Si gana el atacante: remate y eliminación.

## Comandos (op)
    /skysquidutils counter <muertos> <limite>
    /skysquidutils counter show | hide
    /skysquidutils counter position top_left | top_right | bottom_left | bottom_right
    /skysquidutils counter offset <x> <y>
    /skysquidutils counter scale <0.5-6>
    /skysquidutils counter color <RRGGBB>
    /skysquidutils counter background <true|false>
    /skysquidutils counter text <formato>   ({muertos} {limite} {faltan})
    /skysquidutils counter auto <true|false>   (sumar solo cada muerte)
    /skysquidutils down | revive | eliminate <jugadores>
    /skysquidutils duel <atacante> <tumbado>
    /skysquidutils reload

## Config
- `config/skysquidutils.toml`: cuánto dura alguien tumbado, qué pasa al acabarse el tiempo y los
  nombres de las animaciones/emotes. Se crea al arrancar y se relee al guardar.
- `config/skysquidutils.json`: rondas, velocidad (slotTicks), vida al liberarse, daño al atacante y contador.

## Animaciones (en downed.animation.json)
specialpose.* / idle / walk ... (tumbado), duel_top, duel_bottom, freed_winner, freed_loser,
finish_attacker, finish_victim.
