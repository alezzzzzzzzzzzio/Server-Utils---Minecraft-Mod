# Download — Server Utils

Versione **0.12.0** (release candidata) per Minecraft 1.21.11 e NeoForge 21.11.42.
Mod ID interno `serverwelcome`, artefatto `serverutils-0.12.0.jar`.

> La mod è **solo lato server**: il JAR va messo in `mods/` sul server dedicato, non sul client.

## Piattaforme

- **Modrinth** — [Cerca Server Utils su Modrinth](https://modrinth.com/mods?q=Server+Utils)
- **CurseForge** — [Cerca Server Utils su CurseForge](https://www.curseforge.com/minecraft/mc-mods?search=Server+Utils)

I link puntano alla ricerca sulle piattaforme finché il progetto non è pubblicato con una pagina dedicata; a quel punto vanno sostituiti con l'URL diretto.

## Compilazione dal sorgente

```powershell
cd server-welcome-mod
.\gradlew.bat build
# artefatto: build/libs/serverutils-0.12.0.jar
```

Richiede Java 21 JDK. Gradle wrapper 9.2.1 e ModDevGradle 2.0.152 sono inclusi nel progetto.

## Dopo il download

1. Copiare `serverutils-0.12.0.jar` in `mods/` sul server NeoForge.
2. Avviare il server: i file TOML vengono generati in `run/config/`.
3. Verificare con `/utils info` e `/utils help`.

## Note di versione 0.12.0

- `SoundService`: suoni vanilla per teletrasporti, negozio, kit, case, warp, TPA e moduli.
- Sezione `[sounds]` con `enabled` e `volume` (0..2), hot reload.
- Log di debug dei suoni con `integration.debug=true`.
