---
title: Localización e i18n
description: Guía completa del sistema de paquetes de idioma BCP-47 de Croppy, resolución en cascada, formato MiniMessage e integración con Crowdin.
sidebar:
  order: 19
---

# Localización e Internacionalización de Croppy (i18n)

Este documento describe el diseño, la arquitectura, las convenciones de claves y el flujo de trabajo para el sistema de internacionalización (i18n) de Croppy y su integración con Crowdin.

---

## 1. Visión Arquitectónica

Croppy sigue una estricta **Arquitectura Hexagonal (Puertos y Adaptadores)** para desacoplar la lógica de dominio de las APIs de Minecraft/Paper y de las herramientas externas de traducción:

```text
+--------------------------------------------------------+
|                      croppy-api                        |
|   Contratos en Java 21 puro, cero dependencias         |
|   * MessageKey y LocaleRef                             |
|   * TranslationProvider (puerto SPI de consulta)       |
|   * AddonTranslations y AddonMessenger                 |
|   * MessageRecipient, PrefixMode e ItemLocaleMode      |
+--------------------------+-----------------------------+
                           | implementado por
+--------------------------v-----------------------------+
|                      croppy-core                       |
|   Motor de dominio y catálogo puro en memoria          |
|   * DefaultMessageCatalog (mapa atómico por namespace) |
|   * YamlLocaleLoader (listas YAML y merge por clave)   |
|   * I18nReferenceResolver (<i18n:...> y overrides)     |
|   * LocaleValidator y LocaleValidationReport           |
+--------------------------+-----------------------------+
                           | adaptado por
+--------------------------v-----------------------------+
|                     croppy-paper                       |
|   Adaptador de plataforma Paper (Paper 1.21.4–1.21.11) |
|   * PaperMessageService (MiniMessage & Adventure)      |
|   * PaperAddonTranslations y PaperAddonMessenger       |
|   * ItemFactory y ResourcePackLangCompiler             |
|   * Menús por jugador y hologramas PacketEvents        |
+--------------------------------------------------------+
```

> [!NOTE]
> Los desarrolladores de addons Java que deseen consultar o proveer mensajes localizados mediante `TranslationProvider`, `MessageKey`, `LocaleRef` o `PaperMessageService#arg` deben consultar [Puertos, Logging y Registros](./api/ports-and-registries.md).

---

## 2. Resolución Determinista en Cascada (Fallback)

Al resolver un mensaje para una audiencia (como un `Player`), el catálogo evalúa por clave la siguiente cadena de fallback dentro del namespace objetivo:

1. **Etiqueta Exacta del Cliente**: Coincide con el idioma del cliente Minecraft del jugador (ej. `es-VE`).
2. **Fallback al Idioma Base**: Consulta el catálogo del idioma base sin región (ej. `es`).
3. **Fallback Primario Configurado**: Consulta `locale.fallbacks.<lang>` en `config.yml` (ej. `es: "es-ES"`).
4. **Hermano Regional del Mismo Idioma**: Resuelve de forma determinista desde otra variante cargada que comparta el mismo idioma base (ej. `es-VE` → `es-ES`), permitiendo que archivos regionales parciales (como `es-AR.yml`) hereden el resto de claves.
5. **Idioma Predeterminado del Servidor**: Configurado mediante `locale.default` en `config.yml` (con respaldo heredado de `messages.default-locale`; por defecto `en-US`).
6. **Idioma Fuente Canónico Embebido**: Fallback canónico `en-US` integrado dentro del JAR del plugin o del addon propietario.
7. **Token Seguro de Clave Faltante**: Si la clave falta en todos los catálogos de ese namespace, devuelve `<missing:namespace:value>` sin lanzar excepciones ni detener el tick del servidor. Las claves faltantes se registran con limitación de frecuencia para evitar saturación de logs.

> [!TIP]
> En modo `HYBRID_RESOURCE_PACK`, `ResourcePackLangCompiler` también expande los idiomas activos a los archivos regionales oficiales del cliente de Minecraft en `assets/<ns>/lang/<mc_locale>.json` (como `es_ar.json`, `es_ve.json`, `es_uy.json`, `es_ec.json`, `es_mx.json`, `es_cl.json`), salvo que se desactive o personalice en `locale.resource-pack-variants` dentro de `config.yml`.

---

## 3. Taxonomía y Estructura de Claves

Todas las claves de mensajes utilizan rutas jerárquicas en minúsculas separadas por puntos:

