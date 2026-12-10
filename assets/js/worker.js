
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

                // Honeypot protection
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

                const limit = await env.DB.prepare(`
                    SELECT COUNT(*) AS total
                    FROM review_rate_limits
                    WHERE ip_hash = ?
                    AND created_at > datetime('now', '-1 hour')
                `).bind(ipHash).first();

                if (limit.total >= 3) {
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

            if (url.pathname.startsWith("/api/")) {
                return json({ error: "Not found." }, 404);
            }

            return env.ASSETS.fetch(request);

        } catch (error) {
            console.error("Worker error:", error);

            return json({
                error: "An internal server error occurred."
            }, 500);
        }
    }
};
