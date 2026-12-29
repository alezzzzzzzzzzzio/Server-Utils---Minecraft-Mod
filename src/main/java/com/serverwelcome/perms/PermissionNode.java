package com.serverwelcome.perms;

/**
 * Nodo permesso della mod (versione Fabric): stesso nome/descrizione dei
 * {@code PermissionNode} NeoForge, senza registrazione presso un PermissionAPI.
 *
 * <p>I nodi del modulo Player Management usano il namespace {@code serverutils}, i nodi
 * storici {@code serverwelcome}. I controlli passano da {@link PermissionManager}
 * (gruppo interno → OP level 2 → LuckPerms/fabric-permissions-api).</p>
 */
public final class PermissionNode<T> {
    private final String nodeName;
    private final String description;

    public PermissionNode(String nodeName, String description) {
        this.nodeName = nodeName;
        this.description = description;
    }

    public String getNodeName() {
        return nodeName;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return nodeName;
    }
}
