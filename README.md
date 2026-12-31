# LuminaOpt 2.0 — Motor de Optimización y Shaders 100% Propio (Standalone)

**LuminaOpt 2.0** es un mod de optimización de cliente e instalador universal de doble clic estilo OptiFine programado **100% desde cero** para **Minecraft Java Edition `26.4.1`** — **cero mods de terceros**, cero descargas de Modrinth y cero dependencias externas (ni siquiera requiere Fabric API).

## Subsistemas Propios Programados Desde Cero
- **LuminaCore (`LuminaFastMath`)**: Tabla precalculada de 65,536 entradas para `sin`/`cos` inyectada directamente en `Mth` vía Mixin.
- **LuminaCull (`LuminaOcclusionEngine` + `ParticleCullMixin`)**: Motor propio de **Occlusion Culling 3D (DDA voxel ray-marcher)** que omite el renderizado de entidades y bloques-entidad (cofres, carteles, estandartes) ocultos detrás de paredes sólidas, además de recorte inteligente de partículas no esenciales en iGPU.
- **LuminaChunks (`LuminaLodManager`)**: Caché compacta de terreno LOD de hasta **200 chunks** (singleplayer y servidores multijugador) con consumo mínimo de memoria.
- **LuminaShaderEngine (`LuminaGL` + `LuminaShader.zip`)**: Motor propio de shaders GLSL sobre OpenGL 3.3 Core + sondeo de soporte Vulkan (`GLFWVulkan`), con menú nativo de **Shaders...** dentro de *Opciones de Video* y shaderpack integrado:
  - Agua realista con ondas suaves, corriente y **espuma animada en las orillas** (arena/tierra).
  - Sol y cielo realistas con bloom solar.
  - Iluminación Pseudo-RT (Global Illumination ligera) y ACES Filmic Tone Mapping.
  - Perfiles configurables in-game: `Sin GPU Dedicada (iGPU 144 FPS)`, `Equilibrado` y `Ultra Pseudo-RT`.
- **LuminaWaterFX (`WaterEffectsHandler`)**: Efectos 100% cliente de **chapuzón al saltar al agua** y **partículas dinámicas al nadar** (funciona en todos los servidores multijugador y Realms).
- **Instalador `.jar` de doble clic estilo OptiFine**: Detecta `.minecraft`, verifica que la versión original esté instalada, crea el perfil `LuminaOpt-26.4.1` **manteniendo Minecraft Realms intacto** e instala únicamente `luminaopt-2.0.0+26.4.1.jar` + `LuminaShader.zip`.

## Instalación Rápida
1. Descarga [`LuminaOpt-2.0.0-mc26.4.1-installer.jar`](https://github.com/TRYN28/LuminaOpt/releases/download/v2.0.0/LuminaOpt-2.0.0-mc26.4.1-installer.jar) desde **[Releases](https://github.com/TRYN28/LuminaOpt/releases)**.
2. Asegúrate de haber iniciado Minecraft `26.4.1` original al menos una vez.
3. Haz **doble clic** en el `.jar`, elige tu perfil de hardware y pulsa **Instalar LuminaOpt**.
4. Abre el Minecraft Launcher oficial y selecciona el perfil **LuminaOpt 26.4.1**.

## Catálogo de Versiones y Loaders
👉 **[TRYN28/LuminaOpt-Versions](https://github.com/TRYN28/LuminaOpt-Versions)**
