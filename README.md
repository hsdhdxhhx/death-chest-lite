# DeathChestLite

DeathChestLite stores a player's dropped items in a protected barrel or chest at their death location. It sends the exact coordinates to the player and cleans up the container once emptied or expired.

## Features

- Places a barrel (or chest) at a safe nearby block on death, searching upward if the player died in lava or the void.
- Places a second adjacent container if drops exceed 27 stacks, and drops any remaining overflow on the ground so items are not lost.
- Protects containers from other players, hoppers, and explosions for a configurable duration.
- Automatically removes empty containers when closed and removes expired containers after a configurable timeout.
- Persists active death chests in `chests.yml` across server restarts.

## Commands and Permissions

| Command / Permission | Description | Default |
| --- | --- | --- |
| `/deathchest reload` | Reloads `config.yml` | op |
| `deathchest.use` | Allows a death chest to be created on death | true |
| `deathchest.bypass` | Allows opening or breaking other players' protected death chests | op |
| `deathchest.admin` | Allows running `/deathchest reload` | op |

## Configuration

Default `config.yml`:

```yaml
# Container block type: BARREL or CHEST
container-type: BARREL

# Seconds other players are prevented from opening or breaking the chest (0 to disable)
protection-seconds: 300

# Seconds before the chest expires and is removed (0 to disable automatic expiration)
expire-seconds: 1800

# Whether to drop remaining items on the ground when a chest expires
drop-items-on-expire: true

# Maximum search radius when finding a safe block near the death location
search-radius: 5

# Worlds where death chests will not be created
disabled-worlds: []
```

## Requirements

- Paper or Purpur 1.21+
- Java 21+

## Support

If this plugin is useful to your server, you can donate via Bitcoin:
`bc1qs80pt6h38dfefuq058tmclzxmm9fmlzqqzmyqy`
