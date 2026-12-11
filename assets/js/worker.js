
const json = (data, status = 200) =>
    new Response(JSON.stringify(data), {
        status,
        headers: {
            "Content-Type": "application/json",
            "Cache-Control": "no-store",
            "X-Content-Type-Options": "nosniff"
        }
    });

// Separate response helper for public AI information endpoints.
const aiJson = (data, status = 200) =>
    new Response(JSON.stringify(data, null, 2), {
        status,
        headers: {
            "Content-Type": "application/json; charset=utf-8",
            "Cache-Control": "public, max-age=300, s-maxage=300",
            "X-Content-Type-Options": "nosniff"
        }
    });

async function hashIP(ip) {
    const bytes = new TextEncoder().encode(ip);
    const hash = await crypto.subtle.digest("SHA-256", bytes);

    return [...new Uint8Array(hash)]
        .map(byte => byte.toString(16).padStart(2, "0"))
        .join("");
}

function isAdminAuthorized(request, env) {
    const key = env.ADMIN_API_KEY;

    if (typeof key !== "string" || !key) {
        return false;
    }

    const authorization = request.headers.get("Authorization") || "";
    return authorization === `Bearer ${key}`;
}

async function verifyTurnstile(token, request, env) {
    if (!env.TURNSTILE_SECRET) {
        console.error("TURNSTILE_SECRET is not configured.");
        return { valid: false, status: 503 };
    }

    if (typeof token !== "string" || !token || token.length > 2048) {
        return { valid: false, status: 400 };
    }

    const formData = new FormData();
    formData.append("secret", env.TURNSTILE_SECRET);
    formData.append("response", token);

    const ip = request.headers.get("CF-Connecting-IP");

    if (ip) {
        formData.append("remoteip", ip);
    }

    try {
        const response = await fetch(
            "https://challenges.cloudflare.com/turnstile/v0/siteverify",
            {
                method: "POST",
                body: formData
            }
        );

        if (!response.ok) {
            console.error(
                "Turnstile verification request failed:",
                response.status
            );

            return { valid: false, status: 503 };
        }

        const result = await response.json();

        const valid =
            result.success === true &&
            result.action === "review" &&
            result.hostname === "siddys-simple-plugin.siddy.workers.dev";

        if (!valid) {
            console.warn("Turnstile verification rejected:", {
                success: result.success,
                action: result.action,
                hostname: result.hostname,
                errorCodes: result["error-codes"]
            });
        }

        return {
            valid,
            status: valid ? 200 : 403
        };
    } catch (error) {
        console.error("Turnstile verification error:", error);
        return { valid: false, status: 503 };
    }
}

