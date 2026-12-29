# Server Welcome — mod NeoForge server-side per ArcLight 1.21.11

Progetto Gradle (ModDevGradle) per la mod `serverwelcome`.
La documentazione di progetto è nella cartella superiore: `../README.md`, `../ARCHITETTURA_TECNICA.md`, `../CONFIGURAZIONE.md`, `../PIANO_E_PIPELINE.md`, `../RISCHI_E_TEST.md`, `../VERIFICHE_TECNICHE.md`.

## Ambiente

- Java 21 (toolchain Gradle)
- Gradle wrapper 9.2.1, ModDevGradle 2.0.152
- Minecraft 1.21.11
- NeoForge 21.11.42 (pin allineato ad ArcLight 1.21.11, branch `GroupOfSoldiers`)
- Parchment 1.21.11 / 2025.12.20

## Comandi

```powershell
.\gradlew.bat build        # compila e crea build/libs/serverwelcome-<version>.jar
.\gradlew.bat runServer    # server di sviluppo NeoForge (richiede run/eula.txt)
```

La mod è solo server-side: non registra nulla lato client e non registra payload di rete non-optional.

## Convenzioni Git

- Branch principale: `main`; per le fasi usare branch `feat/fase-N-...` e unire su `main` a fase verificata.
- Commit in stile Conventional Commits: `feat:`, `fix:`, `docs:`, `test:`, `chore:` (es. `feat(perms): assegnazione gruppo default al join`).

## Stato

Fase 0 completata: scheletro del progetto, entry point `@Mod(value = "serverwelcome", dist = Dist.DEDICATED_SERVER)`, build funzionante.
Le fasi successive sono in `../PIANO_E_PIPELINE.md`.
