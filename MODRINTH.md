DeathChestLite stores a player's dropped items in a protected barrel or chest at their death location. It prints the exact coordinates in chat and removes the container once it is emptied or expires.

## Features

- Places a barrel (or chest) at a safe nearby block on death, handling lava and void deaths by searching upward.
- Places a second adjacent container when drops exceed 27 stacks, and leaves any remaining overflow as normal drops so nothing is lost.
- Protects death chests from other players, hoppers, and explosions for a configurable duration.
- Removes empty containers when closed and cleans up expired containers automatically.
- Saves active death chest data in `chests.yml` so protection and expiration timers survive restarts.

## Commands and Permissions

| Command / Permission | Description | Default |
| --- | --- | --- |
| `/deathchest reload` | Reloads `config.yml` | op |
| `deathchest.use` | Allows creating a death chest on death | true |
| `deathchest.bypass` | Allows opening or breaking other players' protected death chests | op |
| `deathchest.admin` | Allows running `/deathchest reload` | op |

## Configuration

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
