---
title: Guía de Configuración
description: Referencia exhaustiva del archivo principal config.yml de Croppy, tasas de crecimiento, backends de almacenamiento (PDC vs SQLite) y ajustes de idioma.
sidebar:
  order: 3
---

# Guía de Configuración

El archivo de configuración principal de Croppy se encuentra en `plugins/Croppy/config.yml`. Permite ajustar los ciclos del motor de simulación, la selección del backend de persistencia y el idioma por defecto del servidor.

---

## 1. Simulación y Crecimiento (`growth`)

El bloque `growth` controla el ciclo de vida del motor de simulación agrícola:

```yaml
growth:
  # Frecuencia de los ciclos en ticks del servidor (20 ticks = 1 segundo)
  tick-interval: 20

  # Porcentaje base de progreso acumulado por ciclo cuando se cumplen los requisitos
  base-progress: 1.0

  # Radio horizontal de búsqueda en bloques para detectar agua (4 bloques = área 9x9)
  water-search-radius: 4
```

### Explicación de Parámetros
* **`tick-interval`**: Un valor bajo hace que el cultivo reaccione más rápido a los cambios de luz y lluvia; valores más altos (ej. `40` o `100`) minimizan el consumo de CPU en servidores muy concurridos. Por defecto: `20` ticks (1 segundo).
* **`base-progress`**: Puntos estándar de progreso otorgados por segundo óptimo. Un cultivo que requiera 100 puntos tardará 100 segundos bajo condiciones ideales a `1.0` puntos/segundo.
* **`water-search-radius`**: Distancia de búsqueda de fuentes de agua para hidratar tierra arada, equivalente al comportamiento vanilla (4 bloques).

---

## 2. Motores de Almacenamiento (`storage`)

Croppy soporta dos arquitecturas de almacenamiento de alto rendimiento:

```yaml
storage:
  # Tipo de backend: "pdc" (recomendado) o "sqlite"
  type: "pdc"

  sqlite:
    # Nombre del archivo de base de datos dentro de plugins/Croppy/
    file: "crops.db"
    pool:
      maximum-pool-size: 5
      connection-timeout: 30000
```

### Comparativa de Backends

| Característica | PDC (`pdc`) | SQLite (`sqlite`) |
|---|---|---|
| **Mecanismo Subyacente** | `PersistentDataContainer` del Chunk en Paper | SQLite embebido con pool de conexiones HikariCP |
| **Sobrecarga de I/O** | Cero escrituras adicionales fuera del guardado de chunks | Guardado asíncrono en segundo plano |
| **Dependencias Externas** | Ninguna (API nativa de Paper) | Driver JDBC descargado en el primer inicio vía Libby |
| **Copias de Seguridad** | Integrado de forma natural en los archivos de región del mundo | Archivo `.db` independiente en `plugins/Croppy/` |
| **Uso Recomendado** | Servidores de supervivencia estándar; perfecta sincronización | Servidores con analítica externa o consultas entre chunks |

> **Recomendación**: Mantén `type: "pdc"` para una persistencia ligera y nativa sin configuraciones adicionales.

---

## 3. Localización e Idioma por Defecto (`locale`)

Croppy cuenta con un sistema de internacionalización multi-namespace. El idioma por defecto del servidor y el modo de renderizado de ítems se configuran bajo `locale` en `config.yml`:

```yaml
locale:
  # Idioma por defecto cuando el cliente del jugador carece de traducción o para logs de consola.
  # Idiomas incluidos: en-US, es-ES (ver plugins/Croppy/locales/)
  default: "en-US"
  # Modo de localización para nombres y lore de ítems:
  # - "SERVER_DEFAULT" (predeterminado): Renderiza ítems en locale.default con soporte MiniMessage completo.
  # - "HYBRID_RESOURCE_PACK": Compila los catálogos en assets/<ns>/lang/<mc_locale>.json
  #   durante /croppy pack build y renderiza ítems mediante Component.translatable (extrayendo el color
  #   inicial en tags por carácter como <gradient>) para traducción nativa por cliente.
  item-mode: "SERVER_DEFAULT"
  # Mapeo opcional idioma base -> variante regional primaria (ej. es-VE/es-AR -> es-ES).
  # Útil cuando coexisten múltiples variantes del mismo idioma.
  fallbacks:
    es: "es-ES"
  # Expansión de variantes regionales al compilar lang/*.json en HYBRID_RESOURCE_PACK.
  # Expande cada idioma activo a los locales oficiales del cliente de Minecraft (ej. es_ar, es_ve).
  resource-pack-variants:
    enabled: true
    overrides: {}
```

* **`default`**: Código BCP-47 utilizado cuando un cliente carece de traducción o para los avisos en la consola del servidor. Por defecto: `en-US`.
* **`item-mode`**: Controla cómo se serializan los nombres y el lore de los `ItemStack` garantizando que el NBT/DataComponents sea idéntico entre jugadores y el apilamiento funcione entre idiomas:
  * `SERVER_DEFAULT` (predeterminado): Renderiza los ítems en `locale.default` conservando gradientes y estilos MiniMessage completos.
  * `HYBRID_RESOURCE_PACK`: Emite `Component.translatable` respaldado por `assets/<namespace>/lang/<mc_locale>.json` compilado durante `/croppy pack build`.
