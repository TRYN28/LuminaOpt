# LuminaOpt — Mod de Optimización y Shaders para Minecraft (26.4.1+)

**LuminaOpt** es un mod de optimización de cliente e instalador universal de doble clic estilo OptiFine para **Minecraft Java Edition** (soporte nativo para **26.4.1**, **26.4**, **26.3**, **26.2**, **26.1.2**, **1.21.4**, **1.21.1** y **1.20.1** en **Fabric**, **NeoForge** y **Forge**).

## Características Principales
- **Instalador `.jar` de doble clic estilo OptiFine:** Detecta automáticamente `.minecraft`, verifica que la versión original esté instalada, crea un perfil propio en el launcher oficial y **mantiene Minecraft Realms 100% funcional**.
- **100% Cliente (Funciona en Servidores Multijugador y Realms):** No requiere instalación en servidor.
- **Sin dependencias manuales:** El instalador descarga automáticamente los motores open-source exactos para tu versión y loader desde la API oficial de Modrinth (**Sodium**, **Iris Shaders**, **Distant Horizons**, **Lithium**, **FerriteCore**, **Entity Culling**, o **VulkanMod** en modo Vulkan).
- **Selector de Motor Gráfico (OpenGL + Shaders / Vulkan):** Elige entre OpenGL (con shaders y LOD de 200 chunks) o Vulkan (vía VulkanMod en versiones compatibles).
- **Hasta 200 Chunks fluidos (LOD):** Pre-configura *Distant Horizons* a **200 chunks** con perfiles ligeros para PCs sin tarjeta gráfica dedicada (iGPU) y perfiles altos para GPUs dedicadas.
- **Botones Nativos de Minecraft:** Menú integrado directamente en *Opciones de Video* con los mismos botones nativos de Minecraft.
- **Efectos Realistas de Agua (Cliente):**
  - **Chapuzón al lanzarte al agua:** Explosión de partículas y burbujas escaladas según la velocidad de caída.
  - **Partículas al nadar:** Estela y salpicaduras dinámicas al desplazarte en el agua.
- **Shaderpack Propio Integrado (`LuminaShader.zip`):**
  - **Agua realista con corriente y ondas suaves** (sin olas exageradas).
  - **Espuma animada en las orillas ("espumita")** donde el agua choca contra la arena, tierra y bloques de playas y ríos.
  - **Sol y cielo realistas** con dispersión atmosférica, amaneceres/atardeceres cálidos y resplandor solar.
  - **Iluminación Pseudo-RT (Global Illumination ligera)** + ACES Filmic Tone Mapping.
  - **Perfiles configurables en el juego:** `iGPU Turbo (Sin GPU Dedicada)`, `Equilibrado` y `Ultra Pseudo-RT`.

## Instalación Rápida
1. Asegúrate de tener **Java 21 o 25** instalado y de haber iniciado la versión original de Minecraft (ej. `26.4.1`) al menos una vez.
2. Descarga `LuminaOpt-1.0.0-mc26.4.1-installer.jar` desde la pestaña **[Releases](https://github.com/TRYN28/LuminaOpt/releases)**.
3. Haz **doble clic** en el archivo `.jar`.
4. Selecciona tu versión de Minecraft, Mod Loader (`Fabric`, `NeoForge` o `Forge`), Motor Gráfico (`OpenGL` o `Vulkan`) y Perfil de Hardware (`iGPU Turbo` o `Ultra Pseudo-RT`).
5. Haz clic en **Instalar LuminaOpt**, abre tu Minecraft Launcher y juega con el perfil **LuminaOpt**.

## Matriz de Versiones y Mod Loaders
Consulta todas las versiones soportadas y enlaces de descarga por loader en el repositorio hermano:
👉 **[LuminaOpt-Versions](https://github.com/TRYN28/LuminaOpt-Versions)**

## Licencia
MIT License — Copyright (c) 2026 TRYN28.
Los motores descargados automáticamente (Sodium, Iris, Distant Horizons, Lithium, FerriteCore, Entity Culling, VulkanMod) se obtienen directamente desde sus autores oficiales vía Modrinth bajo sus respectivas licencias open-source.
