package com.serverwelcome.customheads;

import java.util.List;

/**
 * Catalogo predefinito delle Custom Heads (0.26.1): 28 teste con texture e nomi
 * abbinati, divise nelle 5 categorie predefinite.
 *
 * <p>Le texture sono valori Base64 della proprieta' {@code textures} del profilo Mojang
 * (skin ospitate su {@code textures.minecraft.net}): ogni testa e' un normale
 * {@code minecraft:player_head} costruito lato server, nessun asset lato client.
 * I nomi usano i colori legacy ({@code &}). Il catalogo viene scritto in
 * {@code serverwelcome-customheads.toml} alla prima creazione del file; gli admin
 * possono poi rinominare, cambiare texture, spostare o rimuovere le teste.</p>
 */
public final class CustomHeadsDefaults {
    private CustomHeadsDefaults() {}

    /** Teste predefinite (id, nome visualizzato, categoria, proprieta' textures Base64). */
    public static List<CustomHead> heads() {
        return List.of(
            head("lantern", "&6Lanterna", "decorations",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYWQ4ZDFlNWFjYzNmM2NjMzUyNjY4NTMzNDJlYTQ2NGMyZGZkOWYxNjE2MjM3ZjBlZGI4MGE0MTRjNWQ4M2U2In19fQ=="),
            head("flower_pot", "&aVaso di fiori", "decorations",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjNmZmZjODk1NWIwZTgzMDI4OThmN2YwMTVkODQ5ZjBhMDFkYmJiMDQyNzQxNzUwNmZiODllYWQ1NGQ0NWY2In19fQ=="),
            head("campfire", "&cFalò", "decorations",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODI1MzBmMzAxZDFhNDA2NDcyNjEzY2UzNTgwNzgwYTUzYmFmZGI2MWM4NzE0ZGQzNWRmYTU0NDQwYmFhMjE2YiJ9fX0="),
            head("candle", "&fCandela", "decorations",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWM2MzU3NmJlYzRhOWQ3YjJlNzE4NDM1YzA5ZDU5MWQxZmZhMTIxMDcxMWI0YjJkMzQ3YTRmMWQzZGEzZiJ9fX0="),
            head("lamp", "&eLampada", "decorations",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDg4ZTBlODEyZDRmZDk2YmQxOTQ1ZWMxYWNjNWFiNGRiMjAwOGI3MjBlZmNjYTlkMDdkZWVhYmEyN2M4ZGQ5ZiJ9fX0="),
            head("chest", "&6Baule", "objects",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjk4YmM2M2YwNWY2Mzc4YmYyOWVmMTBlM2Q4MmFjYjNjZWI3M2E3MjBiZjgwZjMwYmM1NzZkMGFkOGM0MGNmYiJ9fX0="),
            head("barrel", "&6Botte", "objects",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjgyN2FhNWNhMDM5Mzk5ZTBmNmM1MjYxODZlYjFhYzAwM2Y2YzE5MWFiYWI1N2JlMjhkMWZkODUwMDI2MzIxNSJ9fX0="),
            head("book", "&bLibro", "objects",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjg4ZmVkNmU1YTUyNmRlYTMxNTZiZDJiNDY5YWExMjVjZWMyZjY1YTk3ZTYyYmUxYTE2YTIyNjMxOTRiNWZjMCJ9fX0="),
            head("clock", "&eOrologio", "objects",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjMyYzYxNzE1MzJhMmE4N2YwZWViMjhlZGQwMTA4MzNmMzNmMGFlNjg0MWE1MjRlMWI1MjAwYTM1ZDM4NTA1MCJ9fX0="),
            head("key", "&6Chiave", "objects",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTdhOTc3MmY3ODMxMmIxNDE1NmE0ZThiNjZhNTQ4YjE3MjViYTY5MWI4YjdhMDY2OGFmNjE2MWMyYjgzOGU5YiJ9fX0="),
            head("cat", "&6Gatto", "animals",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODhlYjJiNTJhZGNmOGJmZTg0NjE5MWU3NDk0MGJlMDk4ZmU1Nzk5ZWUwM2Q5NGVlZmI3MDU2NjIwYzk5NzVhMiJ9fX0="),
            head("dog", "&6Cane", "animals",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjZkMzI5Yjg2MWNhMDFjMTMxNTk1ZDIyNmE5OGRjMzMyNDcwYjMyNTI4N2E2MWJkMTJlOTJjOGUwYjhlYzBiIn19fQ=="),
            head("panda", "&fPanda", "animals",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDE4OGM5ODBhYWNmYTk0Y2YzMzA4ODUxMmIxYjk1MTdiYTgyNmIxNTRkNGNhZmMyNjJhZmY2OTc3YmU4YSJ9fX0="),
            head("bee", "&eApe", "animals",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTlkYzNmMDBlY2FiMjI0OWJiNmExNmM4YzUxMTVjZWI5ZjIzMjA1YTBkNTVjYzBlOWJhYmQyNTYyZjc5NTljNCJ9fX0="),
            head("penguin", "&bPinguino", "animals",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvN2RiMGNiNzVhYjlkMzNlNjZjOWI0ODY3ZDI2MjAzMjZjYTU3OGYzMGZhYzRiZWQwOWRiZDU4ZWIzMTBmZjdjZCJ9fX0="),
            head("apple", "&cMela", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjM0NDczOGQ1MDJlMTc3NDYxMTQ1MjY2N2QzODBlOTQ2ODIwMmIxZjc3Yjk2YzdjNGFlZmFjNjViZGMwODJlNCJ9fX0="),
            head("cake", "&fTorta", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTUxMzg1NTJmZTM2OThmYzYyNjAyODEyMzM1NGZjNDNmYWNlZTUzYzM5MjcxZjc4MTI5M2UzZjI3YyJ9fX0="),
            head("donut", "&dCiambella", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTZkMWQyYjA2ODA5MmMwMTIxZWU1NzE1MWU5M2ZiYzBiMGMxZTcyY2U0M2VkMjA1MTNlZjI5MDgwNTAyZjFhZCJ9fX0="),
            head("ice_cream", "&eGelato", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTI4NGRhY2FkYzI3NmUwMGQ4M2EzMDVkODA5NmZiYzJmYjRiYWEzNTE1NjE2MzE3YmFiZDdhYTRhNjZkYTFiMCJ9fX0="),
            head("carrot", "&6Carota", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWIwNmE5MDhhNWQ4YTIwNzllNzZlZTU4MjhhOGI1ZWYwZDM4NWJkMWVmY2FiMDQ1Y2NiZWU5ZjM0MzU4N2E4YSJ9fX0="),
            head("watermelon", "&cAnguria", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDY4MjQxMWRiNTRiMTExZjZhOTAzNTgyZTllMzU5YTVkZWJlMmM5NTk0MjZmOTYyZjUzZjQ1ZDY3OGI1NzkxNyJ9fX0="),
            head("pizza", "&6Pizza", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNWVmYzM4NTgxZWM1YjJkOGNlM2U2YTBkZTIzNDM3MzgxMGQ2YzU5YjYxNzA5YmQwMjc0OTM2YzAwMzA3OTc4NCJ9fX0="),
            head("cookie", "&6Biscotto", "food",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTU4OTY0NGM0OGFlMjA2YWYzNDA5N2M2MjA0MjU3NjNlZWM4N2U1ZGI1OGI1YTY2M2Y5OTljMTQ3NWE5YjQifX19"),
            head("star", "&eStella", "symbols",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTE2OWU4NWE4YTRmY2E1YzU5NWE5ZDI5M2Y1ZGRmMTA2OGRjNmRiOTlmMDcwMGRkNGQ1YjY3Mzg2NTUwMWE2NyJ9fX0="),
            head("heart", "&cCuore", "symbols",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzZmZGQ0YjEzZDU0ZjZjOTFkZDVmYTc2NWVjOTNkZDk0NThiMTlmOGFhMzRlZWI1YzgwZjQ1NWIxMTlmMjc4In19fQ=="),
            head("diamond", "&bDiamante", "symbols",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODAyYzc0OTM1M2VkMmQwZDQ2YzE3NTZmYTc2MmZlOGFhMjNhZjJjMjE4MGM3MjFjNWJjYTJiOWZlYmQ3ZjczNSJ9fX0="),
            head("crown", "&6Corona", "symbols",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzI4NDczOGQ0MDE4ZDk0MjhkNGRjODM4ZTIwNjY4MWUzZWUyMzY1NDUzNWI4ZmY0YzI5MzI2MmRmMzI3NGExMSJ9fX0="),
            head("smiley", "&eFaccina felice", "symbols",
                    "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjE0YWZkMjRkZmMwZDJiYTdkNjQ1NmYzOTZlNDhhYzAxNTViNTUzYjlhMzY2YTBjNGUyMTdlNjJlZmZmN2Y1OSJ9fX0=")
        );
    }

    private static CustomHead head(String id, String name, String category, String texture) {
        String normalized = HeadTextures.normalize(texture);
        return new CustomHead(id, name, category, normalized != null ? normalized : texture);
    }
}
