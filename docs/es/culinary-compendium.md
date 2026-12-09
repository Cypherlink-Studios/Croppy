---
title: Compendio Culinario
description: Guía de uso del Compendium Hub, Recetas Culinarias, explorador de Crafteos 3x3 y Guías ilustradas en libro escrito.
sidebar:
  order: 15
---

# Compendio, Crafteos 3x3 y Guías

El **Compendio** de Croppy es una enciclopedia interactiva multisección dentro del juego que conecta las recetas de cocina en estaciones, los patrones de crafteo 3x3 y tutoriales ilustrados en libro escrito tanto del núcleo como de addons.

---

## 1. Centro del Compendio (`/croppy compendium`)

Al ejecutar `/croppy compendium` se abre el **Compendium Hub** de 3 filas (`croppy:compendium_hub_menu`) con tres tarjetas principales y contadores localizados en tiempo real:

```text
+-----------------------------------------------------------+
|                  COMPENDIO DE CROPPY                      |
+-----------------------------------------------------------+
|     [Recetas Culinarias]  [Crafteos 3x3]  [Guías]         |
+-----------------------------------------------------------+
```

1. **Recetas Culinarias** (`/croppy recipes` o Clic Derecho con `croppy:recipe_book`): Recetas en estaciones de cocina, rangos térmicos, pasos secuenciales y progreso de descubrimiento.
2. **Crafteos 3x3** (`/croppy crafting`): Referencia siempre visible con todas las recetas de mesa de crafteo registradas del core y addons.
3. **Guías y Tutoriales** (`/croppy guide [capítulo]`): Índice por categorías que abre libros escritos nativos de Minecraft ilustrados.

Todas las secciones incluyen un botón **Volver al Centro** en la esquina inferior izquierda, manteniendo `/croppy recipes`, `/croppy crafting` y `/croppy guide` como accesos directos.

---

## 2. Recetas Culinarias y Categorías Dinámicas de Addons (`/croppy recipes`)

El catálogo culinario (`croppy:recipes_menu`) utiliza un menú de 54 casillas con pestañas de categoría dinámicas (`[ C C C C C C C ]`):

* **Descubrimiento Híbrido de Categorías**: Combina las categorías registradas en `RecipeCategoryRegistry` (nativas y de addons) con el auto-descubrimiento seguro de cualquier categoría adicional referenciada por recetas cargadas, con paginación horizontal (`catprev` / `catnext`) e iconos `item_model`.
* **Categorías Base**: `Todos`, `Panadería`, `Sopas y Guisos`, `Cocina`, `Bebidas` y `Conservas`, ampliables automáticamente mediante addons.
* **Filtros y Búsqueda**: Activa **Listas para Cocinar** (verifica tu inventario) o usa `/croppy recipes search <término>` para buscar por nombre, resultado o ingrediente.

---

## 3. Ficha de Detalle de Receta y Navegación Cruzada

Al hacer clic en cualquier receta descubierta se abre `croppy:recipe_detail_menu`, mostrando:

* **Tarjeta de Resultado**: Nombre localizado del plato, cantidades producidas, categoría con formato MiniMessage y propiedades con etiquetas legibles.
* **Tarjeta de Estación (`S`)**: Conserva el `item_model` personalizado de la estación, indica si hay una cerca y muestra el **rango térmico requerido** (ej. `>= 120°C` o `70°C - 85°C`).
* **Tarjetas de Ingredientes (`I`)**: Indicadores visuales de disponibilidad en inventario (`✔` / `✖`) con conteo exacto.
* **Línea Temporal de Fases (`1`–`7`)**: Nombres de paso localizados, tipos amigables (`Temporizado`, `Interacción manual`, `Ambiental`), políticas de fallo, herramientas requeridas conservando su `item_model` y lecturas térmicas por fase.
* **Enlace Cruzado a Crafteos 3x3**: Si la estación (`S`) o algún ingrediente (`I`) tiene receta en `CraftingRecipeRegistry`, al hacer clic se abre directamente su patrón 3x3 (`croppy:crafting_detail_menu`) y el botón **Volver** regresa a la receta original.

---

## 4. Explorador de Crafteos 3x3 y Vista Detalle (`/croppy crafting`)

La sección de Crafteos 3x3 (`croppy:crafting_menu`) muestra siempre todas las `CraftingRecipe` registradas del core y addons como referencia de progresión:

