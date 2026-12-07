---
title: Sistema de Addons y Extensibilidad
description: Guía completa de arquitectura y desarrollo del Sistema de Addons de Croppy, con soporte para packs declarativos, extensiones Java, grafo de ClassLoaders DAG y recarga en caliente segura.
sidebar:
  order: 21
---

# Sistema de Addons y Extensibilidad

Croppy incorpora un **Motor de Addons** oficial y desacoplado que permite tanto a administradores de servidores como a desarrolladores de Java expandir la simulación agrícola, cultivos, ítems, estaciones de cocina y recetas culinarias sin modificar el código base del plugin.

El sistema se rige por límites arquitectónicos estrictos:
- **Packs de Contenido Declarativo**: Definiciones puras en YAML y assets para resource packs sin necesidad de compilar código Java.
- **Addons de Código Java**: Archivos JAR modulares que implementan `CroppyAddon` en entornos aislados `AddonClassLoader`, con delegación DAG entre dependencias y hot-swapping seguro en 5 fases — consulta [Desarrollo de Addons en Java](./api/addon-development.md).
- **Variables y Contratos Extensibles**: Los addons pueden registrar tipos `DataType<T>` persistentes, namespaces `VariableProvider` y hooks `GrowthModifier` — consulta la [Referencia de API](./api/index.md).
- **Fusión Automática de Resource Packs**: Los assets ubicados en `assets/<namespace>/` dentro de los addons se combinan automáticamente en el resource pack del servidor.

---

## 1. Modelo Arquitectónico y Jerarquía de Capas

Croppy implementa un modelo de contenido en tres capas de prioridad:

```text
+-------------------------------------------------------------------------------+
|                       JERARQUÍA DE CONTENIDO Y PRIORIDAD                      |
+-------------------------------------------------------------------------------+
|                                                                               |
|  [ 1. OVERRIDES DEL SERVIDOR LOCAL ] (plugins/Croppy/crops/, items/, etc.)    |
|     * Prioridad Máxima: Sobrescribe cualquier definición de addon o del core. |
|     * Ajustes rápidos para administradores sin necesidad de reempaquetar.     |
|                                                                               |
|  [ 2. CAPA DE ADDONS ] (plugins/Croppy/addons/*.jar o carpetas)               |
|     * Unidades distribuibles con su propio namespace y manifiesto addon.yml.  |
|     * Pueden contener YAMLs declarativos, modelos 3D/texturas o código Java.  |
|                                                                               |
|  [ 3. NÚCLEO CROPPY DEFAULT ] (Contenido base de fábrica)                     |
|     * Cultivos y recetas estándar provistas por el plugin Croppy.             |
|                                                                               |
+-------------------------------------------------------------------------------+
```

---

## 2. El Manifiesto del Addon (`addon.yml`)

Todo addon debe declarar un archivo `addon.yml` en su raíz:

```yaml
# Identificador único del addon (minúsculas, números, guiones, puntos y guiones bajos)
id: arcane-farming

# Nombre legible para humanos
name: "Arcane Farming"

# Versión semántica
version: "1.0.0"

# Namespace principal de recursos perteneciente a este addon
namespace: arcane

# Clase principal opcional que implementa CroppyAddon.
# Si se omite o queda vacía, ¡Croppy lo trata como un Pack de Contenido Declarativo!
main: dev.darkblade.croppy.arcane.ArcaneFarmingAddon

# Metadatos opcionales de autores
authors:
  - DarkBladeDev
  - ContributorOne

# Descripción breve opcional
description: "Cultivos mágicos, fases lunares y mecánicas de infusión en altares."

# Dependencias requeridas (resueltas topológicamente en orden estricto)
dependencies:
  - croppy

# Dependencias blandas/opcionales (cargadas antes de este addon si están presentes)
softDependencies:
  - exotic-fruits
```

### Reglas de Validación
* `id` y `namespace`: Deben cumplir estrictamente con la expresión regular `^[a-z0-9_.-]+$`.
* `main`: Debe apuntar a una clase pública con constructor sin argumentos que implemente `dev.darkblade.croppy.api.addon.CroppyAddon`.
* Las dependencias circulares (`A -> B -> A`) son detectadas mediante el algoritmo de Kahn y rechazadas al inicio.

