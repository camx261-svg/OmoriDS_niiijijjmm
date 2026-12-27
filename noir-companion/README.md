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
- «Cargar» recorre las secciones de NoirTV fila por fila (`Scout`) y guarda títulos y carátulas
  (`Catalog`, `Pictures`) en la carpeta privada de la app; así se navega abajo (`ShelfPage`) sin mover
  NoirTV hasta elegir algo. Hay topes: 12 filas por sección, 24 títulos por fila, 60 por página.
  Buscar no se carga: tiene teclado propio y lee los resultados al momento (`Stock`).
- Si NoirTV abre una lista (episodios, audio, subtítulos, calidad o «¿Continuar viendo?»), el panel la
  muestra (`Menu`, `ListPage`). Solo se puede leer lo que está a la vista, así que el panel desplaza la
  lista de NoirTV y junta los trozos (`Roll`).
- El fondo es un fotograma del vídeo, renovado cada minuto cuando NoirTV no muestra sus controles;
  hasta el primero se usa la imagen de la ficha, difuminada. Solo se guarda en memoria.
- Las etiquetas son las de NoirTV 1.9.9 a 2.1.0; si otra versión las cambia, se ajustan en `Finder`
  y `PanelActivity`. El botón «Diagnóstico» muestra lo que ve en pantalla.

Compilar: `./gradlew testDebugUnitTest assembleDebug` (Android SDK 35, JDK 17 o posterior).