* **Retrocompatibilidad**: Si una instalación existente tiene configurado `messages.default-locale`, el plugin lo detectará automáticamente como alternativa.
* **Personalización de Mensajes y Prefijos**: Los idiomas del núcleo se ubican en `plugins/Croppy/locales/` y las sobrescrituras de addons en `plugins/Croppy/addons/<id>/locales/`. Para más detalles, consulta la [Guía de Localización](./localization.md).

---

## 4. Integraciones de Terceros (`integrations`)

Croppy incluye integraciones modulares y fluidas con WorldGuard, PlaceholderAPI, Vault y DecorAte:

```yaml
integrations:
  worldguard:
    # Habilita la verificación de protecciones y regiones mediante WorldGuard
    enabled: true
    # Registra banderas personalizadas (croppy-plant, croppy-harvest, croppy-water, croppy-fertilize, croppy-cook)
    use-custom-flags: true

  papi:
    # Habilita la expansión de PlaceholderAPI para telemetría en tiempo real
    enabled: true
    # Distancia máxima de raycast en bloques para identificar cultivos y estaciones
    raycast-distance: 5

  vault:
    # Habilita operaciones monetarias y validaciones de transacciones mediante Vault
    enabled: true

  decorate:
    # Habilita perfiles de colocación 3D en superficies para platos mediante DecorAte
    enabled: true
```

* **`worldguard`**: Valida regiones protegidas y registra banderas personalizadas agrícolas y culinarias.
* **`papi`**: Proporciona marcadores dinámicos para cultivos, tierra, estaciones y compendio con alcance de raycast configurable.
* **`vault`**: Permite transacciones económicas e interoperabilidad de cobro/depósito para recetas.
* **`decorate`**: Registra perfiles 3D opcionales en superficies para `croppy:plate_clean` y `croppy:plate_dirty` cuando DecorAte está instalado.

Para conocer a fondo todas las banderas y marcadores, consulta la [Guía de Integraciones de Terceros](./integrations.md).

---

## 5. Recetas de Mesa de Crafteo (`crafting`)

Croppy soporta recetas de crafteo nativas de Bukkit para fabricar utensilios, herramientas, regaderas y fertilizantes en mesas de crafteo estándar:

```yaml
crafting:
  # Descubrir automáticamente todas las recetas en el libro del jugador al entrar al servidor
  auto-discover-recipes: true
```

* **`auto-discover-recipes`**: Si se activa (`true`), los jugadores desbloquean automáticamente todas las recetas registradas en su libro de recetas al entrar al servidor. Para la declaración de recetas de crafteo, consulta la [Guía de Recetas de Mesa de Crafteo](./crafting-recipes.md).

---

## 6. Personalización de Herramientas y la Herramienta de Inspección

La herramienta de inspección (`croppy:inspection_tool`) se define de forma modular a través del **Registro de Ítems** en `plugins/Croppy/items/tools/inspector.yml` (utilizando el material base neutro `minecraft:stick` para evitar conflictos con varitas de navegación administrativas). Para personalizar su material, nombre visible, modelo 3D o lore, edita directamente su definición YAML o consulta la [Guía de Ítems y Herramientas](./items-and-tools.md).

### Protección de Interacciones Vanilla (`items.vanilla-interactions`)

Los ítems personalizados de Croppy y sus addons suelen reutilizar materiales base vanilla (como `minecraft:sweet_berries`, `minecraft:potato`, `minecraft:snowball` o `minecraft:glass_bottle`) como portadores visuales de modelos 1.21.4+ (`item-model`). Croppy aplica una protección **safe-by-default** para evitar comportamientos vanilla no deseados:

```yaml
items:
  vanilla-interactions:
    block-place: true
    block-throw: true
    block-tool-use: true
    block-entity-interact: true
    block-undeclared-consume: true
    overrides: {}
    # Ejemplo:
    # overrides:
    #   brewery:grape:
    #     block-place: false
```

* **`block-place`**: Impide colocar ítems custom como bloques o plantas vanilla (las semillas registradas, estaciones de trabajo y cuadros custom quedan exentos automáticamente).
* **`block-throw`**: Impide lanzar proyectiles con ítems basados en materiales arrojables (ej. platos con base `snowball`).
* **`block-tool-use`**: Impide efectos secundarios vanilla no manejados por Croppy (polvo de hueso, arado con azada, tijeras, llenado de botellas de vidrio y compostador) sin bloquear cofres ni puertas.
* **`block-entity-interact`**: Impide alimentar, reproducir o esquilar entidades con ítems custom.
* **`block-undeclared-consume`**: Elimina los Data Components nativos `FOOD`/`CONSUMABLE` en `ItemFactory` (y cancela eventos en ítems heredados) cuando el ítem no declara `food`, `consumable` ni `effects`.
* **`overrides`**: Sobrescrituras por ítem indexadas por su identificador con namespace. Precedencia: **excepciones mecánicas de Croppy > overrides de `config.yml` > overrides de `items/*.yml` > valores globales**.