---

## 3. API de Desarrollo en Java

Los addons en código Java interactúan con Croppy exclusivamente a través de contratos de `croppy-api` (con adaptación opcional a Paper mediante `PaperAddonContext`). Toda la especificación técnica —grafo de ClassLoaders, protocolo de desmantelamiento en 5 fases, variables tipadas personalizadas, proveedores de expresiones y puertos SPI— se encuentra ahora en la subsección dedicada de la API:

- **[Resumen de la API y Contratos Base](./api/index.md)**: Arquitectura hexagonal, configuración Gradle, mapa de paquetes y tipos de valor `Key` / `BlockPosition`.
- **[Desarrollo de Addons en Java](./api/addon-development.md)**: `CroppyAddon`, `AddonContext`, `PaperAddonContext`, `AddonConfig`, delegación DAG en `AddonClassLoader`, hot-swapping en 5 fases, seguridad de cultivos latentes y hooks de crecimiento.
- **[Sistema de Variables Tipadas](./api/typed-variables.md)**: Esquemas `DataType<T>`, `DataTypeRegistry`, `TypedVariableStore`, `VariableOperation<T>` y `VariableStoreBinaryCodec`.
- **[Proveedores de Variables y Expresiones](./api/expressions-and-providers.md)**: Namespaces de `VariableProvider`, `EvaluationContext`, compilación AST Pratt y `ContextualTextFormatter`.
- **[Puertos, Logging y Registros](./api/ports-and-registries.md)**: `Registry<T>`, registros de dominio, `CroppyLogger`, `ProtectionPort`, `EconomyPort` y `TranslationProvider`.

---

## 4. Guía para Creadores de Contenido: Packs Declarativos

Un pack declarativo no requiere conocimientos de programación. Simplemente coloca tus archivos en `plugins/Croppy/addons/<tu-pack>/`:

```text
plugins/Croppy/addons/exotic-fruits/
├── addon.yml
├── locales/
│   ├── en-US.yml
│   └── es-ES.yml
├── crops/
│   └── dragonfruit.yml
├── items/
│   ├── seeds/
│   │   └── dragonfruit_seeds.yml
│   └── ingredients/
│       └── dragonfruit.yml
├── recipes/
│   └── dragonfruit_smoothie.yml
├── glyphs/
│   └── guides.yml
├── guides/
│   └── dragonfruit_guide.yml
├── sounds/
│   └── dragonfruit_sounds.yml
└── assets/
    └── exotic_fruits/
        ├── models/item/dragonfruit.json
        └── textures/item/dragonfruit.png
```

Croppy se encargará automáticamente de:
1. Parsear `addon.yml`.
2. Cargar `locales/*.yml` dentro del namespace aislado `exotic_fruits` (con soporte para tags `<i18n:...>` y overrides `content.*`).
3. Registrar cultivos, ítems, recetas, glifos (`glyphs/*.yml`), capítulos de guías (`guides/*.yml`) y catálogos de sonidos (`sounds/*.yml`) en los registros del núcleo.
4. Fusionar `assets/exotic_fruits/` (incluyendo `sounds.json` y audios `.ogg` Mono 44.1 kHz) en el resource pack del servidor y compilar los glifos registrados en `assets/croppy/font/glyphs.json`.

### Glifos Declarativos (`glyphs/*.yml`)

Los addons pueden declarar iconos y diagramas bitmap reutilizables en `glyphs/*.yml` (glifo único o mapa `glyphs:`) sin coordinar codepoints Unicode manualmente:

```yaml
glyphs:
  guide/dragonfruit:
    texture: "exotic_fruits:item/dragonfruit" # assets/exotic_fruits/textures/item/dragonfruit.png
    height: 16                                # 1..256 px (por defecto: 8)
    ascent: 12                                # debe cumplir ascent <= height
    fallback: "<light_purple>[Dragonfruit]</light_purple>"
```

