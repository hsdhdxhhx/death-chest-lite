package io.github.hsdhdxhhx.deathchest;

import java.util.UUID;

public record DeathChestData(
        String worldName,
        int x,
        int y,
        int z,
        UUID ownerUuid,
        String ownerName,
        long createdAt,
        long protectionUntil,
        long expireAt
) {

    public static String locationKey(String worldName, int x, int y, int z) {
        return worldName + ":" + x + ":" + y + ":" + z;
    }

    public String key() {
        return locationKey(worldName, x, y, z);
    }

    public boolean isOwner(UUID uuid) {
        return ownerUuid.equals(uuid);
    }

    public boolean isProtected(long nowMillis) {
        return protectionUntil > 0L && nowMillis < protectionUntil;
    }

    public long remainingProtectionSeconds(long nowMillis) {
        if (!isProtected(nowMillis)) {
            return 0L;
        }
        return Math.max(1L, (protectionUntil - nowMillis + 999L) / 1000L);
    }

    public boolean isExpired(long nowMillis) {
        return expireAt > 0L && nowMillis >= expireAt;
    }
}