---

## 7. Consumibles y Efectos de Estado (`consumables`)

Controla el *auto-lore* opcional de nutrición/efectos, la frecuencia de tick de efectos de estado, el HUD opcional y los parámetros de intoxicación alcohólica:

```yaml
consumables:
  auto-lore: false
  effect-tick-interval: 20
  hud:
    enabled: false
  alcohol:
    decay-per-second: 0.25
    milk-reduction: 0.5
    stages:
      tipsy: 20.0
      drunk: 45.0
      heavily-drunk: 70.0
      blackout: 90.0
    nausea-pulse-interval-seconds: 12
    chat-slurring: false
    sway-enabled: false
    hangover:
      enabled: true
      trigger-threshold: 70.0
      duration-seconds: 60
```

---

## 8. Extracción Granular de Recursos de Addons (`addons.extraction`)

Controla qué recursos empaquetados dentro de los JAR de addons se copian de forma no destructiva en `plugins/Croppy/addons/<addon-id>/` al habilitarse. Los archivos existentes en disco **nunca se sobrescriben** y tienen prioridad sobre los recursos del JAR al cargar definiciones y compilar el resource pack:

```yaml
addons:
  extraction:
    config: true
    locales: false
    assets: false
    crafting: false
    crops: false
    glyphs: false
    guides: false
    interactions: false
    items: false
    menus: false
    paintings: false
    processes: false
    recipes: false
    sounds: false
    stations: false
    # Excepciones por addon indexadas por addon id (ej. croppy-cuisine: { locales: true })
    overrides: {}
```

* **`config`**: Por defecto `true` para extraer automáticamente el `config.yml` de cada addon.
* **Categorías de Contenido y Assets (`locales`, `assets`, `crafting`, `crops`, `glyphs`, `guides`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, `sounds`, `stations`)**: Por defecto `false` para mantener limpio el directorio hasta que un administrador habilite globalmente o por addon bajo `overrides`.
* **Fusión por Clave en Locales**: Para `locales/*.yml`, Croppy carga primero los archivos del JAR y superpone las claves presentes en disco; así las claves nuevas de futuras actualizaciones siguen disponibles aunque exista un archivo parcial en disco.

---

## 9. Modo de Glifos del Resource Pack (`resource-pack.glyph-mode`)

Controla cuándo las etiquetas declarativas `<glyph:...>` y los desplazamientos horizontales `<shift:N>` se renderizan con la fuente compilada `assets/croppy/font/glyphs.json` frente a su texto de respaldo (`fallback`):

```yaml
resource-pack:
  # Modo de renderizado de glifos bitmap y desplazamientos (<glyph:...>, <shift:N>):
  # - "AUTO" (por defecto): Muestra glifos a jugadores que cargaron el pack acompañante,
  #   y texto fallback para la consola o jugadores sin pack.
  # - "ALWAYS_GLYPH": Muestra siempre glifos (recomendado si hospedas el pack en proxy o plugin externo).
  # - "ALWAYS_FALLBACK": Muestra siempre el texto fallback y omite desplazamientos.
  glyph-mode: "AUTO"
```

* **`AUTO` (por defecto)**: Utiliza el seguimiento por jugador mediante `PlayerResourcePackStatusEvent` (`ResourcePackService#hasLoadedPack`) para mostrar gráficos bitmap solo a clientes que cargaron el pack y degradar limpiamente a texto en consola o jugadores que lo rechazaron.
* **`ALWAYS_GLYPH`**: Recomendado en redes que distribuyen el pack compilado de forma externa (Velocity/BungeeCord, ItemsAdder, Oraxen o `server.properties`).
* **`ALWAYS_FALLBACK`**: Desactiva glifos y desplazamientos globalmente, renderizando siempre el texto de respaldo.

---

## 10. Modo de Sonidos del Resource Pack (`resource-pack.sound-mode`)

Controla cuándo Croppy envía claves de sonido custom `croppy:*` (o de addons) frente a sus sonidos vanilla de respaldo:

```yaml
resource-pack:
  sound-mode: "AUTO"
```

* **`AUTO` (por defecto)**: Reproduce sonidos custom solo a jugadores que cargaron el resource pack acompañante (`ResourcePackService#hasLoadedPack`) **y** cuando el archivo `.ogg` correspondiente está verificado en `sounds.json` dentro del pack compilado (`ResourcePackService#hasAvailableSound`); en caso contrario usa el fallback vanilla (garantizando cero silencio).
* **`ALWAYS_CUSTOM`**: Envía siempre las claves de sonido custom sin verificar el estado del pack en Paper (recomendado al distribuir el pack por proxy o plugin externo).
* **`ALWAYS_FALLBACK`**: Reproduce siempre los sonidos vanilla de respaldo configurados.