- Los codepoints se asignan de forma determinista por orden lexicográfico de `Key` (`U+E000–U+F6FF`, reservando `U+F700–U+F8FF`) y se compilan en `assets/croppy/font/glyphs.json` durante `/croppy pack build`, con validación automática de PNGs en el ZIP.
- Referéncialos en mensajes, menús o páginas de guías mediante `<glyph:exotic_fruits:guide/dragonfruit>` (o `<glyph:guide/dragonfruit>` dentro del mismo namespace) y alinea gráficos con `<shift:N>` (`-1024..1024` px).

### Guías Declarativas (`guides/*.yml`)

Los addons pueden registrar capítulos ilustrados en libro escrito directamente dentro de `/croppy guide`:

```yaml
id: "exotic_fruits:dragonfruit_guide"
category: "exotic_fruits:exotic_farming"
order: 50
icon: "exotic_fruits:dragonfruit"
title: "<i18n:guide.dragonfruit.title>"
subtitle: "<i18n:guide.dragonfruit.subtitle>"
author: "Exotic Fruits"
pages:
  - |
    <shift:44><glyph:exotic_fruits:guide/dragonfruit>

    <dark_purple><bold>Cultivar Dragonfruit</bold></dark_purple>
    <black>Planta las semillas en suelo cálido y revisa tus recetas:</black>
    <click:run_command:'/croppy recipes'><dark_blue><underlined>Abrir Recetas</underlined></dark_blue></click>
```

### Sonidos Declarativos (`sounds/*.yml`)

Los addons pueden registrar definiciones de sonido junto con su respaldo vanilla bajo `sounds/*.yml` (sonido único o mapa `sounds:`), rastreados automáticamente mediante `AddonContext#getSoundRegistry()` y limpiados en la Fase 4 de desmantelamiento:

```yaml
sounds:
  station.press.squeeze:
    sound: "exotic_fruits:station.press.squeeze"
    fallback: "minecraft:block.composter.fill_success"
    category: "BLOCKS"
    volume: 0.9
    pitch: 1.0
    pitch_variance: 0.06
    spatial: true
```

- Incluye los `.ogg` en **Mono 44.1 kHz** bajo `assets/<namespace>/sounds/` y decláralos en `assets/<namespace>/sounds.json`. `/croppy pack build` valida cada entrada de `sounds.json` contra los `.ogg` del ZIP compilado y activa la reproducción custom automáticamente en `resource-pack.sound-mode: AUTO`.

### Extracción Granular y Sobrescrituras en Disco para Addons JAR

Los administradores pueden configurar `addons.extraction` en `config.yml` en 15 categorías (`config`, `locales`, `assets`, `crafting`, `crops`, `glyphs`, `guides`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, `sounds`, `stations`) globalmente o por addon (`overrides.<addon-id>`):
- Los archivos del JAR se extraen en `plugins/Croppy/addons/<id>/<categoria>/` **solo si no existen en disco** (sin sobrescribir ediciones previas).
- Los archivos en disco tienen prioridad sobre los del JAR (`locales/` usa fusión clave por clave; `assets/` se superpone durante `/croppy pack build`; las categorías YAML reemplazan entradas del JAR con la misma ruta y permiten añadir archivos nuevos).

---

## 5. Referencia de Comandos

Todos los comandos de gestión de addons requieren el permiso `croppy.admin.addon`:

| Comando | Descripción |
|---|---|
| `/croppy addon list` | Muestra la lista de addons descubiertos, versión, tipo (Java / Pack) y estado (`ON_DISK`, `LOADED`, `ENABLED`). |
| `/croppy addon status <addonId>` | Muestra información detallada: metadatos, clases cargadas, especies/ítems registrados y listeners activos. |
| `/croppy addon load <addonId \| all>` | Carga el manifiesto y prepara el ClassLoader en memoria (estado `LOADED`). |
| `/croppy addon enable <addonId \| all>` | Activa el addon, ejecuta `onEnable` y registra su contenido en el juego (estado `ENABLED`). |
| `/croppy addon disable <addonId \| all>` | Ejecuta el protocolo de 5 fases, desregistrando listeners y registros del juego (estado `LOADED`). |
| `/croppy addon unload <addonId \| all>` | Cierra completamente el ClassLoader y libera referencias de memoria (estado `ON_DISK`). |