| Prefijo | Alcance | Ejemplos |
|---|---|---|
| `general.*` | Mensajes comunes del plugin y prefijo | `general.prefix`, `general.no-permission`, `general.reload-success` |
| `command.*` | Respuestas de comandos, argumentos y errores | `command.give.received`, `command.list.category-header` |
| `inspector.*` | Tarjeta de inspección de cultivos, estados y líneas | `inspector.title`, `inspector.species`, `inspector.progress` |
| `watering.*` | Regaderas y avisos de hidratación | `watering.refilled`, `watering.empty` |
| `fertilizer.*` | Fertilizantes y enriquecimiento del suelo | `fertilizer.applied`, `fertilizer.already-applied` |
| `station.*` | Estaciones, temperatura y barras de acción | `station.temperature`, `station.empty-feedback` |
| `prompt.*` | Prompts interactivos en chat (ej. temperatura) | `prompt.temperature-prompt`, `prompt.temperature-bounds` |
| `content.*` | Reemplazos opcionales de definiciones | `content.item.croppy.wheat_seeds.name` |

### Reemplazos de Localización de Contenido

Croppy permite traducir ítems, recetas o estaciones sin modificar ni duplicar los archivos YAML originales. Si un archivo de idioma define:

```yaml
content:
  item:
    croppy:
      wheat_seeds:
        name: "<yellow>Semillas de Trigo Doradas</yellow>"
        lore:
          - "<gray>Planta estas semillas en tierra arada.</gray>"
          - "<gold>Calidad superior garantizada.</gold>"
```

`PaperMessageService` evalúa los campos declarativos mediante una precedencia estricta de 3 niveles:

1. **Referencia Explícita `<i18n:...>`**:
   * Como valor completo (`"<i18n:menu.grinder.title>"`) o inline (`"<gold><i18n:station.grill.title></gold> <gray>({slots.occupied}/4)</gray>"`), resuelta recursivamente hasta profundidad 3 antes de sustituir placeholders.
   * Por defecto apunta al namespace del addon o ítem propietario; `<i18n:croppy:general.cancel>` permite referencias explícitas de solo lectura entre namespaces.
2. **Override Implícito por Convención (`content.*`)**:
   * Claves acotadas por namespace: `content.item.<val>.(name|lore)`, `content.species.<val>.name`, `content.recipe.<val>.name`, `content.category.<val>.name`, `content.station.<val>.(name|hologram)`, `content.menu.<val>.title` y `content.effect.<val>.name` (manteniendo compatibilidad con `content.item.<ns>.<val>.*` en el core).
   * Las listas YAML de strings (`List<?>`) se aplanan con saltos `\n` y se consultan como lista ordenada mediante `TranslationProvider#getTemplateList`.
3. **Valor Literal YAML**: Si no hay referencia ni override, conserva la cadena MiniMessage literal definida en el YAML de contenido.

---

## 4. Parámetros y Seguridad contra Inyección de Etiquetas

Croppy utiliza **Kyori Adventure MiniMessage** para todo el formato de texto hacia el jugador:

```yaml
command:
  give:
    received: "<green>Has recibido <yellow><amount>x</yellow> <item>.</green>"
```

### Sanitización de Argumentos

Los valores dinámicos no confiables (nombres de jugadores, textos libres de entrada externa) DEBEN pasarse utilizando `PaperMessageService.arg(key, value)` o `PaperMessageService.args(...)`.

Estos métodos envuelven los valores en `Placeholder.unparsed(key, stringValue)`, impidiendo que un usuario malicioso inyecte etiquetas de formato o eventos de clic (ej. `<click:run_command:/op>`).

Cuando se requiera formato enriquecido intencional (como subcomponentes pre-formateados o gradientes), pase un `Component` de Adventure a `PaperMessageService.arg(key, component)`.

---

## 5. Añadir un Nuevo Idioma

### Paso 1: Crear el Archivo de Traducción

Crea un archivo nuevo en `croppy-paper/src/main/resources/locales/<etiqueta-locale>.yml` (ej. `fr-FR.yml` o `de-DE.yml`).

### Paso 2: Copiar Claves desde la Fuente Canónica

Copia todas las claves desde `croppy-paper/src/main/resources/locales/en-US.yml` y traduce sus valores utilizando sintaxis MiniMessage.

### Paso 3: Verificar la Integridad Localmente

Ejecuta el validador automático de idiomas:

```powershell
.\gradlew.bat test --tests "dev.darkblade.croppy.platform.paper.i18n.LocaleResourcesIntegrityTest"
```

