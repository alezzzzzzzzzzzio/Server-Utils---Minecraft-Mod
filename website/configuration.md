# Configurazione — Server Utils

I file TOML vengono generati al primo avvio in `run/config/` e si applicano con `/utils reload` (o hot reload FML per `serverwelcome-common.toml`).

## serverwelcome-common.toml

### [welcome]

| Chiave | Default | Descrizione |
|--------|---------|-------------|
| `enabled` | `true` | Attiva il dialog al join |
| `serverName` | `"Server ArcLight"` | Valore del placeholder `{server}` |
| `title` | `"Benvenuto su {server}!"` | Titolo del dialog |
| `body` | `"Ciao {player}, buona avventura!"` | Corpo del dialog |
| `button` | `"Continua"` | Testo del pulsante |
| `titleEnglish` | `"Welcome to {server}!"` | Titolo EN (vuoto = usa `title`) |
| `bodyEnglish` | `"Hi {player}, have a great adventure!"` | Corpo EN |
| `buttonEnglish` | `"Continue"` | Pulsante EN |
| `delayTicks` | `20` | Attesa dopo il join (0–72000; 20 = 1 s) |
| `firstJoinOnly` | `true` | Solo al primo ingresso (flag `serverwelcome:welcomed`) |
| `fallbackToChat` | `true` | Invia i testi in chat se il dialog fallisce |

### [prefix]

| Chiave | Default | Descrizione |
|--------|---------|-------------|
| `enabled` | `true` | Attiva il prefisso |
| `mode` | `"scoreboard"` | `scoreboard` o `events` |
| `format` | `"§6[{rank}] §f"` | Formato con `{rank}` e `{player}` |
| `applyToTabList` | `true` | Solo `events`: prefisso in tab list |
| `applyToDisplayName` | `true` | Solo `events`: prefisso nel display name |
| `applyToChat` | `false` | Solo `events`: decora il corpo del messaggio (non combinare con `applyToDisplayName`) |
| `customOverridesEnabled` | `true` | Abilita `/utils prefix set|clear` |
| `addonFormat` | `"§b[{addon}] §f"` | Etichette dei gruppi secondari |

### [perms]

| Chiave | Default | Descrizione |
|--------|---------|-------------|
| `enabled` | `true` | Assegnazione gruppo al join |
| `defaultGroup` | `"member"` | Deve esistere come gruppo primario in `serverwelcome-groups.toml` |
| `firstJoinOnly` | `true` | Assegna solo se manca `serverwelcome:initialized` |

### [interaction]

| Chiave | Default | Descrizione |
|--------|---------|-------------|
| `enabled` | `true` | Attiva il blocco interazioni |
| `survivalOnly` | `true` | Blocca solo in survival |
| `blockAdventure` | `false` | Include anche adventure |
| `blockedBlocks` | `["minecraft:barrel", "#minecraft:beds"]` | ID, tag o wildcard (`*_bed`) |
| `blockedEntities` | `["minecraft:item_frame", "minecraft:glow_item_frame"]` | Entità bloccate |
| `preventBreakingBlockedBlocks` | `false` | Impedisce anche di rompere i blocchi bloccati |
| `preventAttackingBlockedEntities` | `false` | Impedisce anche di colpire le entità bloccate |
| `message` | `"Non puoi interagire con questo."` | Messaggio IT |
| `messageEnglish` | `"You can't interact with this."` | Messaggio EN |
| `actionBar` | `true` | Messaggio in action bar; `false` = chat |

### [economy]

| Chiave | Default | Descrizione |
|--------|---------|-------------|
| `enabled` | `true` | Con `false` non si guadagna; il saldo resta visibile |
| `currencySymbol` | `"$"` | Simbolo valuta |
| `startingBalance` | `0.0` | Saldo iniziale (0–1e9) |
| `playtimeRewardIntervalSeconds` | `300` | Intervallo in secondi (0–86400; 0 = disattivata) |
| `playtimeRewardAmount` | `10.0` | Accredito per intervallo |
| `mobKillReward` | `2.0` | Ricompensa kill mob |
| `playerKillReward` | `25.0` | Ricompensa kill player |
| `notifyEarnings` | `true` | Notifica privata di guadagno |

### [teleportation]

Ogni sezione ha `enabled = true` oltre allo stato in `serverwelcome-modules.toml`.

| Chiave | Default |
|--------|---------|
| `enabled` | `true` |
| `homes.enabled`, `defaultAvailable` | `true`, `true` |
| `homes.initialHomes`, `maxHomes` | `1`, `5` |
| `homes.unlockCost`, `slotUpgradeCost`, `slotUpgradeCostStep` | `100.0`, `50.0`, `25.0` |
| `homes.teleportDelaySeconds`, `teleportCooldownSeconds` | `3`, `5` |
| `homes.cancelOnMove`, `cancelOnDamage`, `cancelOnLogout`, `crossDimension` | `true` |
| `warps.enabled`, `defaultAvailable` | `true`, `true` |
| `warps.teleportDelaySeconds`, `teleportCooldownSeconds` | `3`, `5` |
| `warps.cancelOnMove`, `cancelOnDamage`, `cancelOnLogout` | `true` |
| `tpa.enabled`, `defaultAvailable` | `true`, `true` |
| `tpa.unlockCost`, `baseCooldownSeconds` | `100.0`, `30` |
| `tpa.cooldownUpgradeCost`, `cooldownUpgradeCostStep`, `cooldownUpgradeStepSeconds` | `75.0`, `50.0`, `10` |
| `tpa.maxCooldownUpgrades`, `minCooldownSeconds` | `3`, `5` |
| `tpa.teleportDelaySeconds`, `requestExpireSeconds` | `3`, `60` |
| `tpa.cancelOnMove`, `cancelOnDamage`, `cancelOnLogout` | `true` |

### [sounds] e [integration]

| Chiave | Default | Descrizione |
|--------|---------|-------------|
| `sounds.enabled` | `true` | Suoni vanilla della mod |
| `sounds.volume` | `1.0` | Moltiplicatore 0..2 |
| `integration.debug` | `false` | Log dettagliato decisioni e suoni |

## serverwelcome-groups.toml

```toml
[[perms.groups]]
id = "member"
displayName = "Membro"
type = "primary"
permissions = []

[[perms.groups]]
id = "vip"
displayName = "VIP"
type = "secondary"
permissions = ["serverwelcome.bypass.interaction"]

[[perms.groups]]
id = "admin"
displayName = "Admin"
type = "primary"
permissions = ["serverwelcome.admin"]
```

## serverwelcome-modules.toml

```toml
[modules]
welcome = true
prefix = true
perms = true
interaction = true
economy = true
kits = true
teleportation = true
homes = true
warps = true
tpa = true
```

## serverwelcome-kits.toml

```toml
[[kits]]
id = "starter"
displayName = "Kit Starter"
type = "free"   # free | permanent | single
price = 0.0
items = [
    "{count:1,id:\"minecraft:item_frame\"}",
    "{count:6,id:\"minecraft:porkchop\"}",
]
```

## serverwelcome-warps.toml

```toml
[[warps]]
name = "spawn"
world = "minecraft:overworld"
x = 100.0
y = 64.0
z = 0.0
yaw = 0.0
pitch = 0.0
price = 0.0
```
