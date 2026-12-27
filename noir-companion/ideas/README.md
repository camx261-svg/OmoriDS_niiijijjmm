# Ideas guardadas

Los personajes, los fondos y los diálogos están en la app desde la 0.15; las 177 animaciones y los juegos, desde la
0.16. El mini jardín, no.

## Easter eggs: los juegos escondidos

En la app desde la 0.16 (`Game`, `Games`).

Al dejar presionado 3 segundos el icono gigante de una sección, la pantalla se convierte en una escena
animada con la que se puede jugar. Un toque normal en el icono sigue volviendo a Inicio.

| Sección | Escena | Juego |
| --- | --- | --- |
| Anime | El gato bajo la luna, con un torii y pétalos de cerezo | Sigue el dedo con la cabeza; si lo acaricias, cierra los ojos |
| Películas | Cubo de palomitas que saltan ante la luz del proyector | Al tocar el cubo, explotan |
| Deportes | Balón botando, la grada hace la ola, confeti | Toques al balón, con contador |
| En Vivo | Tele antigua que cambia de canal sola | Girar la rueda cambia el canal |
| Series | Maratón en el sofá, bajo una manta que respira | Despertarlo a toques; cuántos capítulos aguanta |
| Infantil | El oso hace pompas de jabón | Explotarlas |
| Biblioteca | Estantería de Doña Pendiente con un gusanito | Atraparlo antes de que se coma los libros |

Buscar se queda con su teclado. Se sale con la casita de arriba a la derecha. Si nadie toca durante un minuto, la
escena va más despacio, por la batería. Guardan récord Michi, Golazo, Maratón, Osito Tito y Doña Pendiente.

Los protagonistas son los personajes: Michi araña si te pasas de caricias, Golazo es el balón, Zapi es la tele, Don
Claqueta aguanta las palomitas y Osito Tito mete frases tristes en las pompas. Boceto nuevo: `juegos.js`.

Boceto viejo, sin personajes: `escenas.jpg`; `escenas.js` genera los fotogramas (Node con Playwright).

## Mini jardín de categorías

Las categorías de cada sección como pétalos alrededor de su icono; al tocar una, NoirTV va a ella.
Descartado por ahora. Boceto: `minijardin.js`.

## Los personajes

Los iconos gigantes como personajes que hablan con la cabeza partida. Diálogos en `dialogos.md`; boceto
animado en `personajes.js` (Node con Playwright). En la app desde la 0.15.

Fondos: dibujitos con referencias que se mueven como lunares, sin el nombre del personaje abajo. Boceto en
`fondos.js`; con el personaje encima, en `junto.js` (Node con Playwright).

Animaciones especiales: un tercio de los diálogos (177) lleva la suya, marcada con 🎬 en `dialogos.md`. Quince de
muestra en `especiales.js`.

Van las 177, pero poco frecuentes: 1 de cada 8 frases, sin repetir hasta que salgan todas.

Las 15 de `especiales.js` son clases en `Stunts.java`; las otras 162 se cuentan en `assets/animaciones.txt`, sin tocar
código (cómo se escriben: `Show.java` y `Track.java`). Para sumar una: su 🎬 en `dialogos.md`, su texto en
`animaciones.txt` y, si hace falta, su dibujo en `objetos.js`; después, `python3 frases.py`. Regenerar dibujos:
`node dibujos.js ../app/src/main/assets/dibujos.txt` (necesita Playwright y `svgpath`).
