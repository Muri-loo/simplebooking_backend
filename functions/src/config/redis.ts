import { logger } from "firebase-functions";
import { defineInt, defineSecret, defineString } from "firebase-functions/params";
import { createClient } from "redis";

const redisHost = defineString("REDIS_HOST", { default: "wattle-willowgreen-megavivid-88613.db.redis.io" });
const redisPort = defineInt("REDIS_PORT", { default: 11561 });
const redisUsername = defineString("REDIS_USERNAME", { default: "default" });
const redisPassword = defineSecret("REDIS_PASSWORD");
const redisDatabase = defineInt("REDIS_DATABASE", { default: 0 });
// The configured host is remote, so TLS is required by default: the password
// must never travel in clear text. Opt out only for a local Redis.
const redisSslEnabled = defineString("REDIS_CONNECTION_USES_SSL", { default: "true" });

export const redisSecrets = [redisPassword];

let redisClient: ReturnType<typeof createClient> | undefined;
let redisConnectPromise: Promise<unknown> | undefined;

function getRedisClient(): ReturnType<typeof createClient> {
    if (redisClient) return redisClient;

    const password = redisPassword.value();
    redisClient = createClient({
        username: redisUsername.value(),
        ...(password ? { password } : {}),
        database: redisDatabase.value(),
        socket: {
            host: redisHost.value(),
            port: redisPort.value(),
            ...(redisSslEnabled.value().toLowerCase() === "true" ? { tls: true as const } : {}),
        },
    });
    redisClient.on("error", (error: Error) => {
        logger.error("Redis client error while evicting cache keys.", { error });
    });
    return redisClient;
}

export async function evictRedisKeys(keys: string[]): Promise<void> {
    if (keys.length === 0) return;

    const client = getRedisClient();
    if (!client.isOpen) {
        redisConnectPromise ??= client.connect().finally(() => {
            redisConnectPromise = undefined;
        });
    }
    await redisConnectPromise;

    await client.del(keys);
}