* **Pestañas y Búsqueda**: Filtra por categoría (`equipment`, `building`, `misc`, etc.) o busca por nombre/ingrediente con `/croppy crafting search <término>`.
* **Patrón Visual 3x3 (`croppy:crafting_detail_menu`)**:
  * Muestra la cuadrícula exacta para recetas **Con Forma (3x3)** y ranuras secuenciales con insignia clara para recetas **Sin Forma**.
  * Resuelve tags vanilla `#minecraft:*` (como `#minecraft:planks`) a un material representativo con etiqueta legible (ej. `Cualquier Planks`).
  * Muestra disponibilidad en inventario y permite **navegación recursiva en sub-ingredientes**: al hacer clic en un ingrediente crafteable (por ejemplo, `croppy:wooden_can` dentro de `croppy:copper_can`) se abre su receta 3x3 y puedes retroceder paso a paso.

---

## 5. Guías Híbridas y Libros Escritos Ilustrados (`/croppy guide`)

Al ejecutar `/croppy guide` se abre un índice por temas (`croppy:guide_menu`) alimentado por archivos `guides/*.yml` del core y addons (o `/croppy guide <id>` para abrir un capítulo directamente):

* **Libro Escrito Nativo**: Al hacer clic en un capítulo se abre la interfaz nativa de libro (`player.openBook(Book)`) sin entregar ítems al inventario, 100% compatible con Minecraft 1.21.4–1.21.11.
* **Ilustraciones y Enlaces Clicables**: Cada página resuelve traducciones `<i18n:...>`, gráficos `<glyph:...>`, desplazamientos `<shift:N>`, vistas previas `<craft_preview:...>`, iconos `<icon:...>` y enlaces clicables (`« Anterior | Índice | Siguiente »`, crafteos 3x3 y recetas culinarias).
* **Manual Core de 8 Capítulos "De la Semilla a la Mesa" (`en-US` y `es-ES`)**:
  1. `croppy:getting_started` *(Primeros Pasos)* — Centro del Compendio, herramientas iniciales y accesos rápidos.
  2. `croppy:crops_and_soil` *(Agricultura y Suelo)* — Plantación, luz/agua, rebrote e Inspector de Cultivos.
  3. `croppy:watering_and_rain` *(Agricultura y Suelo)* — Hidratación diaria, 6 niveles de regadera, recarga y lluvia natural.
  4. `croppy:fertilizers_and_quality` *(Agricultura y Suelo)* — Fertilizantes de Crecimiento/Hidratante/Calidad, regla de 1 nutriente activo, búfer de 30s y grados de calidad.
  5. `croppy:stations_and_heat` *(Cocina y Calor)* — Fuentes de calor vanilla vs. Estufa Rústica, control de °C objetivo, 6 zonas térmicas, Termómetro y peligro de quemaduras.
  6. `croppy:cooking_and_recipes` *(Cocina y Calor)* — Fases secuenciales por tiempo y manuales, comida quemada, descubrimiento experimental y filtro Listo para Cocinar.
  7. `croppy:serving_plates` *(Mesa y Consumo)* — Crafteo de platos limpios, ciclo plato limpio/sucio y lavado en caldero o agua (Shift+Clic derecho lava el stack completo).
  8. `croppy:food_and_effects` *(Mesa y Consumo)* — Nutrición y duración escaladas por calidad, efectos de estado personalizados, leche y antídotos.

## 6. Previews 3×3 en Hover y Tag Libre de Iconos 3D

Al compilar el companion resource pack, Croppy genera automáticamente glifos pixel-art para todos los ítems y crafteos del core y addons (renderizando estaciones y utensilios 3D de Blockbench en isométrico mediante `ModelIsometricRenderer`):

* **`<craft_preview:ns:id>`** (o `<craft_preview:id>`): Muestra la cuadrícula 3×3 con ingredientes y resultado dentro de `<hover:show_text:'...'>` con relleno vertical calibrado cuando el resource pack está cargado, degradando limpiamente a una sola línea de texto sin líneas vacías cuando está desactivado.
* **`<icon:ns:id>` / `<icon:ns:id:lg>`**: Tag MiniMessage de libre uso en menús, lore, chat, actionbars, hologramas de estaciones y guías para mostrar cualquier ítem 2D o estación 3D isométrica en tamaño inline (`10px`) o grande (`16px`), aislado en `WHITE` (`croppy:glyphs`) y degradando a texto vacío sin el resource pack.
