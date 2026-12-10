
const json = (data, status = 200) =>
    new Response(JSON.stringify(data), {
        status,
        headers: {
            "Content-Type": "application/json",
            "Cache-Control": "no-store"
        }
    });

async function hashIP(ip) {
    const bytes = new TextEncoder().encode(ip);
    const hash = await crypto.subtle.digest("SHA-256", bytes);

    return [...new Uint8Array(hash)]
        .map(byte => byte.toString(16).padStart(2, "0"))
        .join("");
}

export default {
    async fetch(request, env) {
        try {
            const url = new URL(request.url);

            // ==========================================
            // REVIEWS: GET
            // ==========================================

            if (url.pathname === "/api/reviews" && request.method === "GET") {
                const requestedLimit = Number(url.searchParams.get("limit") || 5);
                const requestedOffset = Number(url.searchParams.get("offset") || 0);

                const limit = Number.isInteger(requestedLimit)
                    ? Math.max(1, Math.min(requestedLimit, 20))
                    : 5;

                const offset = Number.isSafeInteger(requestedOffset)
                    ? Math.max(0, requestedOffset)
                    : 0;

                const [reviews, stats] = await Promise.all([
                    env.DB.prepare(`
                        SELECT name, rating, comment, created_at
                        FROM reviews
                        WHERE approved = 1
                        ORDER BY created_at DESC
                        LIMIT ? OFFSET ?
                    `).bind(limit, offset).all(),

                    env.DB.prepare(`
                        SELECT
                            COUNT(*) AS total,
                            ROUND(AVG(rating), 1) AS average
                        FROM reviews
                        WHERE approved = 1
                    `).first()
                ]);

                const total = Number(stats.total || 0);

                return json({
                    reviews: reviews.results,
                    total,
                    average: stats.average,
                    offset,
                    limit,
                    hasMore: offset + reviews.results.length < total
                });
            }

            // ==========================================
            // REVIEWS: POST
            // ==========================================

            if (url.pathname === "/api/reviews" && request.method === "POST") {
                if (request.headers.get("Origin") !== url.origin) {
                    return json({ error: "Invalid request origin." }, 403);
                }

                let data;

                try {
                    data = await request.json();
                } catch {
                    return json({ error: "Invalid request." }, 400);
                }

                if (data.website) {
                    return json({ success: true });
                }

                const name = String(data.name || "").trim();
                const comment = String(data.comment || "").trim();
                const rating = Number(data.rating);

                if (name.length < 2 || name.length > 32) {
                    return json({
                        error: "Name must be 2–32 characters."
                    }, 400);
                }

                if (comment.length < 10 || comment.length > 1000) {
                    return json({
                        error: "Review must be 10–1000 characters."
                    }, 400);
                }

                if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
                    return json({
                        error: "Invalid rating."
                    }, 400);
                }

                const ip = request.headers.get("CF-Connecting-IP") || "unknown";
                const ipHash = await hashIP(ip);

                const rateLimit = await env.DB.prepare(`
                    SELECT COUNT(*) AS total
                    FROM review_rate_limits
                    WHERE ip_hash = ?
                    AND created_at > datetime('now', '-1 hour')
                `).bind(ipHash).first();

                if (Number(rateLimit?.total || 0) >= 3) {
                    return json({
                        error: "Please try again later."
                    }, 429);
                }

                await env.DB.prepare(`
                    INSERT INTO review_rate_limits (ip_hash)
                    VALUES (?)
                `).bind(ipHash).run();

                await env.DB.prepare(`
                    INSERT INTO reviews (name, rating, comment)
                    VALUES (?, ?, ?)
                `).bind(name, rating, comment).run();

                return json({
                    success: true,
                    message: "Review submitted for moderation."
                }, 201);
            }

            // ==========================================
            // TELEMETRY
            // ==========================================

            if (url.pathname === "/api/telemetry" && request.method === "POST") {
                let data;

                try {
                    const body = await request.text();

                    if (new TextEncoder().encode(body).length > 8192) {
                        return json({ error: "Payload too large." }, 413);
                    }

                    data = JSON.parse(body);
                } catch {
                    return json({ error: "Invalid request." }, 400);
                }

                if (!data || typeof data !== "object" || Array.isArray(data)) {
                    return json({ error: "Invalid payload." }, 400);
                }

                const installId = String(data.install_id || "");
                const eventType = String(data.event_type || "");

                if (
                    !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(installId) ||
                    !["INSTALL", "ERROR"].includes(eventType)
                ) {
                    return json({ error: "Invalid telemetry payload." }, 400);
                }

                const pluginVersion = String(data.plugin_version || "").slice(0, 32);
                const minecraftVersion = String(data.minecraft_version || "").slice(0, 32);
                const javaVersion = String(data.java_version || "").slice(0, 32);

                // ------------------------------------------
                // INSTALL EVENT
                // ------------------------------------------

                if (eventType === "INSTALL") {
                    await env.TELEMETRY_DB.prepare(`
                        INSERT INTO INSTALLS (
                            install_id,
                            plugin_version,
                            minecraft_version,
                            java_version,
                            first_seen,
                            last_seen
                        )
                        VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        ON CONFLICT(install_id) DO UPDATE SET
                            plugin_version = excluded.plugin_version,
                            minecraft_version = excluded.minecraft_version,
                            java_version = excluded.java_version,
                            last_seen = CURRENT_TIMESTAMP
                    `).bind(
                        installId,
                        pluginVersion,
                        minecraftVersion,
                        javaVersion
                    ).run();

                    return json({
                        success: true,
                        event: "INSTALL"
                    });
                }

                // ------------------------------------------
                // ERROR EVENT
                // ------------------------------------------

                const exceptionType = String(data.exception_type || "").slice(0, 128);

                const frames = Array.isArray(data.stack_frames)
                    ? data.stack_frames
                        .filter(frame =>
                            typeof frame === "string" &&
                            frame.startsWith("org.siddharth.ssmp.")
                        )
                        .slice(0, 12)
                    : [];

                if (!exceptionType || frames.length === 0) {
                    return json({ error: "Invalid error payload." }, 400);
                }

                const installation = await env.TELEMETRY_DB.prepare(`
                    SELECT install_id
                    FROM INSTALLS
                    WHERE install_id = ?
                `).bind(installId).first();

                if (!installation) {
                    return json({ error: "Unknown installation." }, 404);
                }

                const recentErrors = await env.TELEMETRY_DB.prepare(`
                    SELECT COUNT(*) AS total
                    FROM ERRORS
                    WHERE install_id = ?
                    AND occurred_at > datetime('now', '-10 minutes')
                `).bind(installId).first();

                if (Number(recentErrors?.total || 0) >= 20) {
                    return json({ error: "Telemetry rate limit exceeded." }, 429);
                }

                await env.TELEMETRY_DB.prepare(`
                    INSERT INTO ERRORS (
                        install_id,
                        exception_type,
                        stack_frames,
                        plugin_version,
                        minecraft_version,
                        java_version
                    )
                    VALUES (?, ?, ?, ?, ?, ?)
                `).bind(
                    installId,
                    exceptionType,
                    JSON.stringify(frames),
                    pluginVersion,
                    minecraftVersion,
                    javaVersion
                ).run();

                return json({
                    success: true,
                    event: "ERROR"
                }, 201);
            }

            // ==========================================
            // API FALLBACK
            // ==========================================

            if (url.pathname.startsWith("/api/")) {
                return json({ error: "Not found." }, 404);
            }

            // ==========================================
            // STATIC ASSETS
            // ==========================================

            return env.ASSETS.fetch(request);

        } catch (error) {
            console.error("Worker error:", error);

            return json({
                error: "An internal server error occurred."
            }, 500);
        }
    }
};
