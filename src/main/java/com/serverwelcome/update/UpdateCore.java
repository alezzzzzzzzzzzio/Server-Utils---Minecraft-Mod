package com.serverwelcome.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Logica condivisa dell'aggiornamento automatico di Server Utils (nessuna dipendenza da
 * classi Minecraft/loader, cosi' e' identica su NeoForge e Fabric e testabile a parte).
 *
 * <p>Flusso di {@link #perform(Request)}: interroga l'API GitHub per l'ultima release,
 * confronta la versione con quella in esecuzione, sceglie l'asset della piattaforma
 * ({@code -neoforge}, {@code -fabric} o {@code -fabric-loader0.19.2}), scarica il jar in
 * {@code config/serverwelcome-update/} verificando dimensione e SHA-256 (digest fornito
 * dall'API), controlla i metadati del jar (mod id, versione, ambiente server e requisito
 * Fabric Loader) e lo installa nella cartella {@code mods/}:
 * <ul>
 *   <li>se il jar corrente non e' bloccato (es. Linux, oppure file non in uso) viene
 *       sostituito subito, rinominandolo con il nome canonico della nuova versione;</li>
 *   <li>se il jar e' bloccato (Windows con la mod in esecuzione) viene scritto un
 *       marcatore e avviato uno script di supporto (PowerShell su Windows, {@code sh} su
 *       Unix) che attende la chiusura del processo del server e sostituisce il jar: basta
 *       quindi riavviare il server per caricare la nuova versione.</li>
 * </ul>
 * Nessun file viene modificato in {@code mods/} finche' il download non e' stato
 * verificato. I file temporanei e i backup ({@code *.jar.old}) vengono ripuliti all'avvio
 * successivo da {@link #cleanupOnStart(Path, Path, String)}.</p>
 */
public final class UpdateCore {
    public static final String DEFAULT_API_URL =
            "https://api.github.com/repos/alezzzzzzzzzzzio/Server-Utils---Minecraft-Mod/releases/latest";
    public static final String MOD_ID = "serverwelcome";
    public static final String STAGING_DIR_NAME = "serverwelcome-update";
    public static final String MARKER_FILE = "pending-update.txt";
    public static final String LAUNCHER_SCRIPT = "launch-update.ps1";
    public static final String HELPER_LOG = "update.log";
    public static final String HELPER_STDIO_LOG = "helper-stdio.log";
    public static final int MAX_JAR_BYTES = 10 * 1024 * 1024;
    public static final int MAX_API_BYTES = 2 * 1024 * 1024;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(90);
    private static final Pattern VERSION_TAG = Pattern.compile("^v?(\\d+)\\.(\\d+)\\.(\\d+)$");
    private static final Pattern VERSION_LOOSE = Pattern.compile("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:[-+].*)?$");
    private static final Pattern NEOFORGE_MOD_ID =
            Pattern.compile("(?m)^\\s*modId\\s*=\\s*\"serverwelcome\"\\s*(?:#.*)?$");
    private static final Pattern NEOFORGE_VERSION =
            Pattern.compile("(?m)^\\s*version\\s*=\\s*\"([^\"]+)\"\\s*(?:#.*)?$");

    private static final String POWERSHELL_HELPER = """
            param(
                [int]$ServerPid,
                [string]$TargetJar,
                [string]$StagedJar,
                [string]$NewTarget,
                [string]$BackupJar,
                [string]$MarkerFile,
                [string]$LogFile
            )
            $ErrorActionPreference = 'Stop'
            function Write-Log([string]$message) {
                try {
                    Add-Content -LiteralPath $LogFile -Value ((Get-Date -Format 'yyyy-MM-dd HH:mm:ss') + ' ' + $message) -Encoding UTF8
                } catch {}
            }
            function Try-Apply {
                if (Test-Path -LiteralPath $BackupJar) { Remove-Item -LiteralPath $BackupJar -Force -ErrorAction SilentlyContinue }
                $movedOld = $false
                if (Test-Path -LiteralPath $TargetJar) {
                    Move-Item -LiteralPath $TargetJar -Destination $BackupJar -Force
                    $movedOld = $true
                }
                if (Test-Path -LiteralPath $NewTarget) { Remove-Item -LiteralPath $NewTarget -Force -ErrorAction SilentlyContinue }
                try {
                    Move-Item -LiteralPath $StagedJar -Destination $NewTarget -Force
                } catch {
                    if ($movedOld -and -not (Test-Path -LiteralPath $TargetJar) -and (Test-Path -LiteralPath $BackupJar)) {
                        try { Move-Item -LiteralPath $BackupJar -Destination $TargetJar -Force } catch {}
                    }
                    throw
                }
                if (Test-Path -LiteralPath $BackupJar) { Remove-Item -LiteralPath $BackupJar -Force -ErrorAction SilentlyContinue }
                try { if (Test-Path -LiteralPath $MarkerFile) { Remove-Item -LiteralPath $MarkerFile -Force -ErrorAction SilentlyContinue } } catch {}
            }
            try {
                Write-Log "In attesa della chiusura del server (PID $ServerPid)..."
                try { Wait-Process -Id $ServerPid -ErrorAction SilentlyContinue } catch {}
                Start-Sleep -Milliseconds 150
                $done = $false
                for ($i = 0; $i -lt 120 -and -not $done; $i++) {
                    try {
                        Try-Apply
                        $done = $true
                        Write-Log "Aggiornamento applicato: $NewTarget (da $StagedJar)"
                    } catch {
                        Write-Log ("Tentativo " + ($i + 1) + " fallito: " + $_.Exception.Message)
                        Start-Sleep -Milliseconds 500
                    }
                }
                if (-not $done) {
                    Write-Log "ERRORE: impossibile applicare l'aggiornamento a $NewTarget; file pronto: $StagedJar"
                }
            } catch {
                Write-Log ("ERRORE: " + $_.Exception.Message)
            }
            """;

    private static final String SHELL_HELPER = """
            #!/bin/sh
            SERVER_PID="$1"
            TARGET_JAR="$2"
            STAGED_JAR="$3"
            NEW_TARGET="$4"
            BACKUP_JAR="$5"
            MARKER_FILE="$6"
            LOG_FILE="$7"
            log() { echo "$(date '+%Y-%m-%d %H:%M:%S') $*" >> "$LOG_FILE" 2>/dev/null; }
            log "In attesa della chiusura del server (PID $SERVER_PID)..."
            while kill -0 "$SERVER_PID" 2>/dev/null; do sleep 1; done
            sleep 0.4
            i=0
            while [ "$i" -lt 60 ]; do
              if [ -f "$STAGED_JAR" ]; then
                rm -f "$BACKUP_JAR" 2>/dev/null
                if [ -f "$TARGET_JAR" ]; then
                  if mv -f "$TARGET_JAR" "$BACKUP_JAR" 2>/dev/null; then
                    rm -f "$NEW_TARGET" 2>/dev/null
                    if mv -f "$STAGED_JAR" "$NEW_TARGET" 2>/dev/null; then
                      rm -f "$BACKUP_JAR" "$MARKER_FILE" 2>/dev/null
                      log "Aggiornamento applicato: $NEW_TARGET"
                      exit 0
                    else
                      mv -f "$BACKUP_JAR" "$TARGET_JAR" 2>/dev/null
                    fi
                  fi
                else
                  rm -f "$NEW_TARGET" 2>/dev/null
                  if mv -f "$STAGED_JAR" "$NEW_TARGET" 2>/dev/null; then
                    rm -f "$BACKUP_JAR" "$MARKER_FILE" 2>/dev/null
                    log "Aggiornamento applicato: $NEW_TARGET"
                    exit 0
                  fi
                fi
              fi
              i=$((i + 1))
              sleep 0.5
            done
            log "ERRORE: impossibile applicare l'aggiornamento a $NEW_TARGET; file pronto: $STAGED_JAR"
            """;

    private UpdateCore() {}

    public enum Status {
        CHECK_AVAILABLE,
        ALREADY_LATEST,
        UPDATED_APPLIED,
        UPDATED_PENDING,
        PENDING_EXISTS,
        DEV_ENV,
        NETWORK_ERROR,
        RATE_LIMIT,
        HTTP_ERROR,
        INVALID_RELEASE,
        ASSET_NOT_FOUND,
        DOWNLOAD_FAILED,
        TOO_LARGE,
        SIZE_MISMATCH,
        DIGEST_MISMATCH,
        INVALID_JAR,
        IO_ERROR,
        HELPER_FAILED
    }

    /**
     * Esito di un controllo/aggiornamento. {@code currentVersion}, {@code latestVersion} e
     * {@code assetName} possono essere {@code null}; {@code detail} contiene il dettaglio
     * tecnico per log e messaggi d'errore.
     */
    public record Result(Status status, String currentVersion, String latestVersion, String assetName,
            String detail) {
        public boolean ok() {
            return status == Status.UPDATED_APPLIED || status == Status.UPDATED_PENDING
                    || status == Status.ALREADY_LATEST || status == Status.CHECK_AVAILABLE;
        }
    }

    /** Parametri dell'aggiornamento forniti dallo strato specifico del loader. */
    public record Request(String apiUrl, Path currentJar, String currentVersion, String platformName,
            String assetSuffix, String loaderVersion, Path configDir, boolean checkOnly,
            Consumer<String> log) {}

    /** Esito della pulizia all'avvio: righe informative e avvisi da loggare. */
    public record CleanupReport(List<String> info, List<String> warnings) {}

    private record Version(int major, int minor, int patch) implements Comparable<Version> {
        static Version tryParse(String raw) {
            if (raw == null) {
                return null;
            }
            Matcher matcher = VERSION_LOOSE.matcher(raw.trim());
            if (!matcher.matches()) {
                return null;
            }
            try {
                return new Version(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                        Integer.parseInt(matcher.group(3)));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        /** Solo versioni pure X.Y.Z (con eventuale 'v' iniziale), usate per i tag di release. */
        static Version parseReleaseTag(String raw) {
            if (raw == null) {
                return null;
            }
            Matcher matcher = VERSION_TAG.matcher(raw.trim());
            if (!matcher.matches()) {
                return null;
            }
            try {
                return new Version(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                        Integer.parseInt(matcher.group(3)));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @Override
        public int compareTo(Version other) {
            int c = Integer.compare(major, other.major);
            if (c != 0) {
                return c;
            }
            c = Integer.compare(minor, other.minor);
            if (c != 0) {
                return c;
            }
            return Integer.compare(patch, other.patch);
        }

        @Override
        public String toString() {
            return major + "." + minor + "." + patch;
        }
    }

    private record Asset(String name, String url, long size, String digest) {}

    // ------------------------------------------------------------------
    // Aggiornamento
    // ------------------------------------------------------------------

    /**
     * Controlla l'ultima release e, se {@code request.checkOnly()} e' falso, scarica,
     * verifica e installa il jar aggiornato. Non lancia eccezioni: ogni errore viene
     * restituito in un {@link Result}.
     */
    public static Result perform(Request request) {
        String currentRaw = request.currentVersion() == null || request.currentVersion().isBlank()
                ? "?" : request.currentVersion().trim();
        Version currentParsed = Version.tryParse(currentRaw);
        Version current = currentParsed == null ? new Version(0, 0, 0) : currentParsed;
        String platformName = request.platformName() == null ? "?" : request.platformName();
        String suffix = request.assetSuffix();
        if (suffix == null || suffix.isBlank()) {
            return new Result(Status.INVALID_RELEASE, currentRaw, null, null,
                    "piattaforma non supportata (" + platformName + ")");
        }
        String apiUrl = request.apiUrl() == null || request.apiUrl().isBlank()
                ? DEFAULT_API_URL : request.apiUrl().trim();
        log(request, "controllo release GitHub per " + platformName + " (versione attuale " + currentRaw + ")");

        // 1. Chiamata all'API GitHub
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        HttpRequest apiRequest;
        HttpResponse<String> apiResponse;
        try {
            apiRequest = HttpRequest.newBuilder(URI.create(apiUrl))
                    .timeout(REQUEST_TIMEOUT)
                    .header("User-Agent", "ServerUtils-Updater/" + currentRaw)
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .GET()
                    .build();
            apiResponse = client.send(apiRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Status.NETWORK_ERROR, currentRaw, null, null, "richiesta interrotta");
        } catch (IOException | IllegalArgumentException e) {
            return new Result(Status.NETWORK_ERROR, currentRaw, null, null, compactMessage(e));
        }
        int apiStatus = apiResponse.statusCode();
        String apiBody = apiResponse.body() == null ? "" : apiResponse.body();
        if (apiStatus == 403 || apiStatus == 429) {
            String remaining = apiResponse.headers().firstValue("X-RateLimit-Remaining").orElse("");
            if ("0".equals(remaining) || apiBody.toLowerCase(Locale.ROOT).contains("rate limit")) {
                return new Result(Status.RATE_LIMIT, currentRaw, null, null, null);
            }
        }
        if (apiStatus != 200) {
            return new Result(Status.HTTP_ERROR, currentRaw, null, null, httpDetail(apiStatus, apiBody));
        }
        if (apiBody.length() > MAX_API_BYTES) {
            return new Result(Status.INVALID_RELEASE, currentRaw, null, null, "risposta API troppo grande");
        }

        // 2. Parsing release
        String tag;
        Version latest;
        List<Asset> assets = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(apiBody).getAsJsonObject();
            tag = stringField(root, "tag_name");
            latest = Version.parseReleaseTag(tag);
            if (latest == null) {
                return new Result(Status.INVALID_RELEASE, currentRaw, null, null,
                        "tag release non valido: '" + tag + "'");
            }
            JsonElement assetsElement = root.get("assets");
            if (assetsElement != null && assetsElement.isJsonArray()) {
                for (JsonElement element : assetsElement.getAsJsonArray()) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject obj = element.getAsJsonObject();
                    String name = stringField(obj, "name");
                    String url = stringField(obj, "browser_download_url");
                    if (name == null || name.isBlank() || url == null || url.isBlank()) {
                        continue;
                    }
                    long size = -1L;
                    if (obj.has("size") && obj.get("size").isJsonPrimitive()) {
                        try {
                            size = obj.get("size").getAsLong();
                        } catch (RuntimeException ignored) {
                            size = -1L;
                        }
                    }
                    String digest = stringField(obj, "digest");
                    assets.add(new Asset(name, url, size, digest));
                }
            }
        } catch (RuntimeException e) {
            return new Result(Status.INVALID_RELEASE, currentRaw, null, null,
                    "JSON release non valido: " + compactMessage(e));
        }
        String latestVersion = latest.toString();

        // 3. Confronto versioni
        if (latest.compareTo(current) <= 0) {
            cleanupIfStale(request.configDir(), current, request);
            return new Result(Status.ALREADY_LATEST, currentRaw, latestVersion, null, null);
        }

        String expectedAsset = "serverutils-" + latestVersion + "-" + suffix + ".jar";
        Asset asset = null;
        for (Asset candidate : assets) {
            if (candidate.name().equals(expectedAsset)) {
                asset = candidate;
                break;
            }
        }
        if (asset == null) {
            String available = assets.isEmpty() ? "nessuno"
                    : String.join(", ", assets.stream().map(Asset::name).toList());
            return new Result(Status.ASSET_NOT_FOUND, currentRaw, latestVersion, expectedAsset, available);
        }
        if (request.checkOnly()) {
            return new Result(Status.CHECK_AVAILABLE, currentRaw, latestVersion, expectedAsset, null);
        }

        // 4. Aggiornamento in sospeso?
        Path updateDir = request.configDir() == null ? null
                : request.configDir().toAbsolutePath().normalize().resolve(STAGING_DIR_NAME);
        if (updateDir == null) {
            return new Result(Status.IO_ERROR, currentRaw, latestVersion, expectedAsset,
                    "cartella di configurazione non disponibile");
        }
        Path marker = updateDir.resolve(MARKER_FILE);
        Map<String, String> pending = readMarker(marker);
        if (!pending.isEmpty()) {
            Version pendingVersion = Version.tryParse(pending.get("version"));
            if (pendingVersion != null && pendingVersion.compareTo(current) <= 0) {
                deleteQuietly(marker);
                deleteMarkerPath(pending.get("staged"));
                deleteMarkerPath(pending.get("backup"));
            } else {
                String pendingAsset = pending.getOrDefault("asset", expectedAsset);
                String pendingLabel = pendingVersion != null ? pendingVersion.toString()
                        : pending.getOrDefault("version", latestVersion);
                return new Result(Status.PENDING_EXISTS, currentRaw, pendingLabel, pendingAsset,
                        pending.get("staged"));
            }
        }

        // 5. Il jar corrente deve esistere (in ambiente di sviluppo la mod e' caricata da classi)
        Path currentJar = request.currentJar();
        if (currentJar == null) {
            return new Result(Status.DEV_ENV, currentRaw, latestVersion, expectedAsset, null);
        }
        currentJar = currentJar.toAbsolutePath().normalize();
        String jarName = currentJar.getFileName() == null ? "" : currentJar.getFileName().toString();
        if (!Files.isRegularFile(currentJar) || !jarName.toLowerCase(Locale.ROOT).endsWith(".jar")) {
            return new Result(Status.DEV_ENV, currentRaw, latestVersion, expectedAsset, null);
        }

        // 6. Download e verifica
        try {
            Files.createDirectories(updateDir);
        } catch (IOException e) {
            return new Result(Status.IO_ERROR, currentRaw, latestVersion, expectedAsset,
                    "creazione cartella aggiornamenti fallita: " + compactMessage(e));
        }
        Path staged = updateDir.resolve(asset.name());
        Path part = updateDir.resolve(asset.name() + ".part");
        Result downloadError = downloadAsset(client, request, asset, part, currentRaw, latestVersion);
        if (downloadError != null) {
            deleteQuietly(part);
            return downloadError;
        }
        String validationError = validateJar(part, latestVersion, suffix, request.loaderVersion());
        if (validationError != null) {
            deleteQuietly(part);
            return new Result(Status.INVALID_JAR, currentRaw, latestVersion, expectedAsset, validationError);
        }
        try {
            Files.move(part, staged, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            deleteQuietly(part);
            return new Result(Status.IO_ERROR, currentRaw, latestVersion, expectedAsset,
                    "salvataggio del file scaricato fallito: " + compactMessage(e));
        }
        log(request, "scaricato e verificato " + asset.name() + " in " + staged);

        // 7. Installazione
        return install(request, currentRaw, latestVersion, asset, staged, currentJar, updateDir, marker);
    }

    private static Result downloadAsset(HttpClient client, Request request, Asset asset, Path part,
            String currentRaw, String latestVersion) {
        HttpRequest downloadRequest;
        HttpResponse<InputStream> response;
        try {
            downloadRequest = HttpRequest.newBuilder(URI.create(asset.url()))
                    .timeout(DOWNLOAD_TIMEOUT)
                    .header("User-Agent", "ServerUtils-Updater/" + currentRaw)
                    .header("Accept", "application/octet-stream")
                    .GET()
                    .build();
            response = client.send(downloadRequest, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Status.DOWNLOAD_FAILED, currentRaw, latestVersion, asset.name(), "download interrotto");
        } catch (IOException | IllegalArgumentException e) {
            return new Result(Status.DOWNLOAD_FAILED, currentRaw, latestVersion, asset.name(),
                    compactMessage(e));
        }
        if (response.statusCode() != 200) {
            try (InputStream ignored = response.body()) {
                // chiude il corpo della risposta di errore
            } catch (IOException ignored) {
                // niente
            }
            return new Result(Status.DOWNLOAD_FAILED, currentRaw, latestVersion, asset.name(),
                    "HTTP " + response.statusCode());
        }
        MessageDigest digest = sha256();
        long total = 0L;
        try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(part,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) >= 0) {
                if (read == 0) {
                    continue;
                }
                total += read;
                if (total > MAX_JAR_BYTES) {
                    return new Result(Status.TOO_LARGE, currentRaw, latestVersion, asset.name(),
                            "massimo " + MAX_JAR_BYTES + " byte");
                }
                out.write(buffer, 0, read);
                if (digest != null) {
                    digest.update(buffer, 0, read);
                }
            }
        } catch (IOException e) {
            return new Result(Status.DOWNLOAD_FAILED, currentRaw, latestVersion, asset.name(),
                    compactMessage(e));
        }
        if (asset.size() > 0 && total != asset.size()) {
            return new Result(Status.SIZE_MISMATCH, currentRaw, latestVersion, asset.name(),
                    "attesa " + asset.size() + " byte, ottenuta " + total + " byte");
        }
        if (digest != null && asset.digest() != null && asset.digest().startsWith("sha256:")) {
            String expected = asset.digest().substring("sha256:".length()).trim().toLowerCase(Locale.ROOT);
            String actual = HexFormat.of().formatHex(digest.digest());
            if (!expected.equals(actual)) {
                return new Result(Status.DIGEST_MISMATCH, currentRaw, latestVersion, asset.name(),
                        "atteso " + expected + ", ottenuto " + actual);
            }
            log(request, "checksum SHA-256 verificato: " + actual);
        } else {
            log(request, "checksum SHA-256 non fornito dalla release: verifico solo dimensione e metadati");
        }
        return null;
    }

    private static Result install(Request request, String currentRaw, String latestVersion,
            Asset asset, Path staged, Path currentJar, Path updateDir, Path marker) {
        Path modsDir = currentJar.getParent();
        if (modsDir == null) {
            return new Result(Status.IO_ERROR, currentRaw, latestVersion, asset.name(),
                    "cartella del jar corrente non valida");
        }
        Path newTarget = modsDir.resolve(asset.name()).normalize();
        if (!modsDir.equals(newTarget.getParent())) {
            return new Result(Status.IO_ERROR, currentRaw, latestVersion, asset.name(),
                    "nome asset non valido: " + asset.name());
        }
        if (!Files.isWritable(modsDir)) {
            return new Result(Status.IO_ERROR, currentRaw, latestVersion, asset.name(),
                    "cartella mods non scrivibile: " + modsDir);
        }
        Path backup = currentJar.resolveSibling(currentJar.getFileName().toString() + ".old");
        Path modsTmp = modsDir.resolve(".serverutils-update-" + latestVersion + ".tmp");
        boolean applied = false;
        IOException directError = null;
        try {
            Files.copy(staged, modsTmp, StandardCopyOption.REPLACE_EXISTING);
            if (newTarget.equals(currentJar)) {
                Files.move(modsTmp, currentJar, StandardCopyOption.REPLACE_EXISTING);
                applied = true;
            } else {
                Files.move(currentJar, backup, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(modsTmp, newTarget, StandardCopyOption.REPLACE_EXISTING);
                    applied = true;
                    try {
                        Files.deleteIfExists(backup);
                    } catch (IOException ignored) {
                        // verra' rimosso all'avvio successivo
                    }
                } catch (IOException e) {
                    try {
                        if (!Files.exists(currentJar) && Files.exists(backup)) {
                            Files.move(backup, currentJar, StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (IOException ignored) {
                        // il fallback con script di supporto provera' comunque a completare
                    }
                    directError = e;
                }
            }
        } catch (IOException e) {
            directError = e;
        }
        if (applied) {
            deleteQuietly(modsTmp);
            deleteQuietly(staged);
            log(request, "jar sostituito: " + newTarget + " (riavvio necessario per caricare la nuova versione)");
            return new Result(Status.UPDATED_APPLIED, currentRaw, latestVersion, asset.name(), null);
        }
        deleteQuietly(modsTmp);
        log(request, "sostituzione diretta non riuscita (" + compactMessage(directError)
                + "): preparo l'applicazione all'arresto del server");

        // Fallback: marcatore + script di supporto che attende la chiusura del processo del server.
        try {
            Files.createDirectories(updateDir);
            Map<String, String> data = new HashMap<>();
            data.put("version", latestVersion);
            data.put("asset", asset.name());
            data.put("from", currentRaw);
            data.put("target", currentJar.toString());
            data.put("newTarget", newTarget.toString());
            data.put("staged", staged.toString());
            data.put("backup", backup.toString());
            writeMarker(marker, data);
        } catch (IOException | RuntimeException e) {
            return new Result(Status.HELPER_FAILED, currentRaw, latestVersion, asset.name(),
                    "scrittura del marcatore fallita: " + compactMessage(e));
        }
        return launchHelper(request, currentRaw, latestVersion, asset, updateDir, marker,
                currentJar, staged, newTarget, backup);
    }

    /**
     * Avvia lo script di supporto che sostituisce il jar all'arresto del server.
     * Su Windows il true helper viene creato fuori dall'albero del processo del server
     * (WMI {@code Win32_Process.Create}, fallback {@code Start-Process}): in questo modo
     * non viene terminato quando si chiude la console o quando il launcher spegne il
     * processo del server e i suoi figli diretti.
     */
    private static Result launchHelper(Request request, String currentRaw, String latestVersion, Asset asset,
            Path updateDir, Path marker, Path currentJar, Path staged, Path newTarget, Path backup) {
        try {
            Files.createDirectories(updateDir);
            boolean windows = isWindows();
            Path script = updateDir.resolve(windows ? "apply-update.ps1" : "apply-update.sh");
            Files.writeString(script, windows ? POWERSHELL_HELPER : SHELL_HELPER, StandardCharsets.UTF_8);
            Path stdioLog = updateDir.resolve(HELPER_STDIO_LOG);
            deleteQuietly(stdioLog);
            long pid = ProcessHandle.current().pid();
            Path helperLog = updateDir.resolve(HELPER_LOG);
            if (windows) {
                Path launcher = updateDir.resolve(LAUNCHER_SCRIPT);
                Files.writeString(launcher, windowsLauncherScript(powershellExecutable(), script, pid,
                        currentJar.toString(), staged.toString(), newTarget.toString(), backup.toString(),
                        marker.toString(), helperLog.toString()), StandardCharsets.UTF_8);
                List<String> command = List.of(powershellExecutable(), "-NoProfile", "-NonInteractive",
                        "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", launcher.toString());
                ProcessBuilder builder = new ProcessBuilder(command);
                builder.redirectErrorStream(true);
                builder.redirectOutput(ProcessBuilder.Redirect.appendTo(stdioLog.toFile()));
                Process process = builder.start();
                boolean exited = process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                if (!exited) {
                    process.destroyForcibly();
                    return new Result(Status.HELPER_FAILED, currentRaw, latestVersion, asset.name(),
                            "launcher PowerShell non terminato (timeout)");
                }
                int code = process.exitValue();
                String output = tailOfFile(stdioLog, 800);
                long helperPid = parseLauncherPid(output);
                if (code != 0 || helperPid <= 0) {
                    return new Result(Status.HELPER_FAILED, currentRaw, latestVersion, asset.name(),
                            "launcher PowerShell fallito (exit " + code + ")"
                                    + (output.isEmpty() ? "" : ": " + output));
                }
                log(request, "script di aggiornamento avviato in modo distaccato (PID " + helperPid + "): il jar "
                        + newTarget.getFileName() + " verra' sostituito all'arresto del server");
                return new Result(Status.UPDATED_PENDING, currentRaw, latestVersion, asset.name(),
                        "PID " + helperPid + ", file pronto: " + staged);
            }
            List<String> command = List.of("/bin/sh", script.toString(), String.valueOf(pid),
                    currentJar.toString(), staged.toString(), newTarget.toString(), backup.toString(),
                    marker.toString(), helperLog.toString());
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(stdioLog.toFile()));
            Process process = builder.start();
            boolean exited = process.waitFor(800, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (exited) {
                int code = process.exitValue();
                String tail = tailOfFile(stdioLog, 400);
                return new Result(Status.HELPER_FAILED, currentRaw, latestVersion, asset.name(),
                        "script terminato subito (exit " + code + ")"
                                + (tail.isEmpty() ? "" : ": " + tail));
            }
            log(request, "script di aggiornamento avviato (PID " + process.pid() + "): il jar "
                    + newTarget.getFileName() + " verra' sostituito all'arresto del server");
            return new Result(Status.UPDATED_PENDING, currentRaw, latestVersion, asset.name(),
                    "PID " + process.pid() + ", file pronto: " + staged);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Status.HELPER_FAILED, currentRaw, latestVersion, asset.name(), "attesa interrotta");
        } catch (IOException | RuntimeException e) {
            return new Result(Status.HELPER_FAILED, currentRaw, latestVersion, asset.name(),
                    compactMessage(e));
        }
    }

    private static String windowsLauncherScript(String powershell, Path script, long serverPid,
            String targetJar, String stagedJar, String newTarget, String backupJar, String markerFile,
            String logFile) {
        String[] values = {
                script.toString(), String.valueOf(serverPid), targetJar, stagedJar,
                newTarget, backupJar, markerFile, logFile
        };
        StringBuilder args = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                args.append(",\n    ");
            }
            args.append(psSingleQuoted(values[i]));
        }
        return "$ErrorActionPreference = 'Stop'\n"
                + "$exe = " + psSingleQuoted(powershell) + "\n"
                + "$arguments = @(\n"
                + "    '-NoProfile',\n"
                + "    '-NonInteractive',\n"
                + "    '-ExecutionPolicy',\n"
                + "    'Bypass',\n"
                + "    '-WindowStyle',\n"
                + "    'Hidden',\n"
                + "    '-File',\n"
                + "    " + args + "\n"
                + ")\n"
                + "$tail = ($arguments[7..($arguments.Count - 1)] | ForEach-Object { '\"' + ($_ -replace '\"', '\\\"') + '\"' }) -join ' '\n"
                + "$cmdLine = '\"' + $exe + '\" -NoProfile -NonInteractive -ExecutionPolicy Bypass -WindowStyle Hidden -File ' + $tail\n"
                + "try {\n"
                + "    $result = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments @{ CommandLine = $cmdLine } -ErrorAction Stop\n"
                + "    if ($null -ne $result -and $result.ReturnValue -eq 0 -and $result.ProcessId -gt 0) {\n"
                + "        Write-Output ('WMI ' + $result.ProcessId)\n"
                + "        exit 0\n"
                + "    }\n"
                + "} catch {}\n"
                + "try {\n"
                + "    $p = Start-Process -FilePath $exe -ArgumentList $arguments -WindowStyle Hidden -PassThru\n"
                + "    Write-Output ('START ' + $p.Id)\n"
                + "    exit 0\n"
                + "} catch {\n"
                + "    Write-Output ('ERROR ' + $_.Exception.Message)\n"
                + "    exit 1\n"
                + "}\n";
    }

    private static String psSingleQuoted(String value) {
        return "'" + (value == null ? "" : value.replace("'", "''")) + "'";
    }

    private static long parseLauncherPid(String output) {
        if (output == null || output.isBlank()) {
            return -1L;
        }
        Matcher matcher = Pattern.compile("(?:WMI|START)\\s+(\\d+)").matcher(output);
        try {
            if (matcher.find()) {
                return Long.parseLong(matcher.group(1));
            }
        } catch (NumberFormatException ignored) {
            // PID non valido
        }
        return -1L;
    }

    // ------------------------------------------------------------------
    // Pulizia all'avvio
    // ------------------------------------------------------------------

    /**
     * All'avvio del server: verifica se l'aggiornamento in sospeso e' stato applicato
     * (versione corrente >= versione pendente), ripulisce marcatore/file pronti/backup e
     * rimuove eventuali backup ( {@code serverutils-*.jar.old} ) e file temporanei rimasti
     * nella cartella {@code mods/}. Non lancia eccezioni.
     */
    public static CleanupReport cleanupOnStart(Path currentJar, Path configDir, String currentVersion) {
        List<String> info = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        try {
            Version current = Version.tryParse(currentVersion == null ? "" : currentVersion);
            Path updateDir = configDir == null ? null
                    : configDir.toAbsolutePath().normalize().resolve(STAGING_DIR_NAME);
            boolean pendingKept = false;
            if (updateDir != null) {
                Path marker = updateDir.resolve(MARKER_FILE);
                Map<String, String> pending = readMarker(marker);
                if (!pending.isEmpty()) {
                    String pendingRaw = pending.get("version");
                    Version pendingVersion = Version.tryParse(pendingRaw == null ? "" : pendingRaw);
                    if (pendingVersion != null && current != null && current.compareTo(pendingVersion) >= 0) {
                        info.add("aggiornamento alla versione " + pendingVersion
                                + " applicato (in esecuzione " + currentVersion + ")");
                        deleteQuietly(marker);
                        deleteMarkerPath(pending.get("staged"));
                        deleteMarkerPath(pending.get("backup"));
                    } else if (pendingVersion == null) {
                        warnings.add("marcatore di aggiornamento non valido rimosso (versione '"
                                + (pendingRaw == null ? "?" : pendingRaw) + "')");
                        deleteQuietly(marker);
                    } else {
                        pendingKept = true;
                        warnings.add("aggiornamento in sospeso alla versione "
                                + pendingRaw + " non applicato (in esecuzione " + currentVersion
                                + "); il file pronto resta in " + pending.get("staged")
                                + " e verra' ritentato all'arresto del server");
                    }
                }
                if (!pendingKept && Files.isDirectory(updateDir)) {
                    try (DirectoryStream<Path> stream = Files.newDirectoryStream(updateDir)) {
                        for (Path path : stream) {
                            String name = path.getFileName() == null ? "" : path.getFileName().toString();
                            boolean staleJar = (name.startsWith("serverutils-") && name.endsWith(".jar"))
                                    || name.endsWith(".jar.part");
                            boolean staleScript = name.equals("apply-update.ps1")
                                    || name.equals("apply-update.sh") || name.equals(LAUNCHER_SCRIPT);
                            if ((staleJar || staleScript) && Files.isRegularFile(path)) {
                                try {
                                    Files.deleteIfExists(path);
                                    info.add("rimosso file aggiornamento residuo " + name);
                                } catch (IOException ignored) {
                                    // niente
                                }
                            }
                        }
                    } catch (IOException ignored) {
                        // niente
                    }
                }
            }
            if (currentJar != null) {
                Path modsDir = currentJar.toAbsolutePath().normalize().getParent();
                if (modsDir != null && Files.isDirectory(modsDir)) {
                    try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDir)) {
                        for (Path path : stream) {
                            String name = path.getFileName() == null ? "" : path.getFileName().toString();
                            boolean backup = name.startsWith("serverutils-") && name.endsWith(".jar.old");
                            boolean tmp = name.startsWith(".serverutils-update-") && name.endsWith(".tmp");
                            if ((backup || tmp) && Files.isRegularFile(path)) {
                                try {
                                    Files.deleteIfExists(path);
                                    info.add((backup ? "rimosso backup " : "rimosso file temporaneo ") + name);
                                } catch (IOException ignored) {
                                    // niente
                                }
                            }
                        }
                    } catch (IOException ignored) {
                        // niente
                    }
                }
            }
        } catch (RuntimeException e) {
            warnings.add("pulizia all'avvio fallita: " + compactMessage(e));
        }
        return new CleanupReport(List.copyOf(info), List.copyOf(warnings));
    }

    /**
     * All'avvio di una versione precedente a un aggiornamento rimasto in sospeso: riavvia
     * lo script di supporto (distaccato su Windows) cosi' il jar pronto viene sostituito
     * al prossimo arresto del server. Restituisce {@code null} se non c'e' nulla da
     * riprendere; non lancia eccezioni.
     */
    public static Result resumePending(Path currentJar, Path configDir, String currentVersion,
            Consumer<String> log) {
        try {
            if (configDir == null) {
                return null;
            }
            Path updateDir = configDir.toAbsolutePath().normalize().resolve(STAGING_DIR_NAME);
            Path marker = updateDir.resolve(MARKER_FILE);
            Map<String, String> pending = readMarker(marker);
            if (pending.isEmpty()) {
                return null;
            }
            Version current = Version.tryParse(currentVersion == null ? "" : currentVersion);
            Version pendingVersion = Version.tryParse(pending.get("version") == null ? "" : pending.get("version"));
            if (pendingVersion == null || current == null || pendingVersion.compareTo(current) <= 0) {
                return null;
            }
            String rawStaged = pending.get("staged");
            String rawNewTarget = pending.get("newTarget");
            if (rawStaged == null || rawStaged.isBlank() || rawNewTarget == null || rawNewTarget.isBlank()) {
                deleteQuietly(marker);
                return new Result(Status.IO_ERROR, currentVersion, pendingVersion.toString(),
                        pending.get("asset"), "marcatore di aggiornamento incompleto, rimosso");
            }
            Path target = currentJar != null ? currentJar.toAbsolutePath().normalize() : null;
            if (target == null && pending.get("target") != null && !pending.get("target").isBlank()) {
                target = Path.of(pending.get("target")).toAbsolutePath().normalize();
            }
            if (target == null || !Files.isRegularFile(target)) {
                return new Result(Status.IO_ERROR, currentVersion, pendingVersion.toString(),
                        pending.get("asset"), "jar corrente non trovato per l'aggiornamento in sospeso");
            }
            Path staged = Path.of(rawStaged).toAbsolutePath().normalize();
            if (!Files.isRegularFile(staged)) {
                deleteQuietly(marker);
                return new Result(Status.IO_ERROR, currentVersion, pendingVersion.toString(),
                        pending.get("asset"), "file pronto mancante: " + staged);
            }
            Path newTarget = Path.of(rawNewTarget).toAbsolutePath().normalize();
            Path backup = pending.get("backup") == null || pending.get("backup").isBlank()
                    ? target.resolveSibling(target.getFileName().toString() + ".old")
                    : Path.of(pending.get("backup")).toAbsolutePath().normalize();
            String assetName = pending.get("asset") == null || pending.get("asset").isBlank()
                    ? newTarget.getFileName().toString() : pending.get("asset");
            Asset asset = new Asset(assetName, "", -1L, null);
            Request request = new Request(null, target, currentVersion, "?", null, null, configDir, false, log);
            return launchHelper(request, currentVersion, pendingVersion.toString(), asset, updateDir,
                    marker, target, staged, newTarget, backup);
        } catch (RuntimeException e) {
            return new Result(Status.IO_ERROR, currentVersion, null, null,
                    "ripresa aggiornamento in sospeso fallita: " + compactMessage(e));
        }
    }

    private static void cleanupIfStale(Path configDir, Version current, Request request) {
        if (configDir == null) {
            return;
        }
        Path updateDir = configDir.toAbsolutePath().normalize().resolve(STAGING_DIR_NAME);
        Path marker = updateDir.resolve(MARKER_FILE);
        Map<String, String> pending = readMarker(marker);
        if (pending.isEmpty()) {
            return;
        }
        Version pendingVersion = Version.tryParse(pending.get("version"));
        if (pendingVersion != null && pendingVersion.compareTo(current) <= 0) {
            deleteQuietly(marker);
            deleteMarkerPath(pending.get("staged"));
            deleteMarkerPath(pending.get("backup"));
            log(request, "rimosso un aggiornamento in sospeso gia' applicato ("
                    + pendingVersion + ")");
        }
    }

    // ------------------------------------------------------------------
    // Verifica del jar scaricato
    // ------------------------------------------------------------------

    /**
     * Controlla che il file sia uno zip valido con i metadati della piattaforma attesa:
     * {@code fabric.mod.json} (Fabric: id, versione, environment server e requisito
     * fabricloader soddisfatto dal Loader in esecuzione) oppure {@code
     * META-INF/neoforge.mods.toml} (NeoForge: modId serverwelcome e versione). Restituisce
     * {@code null} se valido, altrimenti il motivo.
     */
    public static String validateJar(Path jar, String expectedVersion, String assetSuffix, String loaderVersion) {
        if (jar == null || !Files.isRegularFile(jar)) {
            return "file non trovato";
        }
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            if (assetSuffix != null && assetSuffix.startsWith("fabric")) {
                return validateFabricJar(zip, expectedVersion, loaderVersion);
            }
            return validateNeoForgeJar(zip, expectedVersion);
        } catch (IOException e) {
            return "jar non leggibile: " + compactMessage(e);
        }
    }

    private static String validateNeoForgeJar(ZipFile zip, String expectedVersion) throws IOException {
        ZipEntry entry = zip.getEntry("META-INF/neoforge.mods.toml");
        if (entry == null) {
            return "manca META-INF/neoforge.mods.toml";
        }
        String toml;
        try (InputStream in = zip.getInputStream(entry)) {
            toml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (!NEOFORGE_MOD_ID.matcher(toml).find()) {
            return "modId serverwelcome mancante in neoforge.mods.toml";
        }
        Matcher matcher = NEOFORGE_VERSION.matcher(toml);
        if (!matcher.find()) {
            return "versione mancante in neoforge.mods.toml";
        }
        String found = matcher.group(1);
        if (!expectedVersion.equals(found)) {
            return "versione '" + found + "' in neoforge.mods.toml (attesa " + expectedVersion + ")";
        }
        return null;
    }

    private static String validateFabricJar(ZipFile zip, String expectedVersion, String loaderVersion)
            throws IOException {
        ZipEntry entry = zip.getEntry("fabric.mod.json");
        if (entry == null) {
            return "manca fabric.mod.json";
        }
        String json;
        try (InputStream in = zip.getInputStream(entry)) {
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        JsonObject root;
        try {
            root = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            return "fabric.mod.json non valido";
        }
        String id = stringField(root, "id");
        if (!MOD_ID.equals(id)) {
            return "id mod '" + id + "' in fabric.mod.json (atteso " + MOD_ID + ")";
        }
        String version = stringField(root, "version");
        if (!expectedVersion.equals(version)) {
            return "versione '" + version + "' in fabric.mod.json (attesa " + expectedVersion + ")";
        }
        String environment = stringField(root, "environment");
        if (!"server".equals(environment)) {
            return "environment '" + environment + "' in fabric.mod.json (atteso server)";
        }
        String requiredLoader = null;
        if (root.has("depends") && root.get("depends").isJsonObject()) {
            requiredLoader = stringField(root.getAsJsonObject("depends"), "fabricloader");
        }
        if (requiredLoader == null || requiredLoader.isBlank()) {
            return "dipendenza fabricloader mancante in fabric.mod.json";
        }
        Version minimum = parseLoaderConstraint(requiredLoader);
        if (minimum == null) {
            return "vincolo fabricloader non riconosciuto: '" + requiredLoader + "'";
        }
        Version running = Version.tryParse(loaderVersion);
        if (running == null) {
            return "versione Fabric Loader non rilevata ('" + loaderVersion + "')";
        }
        if (running.compareTo(minimum) < 0) {
            return "richiede Fabric Loader >= " + minimum + " (in esecuzione " + loaderVersion + ")";
        }
        return null;
    }

    private static Version parseLoaderConstraint(String constraint) {
        String value = constraint.trim();
        if (value.startsWith(">=")) {
            return Version.tryParse(value.substring(2).trim());
        }
        return Version.tryParse(value);
    }

    // ------------------------------------------------------------------
    // Utility
    // ------------------------------------------------------------------

    /** {@code true} se la versione del Loader e' strettamente minore di major.minor.patch. */
    public static boolean isVersionOlderThan(String rawVersion, int major, int minor, int patch) {
        Version parsed = Version.tryParse(rawVersion);
        if (parsed == null) {
            return false;
        }
        return parsed.compareTo(new Version(major, minor, patch)) < 0;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static String powershellExecutable() {
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot != null && !systemRoot.isBlank()) {
            Path candidate = Path.of(systemRoot, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
            if (Files.isRegularFile(candidate)) {
                return candidate.toString();
            }
        }
        return "powershell.exe";
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }

    private static void writeMarker(Path marker, Map<String, String> data) throws IOException {
        if (marker.getParent() != null) {
            Files.createDirectories(marker.getParent());
        }
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : data.entrySet()) {
            String value = entry.getValue() == null ? "" : entry.getValue().replace("\r", " ").replace("\n", " ");
            builder.append(entry.getKey()).append('=').append(value).append('\n');
        }
        Files.writeString(marker, builder.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }

    private static Map<String, String> readMarker(Path marker) {
        Map<String, String> result = new HashMap<>();
        if (marker == null || !Files.isRegularFile(marker)) {
            return result;
        }
        try {
            for (String line : Files.readAllLines(marker, StandardCharsets.UTF_8)) {
                int index = line.indexOf('=');
                if (index > 0) {
                    result.put(line.substring(0, index).trim(), line.substring(index + 1).trim());
                }
            }
        } catch (IOException ignored) {
            // marcatore illeggibile: come assente
        }
        return result;
    }

    private static void deleteMarkerPath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return;
        }
        try {
            deleteQuietly(Path.of(rawPath));
        } catch (RuntimeException ignored) {
            // percorso non valido
        }
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException | RuntimeException ignored) {
            // niente
        }
    }

    private static String stringField(JsonObject object, String name) {
        if (object == null || !object.has(name)) {
            return null;
        }
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        try {
            return element.getAsString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String httpDetail(int status, String body) {
        String text = body == null ? "" : body.replaceAll("\\s+", " ").trim();
        if (text.length() > 160) {
            text = text.substring(0, 160) + "...";
        }
        return "HTTP " + status + (text.isEmpty() ? "" : " - " + text);
    }

    private static String compactMessage(Throwable error) {
        if (error == null) {
            return "errore sconosciuto";
        }
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            message = error.getClass().getSimpleName();
        }
        return message.replace('\r', ' ').replace('\n', ' ').replaceAll(" {2,}", " ").trim();
    }

    private static String tailOfFile(Path file, int maxChars) {
        if (file == null || !Files.isRegularFile(file)) {
            return "";
        }
        try {
            byte[] bytes = Files.readAllBytes(file);
            int start = Math.max(0, bytes.length - maxChars);
            String text = new String(bytes, start, bytes.length - start, StandardCharsets.UTF_8);
            return text.replaceAll("\\s+", " ").trim();
        } catch (IOException e) {
            return "";
        }
    }

    private static void log(Request request, String message) {
        Consumer<String> logger = request.log();
        if (logger == null) {
            return;
        }
        try {
            logger.accept(message);
        } catch (RuntimeException ignored) {
            // il log non deve mai interrompere l'aggiornamento
        }
    }
}