export default {
    async fetch(request, env) {
        try {
            const url = new URL(request.url);

            // ==========================================
            // REVIEWS: GET
            // ==========================================

            if (
                url.pathname === "/api/reviews" &&
                request.method === "GET"
            ) {
                const requestedLimit = Number(
                    url.searchParams.get("limit") || 5
                );

                const requestedOffset = Number(
                    url.searchParams.get("offset") || 0
                );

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

                const reviewRows = reviews.results || [];
                const total = Number(stats?.total || 0);

                return json({
                    reviews: reviewRows,
                    total,
                    average: stats?.average ?? null,
                    offset,
                    limit,
                    hasMore: offset + reviewRows.length < total
                });
            }

            // ==========================================
            // REVIEWS: POST
            // ==========================================

            if (
                url.pathname === "/api/reviews" &&
                request.method === "POST"
            ) {
                if (request.headers.get("Origin") !== url.origin) {
                    return json({
                        error: "Invalid request origin."
                    }, 403);
                }

                let data;

                try {
                    data = await request.json();
                } catch {
                    return json({
                        error: "Invalid request."
                    }, 400);
                }

                if (
                    !data ||
                    typeof data !== "object" ||
                    Array.isArray(data)
                ) {
                    return json({
                        error: "Invalid payload."
                    }, 400);
                }

                // Honeypot field.
                if (data.website) {
                    return json({ success: true });
                }

                const turnstile = await verifyTurnstile(
                    data.turnstileToken ||
                    data["cf-turnstile-response"],
                    request,
                    env
                );

                if (!turnstile.valid) {
                    return json({
                        error: turnstile.status === 503
                            ? "Verification service unavailable. Please try again."
                            : "Verification failed. Please try again."
                    }, turnstile.status);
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

                if (
                    !Number.isInteger(rating) ||
                    rating < 1 ||
                    rating > 5
                ) {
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

            if (
                url.pathname === "/api/telemetry" &&
                request.method === "POST"
            ) {
                let data;
                let body;

                try {
                    body = await request.text();

                    const bodySize = new TextEncoder().encode(body).length;

                    if (bodySize > 8192) {
                        return json({
                            error: "Payload too large."
                        }, 413);
                    }

                    data = JSON.parse(body);
                } catch (error) {
                    console.warn("[Telemetry] Invalid request:", {
                        error: String(error),
                        bodyLength: body?.length ?? 0,
                        contentType: request.headers.get("Content-Type")
                    });

                    return json({
                        error: "Invalid request."
                    }, 400);
                }

                if (
                    !data ||
                    typeof data !== "object" ||
                    Array.isArray(data)
                ) {
                    console.warn("[Telemetry] Invalid payload structure.");

                    return json({
                        error: "Invalid payload."
                    }, 400);
                }

                const installId = String(
                    data.install_id || ""
                ).trim();

                const eventType = String(
                    data.event_type || ""
                ).trim().toUpperCase();

                const validInstallId =
                    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
                        .test(installId);

                if (
                    !validInstallId ||
                    !["INSTALL", "ERROR"].includes(eventType)
                ) {
                    console.warn("[Telemetry] Invalid identity or event:", {
                        validInstallId,
                        receivedEventType: eventType
                    });

                    return json({
                        error: "Invalid telemetry payload.",
                        details: {
                            valid_install_id: validInstallId,
                            received_event_type: eventType
                        }
                    }, 400);
                }

                const pluginVersion = String(
                    data.plugin_version || ""
                ).slice(0, 32);

                const minecraftVersion = String(
                    data.minecraft_version || ""
                ).slice(0, 32);

                const javaVersion = String(
                    data.java_version || ""
                ).slice(0, 32);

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

                const exceptionType = String(
                    data.exception_type || ""
                ).slice(0, 128);

                if (!exceptionType) {
                    console.warn(
                        "[Telemetry] ERROR event missing exception_type."
                    );

                    return json({
                        error: "Missing exception_type."
                    }, 400);
                }

                if (!Array.isArray(data.stack_frames)) {
                    console.warn(
                        "[Telemetry] ERROR event has invalid stack_frames."
                    );

                    return json({
                        error: "stack_frames must be an array."
                    }, 400);
                }

                // Only accept stack frames belonging to SSMP.
                
const frames = data.stack_frames
    .filter(frame => {
        if (typeof frame !== "string") {
            return false;
        }

        const normalized = frame.trim().replace(/^at\s+/, "");

        return /^org\.siddharth\.ssmp\.[\w.$]+\(/.test(normalized);
    })
    .slice(0, 12);


                if (frames.length === 0) {
                    console.warn("[Telemetry] No valid SSMP stack frames:", {
                        receivedFrameCount: data.stack_frames.length,
                        acceptedFrameCount: frames.length
                    });

                    return json({
                        error: "No valid SSMP stack frames found.",
                        received_frames: data.stack_frames.length,
                        expected_prefix: "org.siddharth.ssmp."
                    }, 400);
                }

                const installation = await env.TELEMETRY_DB.prepare(`
                    SELECT install_id
                    FROM INSTALLS
                    WHERE install_id = ?
                `).bind(installId).first();

                if (!installation) {
                    return json({
                        error: "Unknown installation."
                    }, 404);
                }

                const recentErrors = await env.TELEMETRY_DB.prepare(`
                    SELECT COUNT(*) AS total
                    FROM ERRORS
                    WHERE install_id = ?
                    AND occurred_at > datetime('now', '-10 minutes')
                `).bind(installId).first();

                if (Number(recentErrors?.total || 0) >= 20) {
                    return json({
                        error: "Telemetry rate limit exceeded."
                    }, 429);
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
            // ADMIN API: READ INSTALLS
            // ==========================================

            if (
                url.pathname === "/api/admin/installs" &&
                request.method === "GET"
            ) {
                if (!isAdminAuthorized(request, env)) {
                    return json({
                        error: "Unauthorized."
                    }, 401);
                }

                const result = await env.TELEMETRY_DB.prepare(`
                    SELECT *
                    FROM INSTALLS
                    ORDER BY first_seen DESC
                `).all();

                return json({
                    rows: result.results
                });
            }

            // ==========================================
            // ADMIN API: READ ERRORS
            // ==========================================

            if (
                url.pathname === "/api/admin/errors" &&
                request.method === "GET"
            ) {
                if (!isAdminAuthorized(request, env)) {
                    return json({
                        error: "Unauthorized."
                    }, 401);
                }

                const result = await env.TELEMETRY_DB.prepare(`
                    SELECT *
                    FROM ERRORS
                    ORDER BY occurred_at DESC
                `).all();

                return json({
                    rows: result.results
                });
            }

            // ==========================================
            // ADMIN API: READ REVIEWS
            // ==========================================

            if (
                url.pathname === "/api/admin/reviews" &&
                request.method === "GET"
            ) {
                if (!isAdminAuthorized(request, env)) {
                    return json({
                        error: "Unauthorized."
                    }, 401);
                }

                const result = await env.DB.prepare(`
                    SELECT *
                    FROM reviews
                    ORDER BY created_at DESC
                `).all();

                return json({
                    rows: result.results
                });
            }

            // ==========================================
            // ADMIN API: UPDATE EXISTING REVIEWS
            // ==========================================

            if (
                url.pathname === "/api/admin/reviews" &&
                request.method === "PATCH"
            ) {
                if (!isAdminAuthorized(request, env)) {
                    return json({
                        error: "Unauthorized."
                    }, 401);
                }

                let data;

                try {
                    data = await request.json();
                } catch {
                    return json({
                        error: "Invalid request."
                    }, 400);
                }

                if (
                    !data ||
                    typeof data !== "object" ||
                    Array.isArray(data) ||
                    !Number.isSafeInteger(Number(data.id)) ||
                    Number(data.id) <= 0
                ) {
                    return json({
                        error: "Invalid review ID."
                    }, 400);
                }

                const allowedFields = [
                    "name",
                    "approved",
                    "created_at"
                ];

                const suppliedFields = Object.keys(data)
                    .filter(key => key !== "id");

                if (
                    suppliedFields.length === 0 ||
                    suppliedFields.some(
                        key => !allowedFields.includes(key)
                    )
                ) {
                    return json({
                        error: "Only name, approved and created_at can be updated."
                    }, 400);
                }

                const updates = [];
                const values = [];

                if (Object.hasOwn(data, "name")) {
                    if (
                        typeof data.name !== "string" ||
                        data.name.trim().length < 2 ||
                        data.name.trim().length > 32
                    ) {
                        return json({
                            error: "Invalid name."
                        }, 400);
                    }

                    updates.push("name = ?");
                    values.push(data.name.trim());
                }

                if (Object.hasOwn(data, "approved")) {
                    const approved = Number(data.approved);

                    if (![0, 1].includes(approved)) {
                        return json({
                            error: "approved must be 0 or 1."
                        }, 400);
                    }

                    updates.push("approved = ?");
                    values.push(approved);
                }

                if (Object.hasOwn(data, "created_at")) {
                    if (
                        typeof data.created_at !== "string" ||
                        data.created_at.length > 64 ||
                        !Number.isFinite(Date.parse(data.created_at))
                    ) {
                        return json({
                            error: "Invalid created_at value."
                        }, 400);
                    }

                    updates.push("created_at = ?");
                    values.push(data.created_at);
                }

                values.push(Number(data.id));

                const result = await env.DB.prepare(`
                    UPDATE reviews
                    SET ${updates.join(", ")}
                    WHERE id = ?
                `).bind(...values).run();

                if (Number(result.meta?.changes || 0) === 0) {
                    return json({
                        error: "Review not found or unchanged."
                    }, 404);
                }

                const updated = await env.DB.prepare(`
                    SELECT *
                    FROM reviews
                    WHERE id = ?
                `).bind(Number(data.id)).first();

                return json({
                    success: true,
                    review: updated
                });
            }

            // ==========================================
            // AI API: PROJECT INFORMATION
            // ==========================================

            if (url.pathname.startsWith("/api/ai/")) {
                if (request.method !== "GET") {
                    return aiJson({
                        error: "Method not allowed.",
                        allowed: ["GET"]
                    }, 405);
                }

                // ------------------------------------------
                // PROJECT INFORMATION
                // ------------------------------------------

                if (url.pathname === "/api/ai/info") {
                    return aiJson({
                        name: "Siddy's Simple Plugin",
                        abbreviation: "SSMP",

                        description:
                            "A beginner-friendly, quick and powerful way to set up a big SMP. SSMP combines multiple server features into one configurable Minecraft plugin. Siddy's Simple Plugin (SSMP) is an open-source Minecraft server plugin developed by Siddharth C. It combines multiple server management, gameplay, customization and utility features into one configurable plugin. Whilst adding new and cool features, it also aims on making a better environment for both the users and developers, having an easy-to-understand language, and multiple implementations so that other plugins can communicate with it. All in one, totally free and the best choice currently present.",

                        category: "Minecraft Server Plugin",
                        developer: "Siddharth C",
                        license: "MIT",

                        features: [
                            "Economy",
                            "Shop GUI + Dialog API based Shop",
                            "Auction house GUI",
                            "TPA, RTP and Nickname features",
                            "Quick actions button for USERS to configure their settings from",
                            "Control panel (online)",
                            "A custom API that allows developer to implement their plugin alongside siddy's simple plugin",
                            "Modular design",
                            "Automatic bug fixing",
                            "Contract system and GUI",
                            "Bounties and piled-up bounties + GUI",
                            "Level system that supports economy commands",
                            "Animated scoreboard",
                            "Animated tablist",
                            "In built placeholders and PAPI support (PlaceholderAPI)",
                            "DialogAPI based sleek and cool Interface",
                            "Compass based menu (9th hotbar slot)",
                            "Main menu",
                            "Chat moderation, chat pings and chat delivery to third party available",
                            "Automatic error detection, fixing and recovery",
                            "Update checker",
                            "Warps and homes",
                            "Kits system",
                            "Chat formatting system",
                            "Permissions system with inbuilt ranks system",
                            "Management and moderation through control pane",
                            "Utilities for developers and beginners",
                            "Support and integrations",
                            "Fully customizable",
                            "Presence of a Quick start guide along with support documents for each feature / command the plugin adds.",
                            "Vault and PlaceholderAPI support"
                        ],

                        integrations: [
                            "Vault",
                            "PlaceholderAPI"
                        ],

                        repository:
                            "https://github.com/SiddharthC0/siddys-simple-plugin",

                        documentation:
                            "https://siddharthc0.github.io/siddys-simple-plugin/",

                        website:
                            "https://siddys-simple-plugin.siddy.workers.dev",

                        downloads: {
                            modrinth:
                                "https://modrinth.com/plugin/siddys-simple-plugin",

                            spigot:
                                "https://www.spigotmc.org/resources/140401/",

                            hangar:
                                "https://hangar.papermc.io/SiddharthC0/SiddysSimplePlugin"
                        },

                        api: {
                            info: "/api/ai/info",
                            releases: "/api/ai/releases",
                            docs: "/api/ai/docs",
                            reviews: "/api/ai/reviews"
                        }
                    });
                }

                // ------------------------------------------
                // RELEASE INFORMATION
                // ------------------------------------------

                if (url.pathname === "/api/ai/releases") {
                    const response = await fetch(
                        "https://api.github.com/repos/SiddharthC0/siddys-simple-plugin/releases?per_page=10",
                        {
                            headers: {
                                "Accept": "application/vnd.github+json",
                                "User-Agent": "SSMP-AI-Information-API"
                            }
                        }
                    );

                    if (!response.ok) {
                        console.error(
                            "GitHub releases request failed:",
                            response.status
                        );

                        return aiJson({
                            error: "Release information is temporarily unavailable."
                        }, 503);
                    }

                    const releases = await response.json();

                    return aiJson({
                        source: "GitHub Releases",
                        repository:
                            "https://github.com/SiddharthC0/siddys-simple-plugin",

                        count: releases.length,

                        releases: releases
                            .filter(release => !release.draft)
                            .map(release => ({
                                name: release.name,
                                version: release.tag_name,

                                description:
                                    String(release.body || "").slice(0, 6000),

                                published_at: release.published_at,
                                prerelease: release.prerelease,
                                url: release.html_url
                            }))
                    });
                }

                // ------------------------------------------
                // DOCUMENTATION INDEX
                // ------------------------------------------

                if (url.pathname === "/api/ai/docs") {
                    return aiJson({
                        title: "SSMP Documentation",

                        base_url:
                            "https://siddharthc0.github.io/siddys-simple-plugin/",

                        resources: [
                            {
                                name: "Documentation",
                                url:
                                    "https://siddharthc0.github.io/siddys-simple-plugin/"
                            },
                            {
                                name: "GitHub Repository",
                                url:
                                    "https://github.com/SiddharthC0/siddys-simple-plugin"
                            },
                            {
                                name: "GitHub README",
                                url:
                                    "https://github.com/SiddharthC0/siddys-simple-plugin/blob/main/README.md"
                            },
                            {
                                name: "Modrinth",
                                url:
                                    "https://modrinth.com/plugin/siddys-simple-plugin"
                            },
                            {
                                name: "SpigotMC",
                                url:
                                    "https://www.spigotmc.org/resources/140401/"
                            }
                        ]
                    });
                }

                // ------------------------------------------
                // APPROVED PUBLIC REVIEWS
                // ------------------------------------------

                if (url.pathname === "/api/ai/reviews") {
                    const result = await env.DB.prepare(`
                        SELECT name, rating, comment, created_at
                        FROM reviews
                        WHERE approved = 1
                        ORDER BY created_at DESC
                        LIMIT 20
                    `).all();

                    const stats = await env.DB.prepare(`
                        SELECT
                            COUNT(*) AS total,
                            ROUND(AVG(rating), 1) AS average
                        FROM reviews
                        WHERE approved = 1
                    `).first();

                    return aiJson({
                        total: Number(stats?.total || 0),
                        average: stats?.average ?? null,
                        reviews: result.results || []
                    });
                }

                return aiJson({
                    error: "Not found."
                }, 404);
            }

            // ==========================================
            // API FALLBACK
            // ==========================================

            if (url.pathname.startsWith("/api/")) {
                return json({
                    error: "Not found."
                }, 404);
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
