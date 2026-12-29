package com.serverwelcome;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Entry point della mod.
 *
 * <p>Mod solo lato server: {@code dist = Dist.DEDICATED_SERVER} fa sì che la classe
 * non venga caricata sul client. Non registrare payload di rete non-optional né
 * codice client (vedi {@code ARCHITETTURA_TECNICA.md}, sezione "Mod solo server").</p>
 */
@Mod(value = ServerWelcomeMod.MOD_ID, dist = Dist.DEDICATED_SERVER)
public class ServerWelcomeMod {
    public static final String MOD_ID = "serverwelcome";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ServerWelcomeMod(IEventBus modBus, ModContainer container) {
        // Fase 0: solo scheletro.
        // Le funzionalità vengono aggiunte nelle fasi successive (PIANO_E_PIPELINE.md):
        // config/gruppi/permessi, prefisso, dialog di benvenuto, restrizioni interazione.
        LOGGER.info("ServerWelcome caricato (mod server-only, nessuna registrazione client/payload).");
    }
}
