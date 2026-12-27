# Ideas guardadas

Nada de esto está en la app todavía.

## Easter eggs: las escenas vivas

Al dejar presionado 3 segundos el icono gigante de una sección, la pantalla se convierte en una escena
animada con la que se puede jugar. Un toque normal en el icono sigue volviendo a Inicio.

| Sección | Escena | Juego |
| --- | --- | --- |
| Anime | El gato bajo la luna, con un torii y pétalos de cerezo | Sigue el dedo con la cabeza; si lo acaricias, cierra los ojos |
| Películas | Cubo de palomitas que saltan ante la luz del proyector | Al tocar el cubo, explotan |
| Deportes | Balón botando, la grada hace la ola, confeti | Toques al balón, con contador |
| En Vivo | Tele antigua que cambia de canal sola | Girar la rueda cambia el canal |
| Series | Sofá de noche ante la tele y una manta que respira | Por decidir |
| Infantil | El oso hace pompas de jabón | Explotarlas |
| Biblioteca | Estantería con libros que se asoman y un gusanito | Por decidir |

Buscar se queda con su teclado. Pendiente: cómo se sale de la escena (propuesta: una casita arriba a la
derecha) y moverla más despacio tras un rato sin tocar, por la batería.

Boceto: `escenas.jpg`; `escenas.js` genera los fotogramas (Node con Playwright).

## Mini jardín de categorías

Las categorías de cada sección como pétalos alrededor de su icono; al tocar una, NoirTV va a ella.
Descartado por ahora. Boceto: `minijardin.js`.

## Los personajes

Los iconos gigantes como personajes que hablan con la cabeza partida. Diálogos en `dialogos.md`; boceto
animado en `personajes.js` (Node con Playwright). Elegidos, todavía sin pasar a la app.

Fondos: dibujitos con referencias que se mueven como lunares, sin el nombre del personaje abajo. Boceto en
`fondos.js`; con el personaje encima, en `junto.js` (Node con Playwright).

Animaciones especiales: un tercio de los diálogos (177) lleva la suya, marcada con 🎬 en `dialogos.md`. Quince de
muestra en `especiales.js`.

Decidido: van las 177, pero poco frecuentes (propuesta: 1 de cada 8 frases, sin repetir hasta que salgan todas).