El test comprueba:
- Sintaxis correcta del mapeo YAML.
- Valores no vacíos en todas las entradas.
- 100% de sincronización de claves entre el nuevo idioma y `en-US.yml`.

---

## 6. Integración con Crowdin

Croppy se integra con [Crowdin](https://crowdin.com) para permitir traducciones colaborativas.

### Configuración (`crowdin.yml`)

El archivo raíz `crowdin.yml` mapea la fuente en inglés hacia las traducciones de destino:

```yaml
project_id_env: CROWDIN_PROJECT_ID
api_token_env: CROWDIN_PERSONAL_TOKEN
base_path: "."
base_url: "https://api.crowdin.com"

preserve_hierarchy: true

files:
  - source: /croppy-paper/src/main/resources/locales/en-US.yml
    translation: /croppy-paper/src/main/resources/locales/%locale%.yml
    update_option: update_as_unapproved
```

### Sincronización CI/CD con GitHub Actions

- **`.github/workflows/build.yml`**: Se ejecuta en cada push y PR para verificar compilación, tests e integridad de idiomas.
- **`.github/workflows/crowdin-sync.yml`**: Sube automáticamente las claves actualizadas de `en-US.yml` a Crowdin y crea pull requests con las nuevas traducciones aportadas por la comunidad.
- **Secretos requeridos en el repositorio**:
  - `CROWDIN_PROJECT_ID`: ID numérico del proyecto en Crowdin.
  - `CROWDIN_PERSONAL_TOKEN`: Token de acceso personal con permisos sobre el proyecto.

### Independencia en Tiempo de Ejecución

Croppy es completamente independiente de Crowdin en el servidor. El plugin ejecuta validaciones locales con `LocaleValidator` durante el arranque y en `/croppy reload locales`, sin realizar llamadas de red externas para funcionar.

---

## 7. Catálogos Multi-Namespace para Addons, Superficies por Jugador y Modos de Ítem

### Aislamiento por Namespace y Fusión por Clave

- `DefaultMessageCatalog` mantiene un contenedor aislado por namespace (`croppy` más el `namespace` de cada addon habilitado).
- `/croppy reload` reemplaza únicamente el bucket de `croppy` sin afectar a los addons activos, mientras que `AddonDecommissioner` purga el namespace del addon al deshabilitarlo o descargarlo.
- Al cargar `locales/*.yml` de un addon JAR, las entradas embebidas se fusionan clave por clave con las sobrescrituras en `plugins/Croppy/addons/<id>/locales/*.yml` (consulta `addons.extraction.locales` en `config.yml`).
- Para recargar idiomas sin reiniciar ClassLoaders de addons, utiliza `/croppy reload locales`.

### GUIs por Jugador y Hologramas por Espectador

- **`PaperMenuRenderer` y `PaperMenuListener`**: Títulos de menús, nombres/lore de slots, plantillas condicionales, acciones `SEND_MESSAGE` y feedback de `StationActionContributor` se renderizan en el idioma de cada `Player`.
- **`PacketStationDisplay`**: Los hologramas de estaciones (`text_display.format` y actionbar compacto) se renderizan en el servidor por idioma de espectador agrupando cada ciclo por `LocaleRef` activo, preservando gradientes MiniMessage completos sin depender del resource pack.
- **Efectos de Estado**: Resuelven `content.effect.<val>.name` o `CustomStatusEffect#getDisplayName(LocaleRef)`.

### Modos Duales de Localización de Ítems (`locale.item-mode`)

Para que los ítems compartan exactamente el mismo NBT/DataComponents y se apilen correctamente entre clientes con distintos idiomas:

- **`SERVER_DEFAULT`** *(predeterminado)*: `ItemFactory` (y `ItemMetadataContributor#resolveDisplayName` / `formatLore(StoredItem, LocaleRef)`) renderiza los ítems usando `locale.default` con formato MiniMessage completo.
- **`HYBRID_RESOURCE_PACK`**: `ResourcePackLangCompiler` genera archivos UTF-8 `assets/<namespace>/lang/<mc_locale>.json` al ejecutar `/croppy pack build` (con claves `<namespace>.<key>` y sufijos `.0`, `.1` para cada línea de lore). `ItemFactory` compila los textos a `Component.translatable` con argumentos `%s` preservando el estilo (y aplicando el color inicial si hay `<gradient>`/`<rainbow>`), logrando traducción nativa en cada cliente sin romper el apilamiento.
