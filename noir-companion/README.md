# Panel Noir (prueba)

Panel para la pantalla inferior de la AYN Thor con las secciones y los controles de NoirTV.
Proyecto independiente de OmoriDS: no comparte código ni se incluye en su APK.

- No modifica NoirTV ni contiene código suyo. Un servicio de accesibilidad busca sus botones
  por su etiqueta y los pulsa (`NoirService`, `Finder`).
- Solo lee ventanas de `com.noir.tv` y no tiene permiso de Internet.
- La barra de progreso usa la de NoirTV. NoirTV solo la muestra junto a sus controles; mientras
  están ocultos, el panel calcula el minuto por el tiempo transcurrido.
- El menú (`GardenView`) es el Inicio de NoirTV con sus secciones alrededor; la elegida ocupa la
  pantalla, y al tocar su icono se vuelve a Inicio. Los iconos están dibujados en `Icons`.
- Cada sección, menos Buscar, tiene un personaje que habla (`Act`): `Cast` lo mueve, `Script` elige la frase,
  `Speech` la escribe, `Motifs` dibuja el fondo y `Stunts` las animaciones de algunas frases. Las frases salen de
  `ideas/dialogos.md` con `python3 ideas/frases.py`, y los dibujos (`assets/dibujos.txt`) de `ideas/dibujos.js`.
  Casi todas las animaciones se cuentan en `assets/animaciones.txt` y las interpreta `Show`.
- Al dejar presionado un personaje 3 segundos se abre su juego (`Games`); los récords se guardan en el dispositivo.
- Buscar tiene teclado propio (`KeysView`) y muestra los resultados que NoirTV tiene a la vista; al
  deslizar abajo, el panel desplaza NoirTV y va sumando (`Shelf`, `ShelfPage`, `Stock`). Las imágenes se
  recortan de una captura de NoirTV y solo se guardan en memoria.
- Si NoirTV abre una lista (episodios, audio, subtítulos, calidad o «¿Continuar viendo?»), el panel la
  muestra (`Menu`, `ListPage`). Solo se puede leer lo que está a la vista, así que el panel desplaza la
  lista de NoirTV y junta los trozos (`Roll`).
- El fondo es un fotograma del vídeo, renovado cada minuto cuando NoirTV no muestra sus controles;
  hasta el primero se usa la imagen de la ficha, difuminada. Solo se guarda en memoria.
- Las etiquetas son las de NoirTV 1.9.9 a 2.1.0; si otra versión las cambia, se ajustan en `Finder`
  y `PanelActivity`. El botón «Diagnóstico» muestra lo que ve en pantalla.

Compilar: `./gradlew testDebugUnitTest assembleDebug` (Android SDK 35, JDK 17 o posterior).
