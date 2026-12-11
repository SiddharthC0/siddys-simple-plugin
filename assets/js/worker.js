// ==========================================
// RESPONSE HELPERS
// ==========================================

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
            "Cache-Control": status === 200
                ? "public, max-age=300, s-maxage=300"
                : "no-store",
            "Access-Control-Allow-Origin": "*",
            "X-Content-Type-Options": "nosniff"
        }
    });

// ==========================================
// CONSTANTS
// ==========================================

const HOSTNAME = "siddys-simple-plugin.siddy.workers.dev";
const SSMP_PACKAGE = "org.siddharth.ssmp.";
const MAX_FRAMES = 12;
const MAX_FRAME_LENGTH = 512;

// Finds an SSMP frame anywhere in a StackTraceElement.toString() value.
// Handles Java 9+ prefixes ("Plugin.jar//", "app//", "module@1.0/"),
// "at " prefixes, Paper's "~[...]" suffixes, lambdas ($), <init> and <clinit>.
const SSMP_FRAME_REGEX =
    /org\.siddharth\.ssmp\.[\w.$<>]+(?:\([^)]*\))?/;

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

// ==========================================
// UTILITIES
// ==========================================

async function hashIP(ip) {
    const bytes = new TextEncoder().encode(ip);
    const hash = await crypto.subtle.digest("SHA-256", bytes);

    return [...new Uint8Array(hash)]
        .map(byte => byte.toString(16).padStart(2, "0"))
        .join("");
}

// Constant-time comparison to avoid leaking the admin key through timing.
function safeEqual(a, b) {
    const encoder = new TextEncoder();
    const left = encoder.encode(a);
    const right = encoder.encode(b);

    if (left.byteLength !== right.byteLength) {
        return false;
    }

    if (crypto.subtle.timingSafeEqual) {
        return crypto.subtle.timingSafeEqual(left, right);
    }

    let diff = 0;

    for (let i = 0; i < left.length; i++) {
        diff |= left[i] ^ right[i];
    }

    return diff === 0;
}

function isAdminAuthorized(request, env) {
    const key = env.ADMIN_API_KEY;

    if (typeof key !== "string" || !key) {
        return false;
    }

    const authorization = request.headers.get("Authorization") || "";
    return safeEqual(authorization, `Bearer ${key}`);
}

function parsePaging(url, defaultLimit, maxLimit) {
    const requestedLimit = Number(url.searchParams.get("limit") || defaultLimit);
    const requestedOffset = Number(url.searchParams.get("offset") || 0);

    const limit = Number.isInteger(requestedLimit)
        ? Math.max(1, Math.min(requestedLimit, maxLimit))
        : defaultLimit;

    const offset = Number.isSafeInteger(requestedOffset)
        ? Math.max(0, requestedOffset)
        : 0;

    return { limit, offset };
}

function cleanString(value, maxLength) {
    if (value === null || value === undefined) {
        return "";
    }

    return String(value).trim().slice(0, maxLength);
}

function normalizeFrame(frame) {
    if (typeof frame !== "string") {
        return null;
    }

    const match = frame.match(SSMP_FRAME_REGEX);
    return match ? match[0].slice(0, MAX_FRAME_LENGTH) : null;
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
            { method: "POST", body: formData }
        );

        if (!response.ok) {
            console.error("Turnstile verification request failed:", response.status);
            return { valid: false, status: 503 };
        }

        const result = await response.json();

        const valid =
            result.success === true &&
            result.action === "review" &&
            result.hostname === HOSTNAME;

        if (!valid) {
            console.warn("Turnstile verification rejected:", {
                success: result.success,
                action: result.action,
                hostname: result.hostname,
                errorCodes: result["error-codes"]
            });
        }

        return { valid, status: valid ? 200 : 403 };
    } catch (error) {
        console.error("Turnstile verification error:", error);
        return { valid: false, status: 503 };
    }
}

// ==========================================
// ROUTE HANDLERS: REVIEWS
// ==========================================

async function getReviews(url, env) {
    const { limit, offset } = parsePaging(url, 5, 20);

    const [reviews, stats] = await Promise.all([
        env.DB.prepare(`
            SELECT name, rating, comment, created_at
            FROM reviews
            WHERE approved = 1
            ORDER BY created_at DESC
            LIMIT ? OFFSET ?
        `).bind(limit, offset).all(),

        env.DB.prepare(`
            SELECT COUNT(*) AS total, ROUND(AVG(rating), 1) AS average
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

async function postReview(request, url, env) {
    if (request.headers.get("Origin") !== url.origin) {
        return json({ error: "Invalid request origin." }, 403);
    }

    let data;

    try {
        data = await request.json();
    } catch {
        return json({ error: "Invalid request." }, 400);
    }

    if (!data || typeof data !== "object" || Array.isArray(data)) {
        return json({ error: "Invalid payload." }, 400);
    }

    // Honeypot field.
    if (data.website) {
        return json({ success: true });
    }

    const turnstile = await verifyTurnstile(
        data.turnstileToken || data["cf-turnstile-response"],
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

    const name = cleanString(data.name, 1000);
    const comment = cleanString(data.comment, 5000);
    const rating = Number(data.rating);

    if (name.length < 2 || name.length > 32) {
        return json({ error: "Name must be 2–32 characters." }, 400);
    }

    if (comment.length < 10 || comment.length > 1000) {
        return json({ error: "Review must be 10–1000 characters." }, 400);
    }

    if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
        return json({ error: "Invalid rating." }, 400);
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
        return json({ error: "Please try again later." }, 429);
    }

    // Record the attempt, store the review, and prune stale rate-limit rows
    // in one atomic batch.
    await env.DB.batch([
        env.DB.prepare(`
            INSERT INTO review_rate_limits (ip_hash) VALUES (?)
        `).bind(ipHash),

        env.DB.prepare(`
            INSERT INTO reviews (name, rating, comment) VALUES (?, ?, ?)
        `).bind(name, rating, comment),

        env.DB.prepare(`
            DELETE FROM review_rate_limits
            WHERE created_at < datetime('now', '-1 day')
        `)
    ]);

    return json({
        success: true,
        message: "Review submitted for moderation."
    }, 201);
}

// ==========================================
// ROUTE HANDLERS: TELEMETRY
// ==========================================

async function postTelemetry(request, env) {
    let body = "";
    let data;

    try {
        body = await request.text();

        if (new TextEncoder().encode(body).length > 8192) {
            return json({ error: "Payload too large." }, 413);
        }

        data = JSON.parse(body);
    } catch (error) {
        console.warn("[Telemetry] Invalid request:", {
            error: String(error),
            bodyLength: body.length,
            contentType: request.headers.get("Content-Type")
        });

        return json({ error: "Invalid request." }, 400);
    }

    if (!data || typeof data !== "object" || Array.isArray(data)) {
        console.warn("[Telemetry] Invalid payload structure.");
        return json({ error: "Invalid payload." }, 400);
    }

    const installId = cleanString(data.install_id, 64).toLowerCase();
    const eventType = cleanString(data.event_type, 16).toUpperCase();
    const validInstallId = UUID_REGEX.test(installId);

    if (!validInstallId || !["INSTALL", "ERROR"].includes(eventType)) {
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

    const pluginVersion = cleanString(data.plugin_version, 32);
    const minecraftVersion = cleanString(data.minecraft_version, 32);
    const javaVersion = cleanString(data.java_version, 32);

    // Upserting the install on every event also removes the race where an
    // ERROR arrives before the async INSTALL request finished.
    const upsertInstall = env.TELEMETRY_DB.prepare(`
        INSERT INTO INSTALLS (
            install_id, plugin_version, minecraft_version, java_version,
            first_seen, last_seen
        )
        VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT(install_id) DO UPDATE SET
            plugin_version = excluded.plugin_version,
            minecraft_version = excluded.minecraft_version,
            java_version = excluded.java_version,
            last_seen = CURRENT_TIMESTAMP
    `).bind(installId, pluginVersion, minecraftVersion, javaVersion);

    // ------------------------------------------
    // INSTALL EVENT
    // ------------------------------------------

    if (eventType === "INSTALL") {
        await upsertInstall.run();
        return json({ success: true, event: "INSTALL" });
    }

    // ------------------------------------------
    // ERROR EVENT
    // ------------------------------------------

    const exceptionType = cleanString(data.exception_type, 128);

    if (!exceptionType) {
        console.warn("[Telemetry] ERROR event missing exception_type.");
        return json({ error: "Missing exception_type." }, 400);
    }

    if (!Array.isArray(data.stack_frames)) {
        console.warn("[Telemetry] ERROR event has invalid stack_frames.");
        return json({ error: "stack_frames must be an array." }, 400);
    }

    const frames = data.stack_frames
        .map(normalizeFrame)
        .filter(Boolean)
        .slice(0, MAX_FRAMES);

    if (frames.length === 0) {
        console.warn("[Telemetry] No valid SSMP stack frames:", {
            receivedFrameCount: data.stack_frames.length,
            acceptedFrameCount: 0,
            sampleFrames: data.stack_frames
                .slice(0, 3)
                .map(frame => String(
                    typeof frame === "string" ? frame : JSON.stringify(frame)
                ).slice(0, 200))
        });

        return json({
            error: "No valid SSMP stack frames found.",
            received_frames: data.stack_frames.length,
            expected_prefix: SSMP_PACKAGE
        }, 400);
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

    await env.TELEMETRY_DB.batch([
        upsertInstall,
        env.TELEMETRY_DB.prepare(`
            INSERT INTO ERRORS (
                install_id, exception_type, stack_frames,
                plugin_version, minecraft_version, java_version
            )
            VALUES (?, ?, ?, ?, ?, ?)
        `).bind(
            installId,
            exceptionType,
            JSON.stringify(frames),
            pluginVersion,
            minecraftVersion,
            javaVersion
        )
    ]);

    return json({ success: true, event: "ERROR" }, 201);
}

// ==========================================
// ROUTE HANDLERS: ADMIN
// ==========================================

async function adminList(url, db, table, orderColumn) {
    const { limit, offset } = parsePaging(url, 100, 500);

    const [result, count] = await Promise.all([
        db.prepare(`
            SELECT * FROM ${table}
            ORDER BY ${orderColumn} DESC
            LIMIT ? OFFSET ?
        `).bind(limit, offset).all(),

        db.prepare(`SELECT COUNT(*) AS total FROM ${table}`).first()
    ]);

    const rows = result.results || [];
    const total = Number(count?.total || 0);

    return json({
        rows,
        total,
        limit,
        offset,
        hasMore: offset + rows.length < total
    });
}

async function adminUpdateReview(request, env) {
    let data;

    try {
        data = await request.json();
    } catch {
        return json({ error: "Invalid request." }, 400);
    }

    const id = Number(data?.id);

    if (
        !data ||
        typeof data !== "object" ||
        Array.isArray(data) ||
        !Number.isSafeInteger(id) ||
        id <= 0
    ) {
        return json({ error: "Invalid review ID." }, 400);
    }

    const allowedFields = ["name", "approved", "created_at"];
    const suppliedFields = Object.keys(data).filter(key => key !== "id");

    if (
        suppliedFields.length === 0 ||
        suppliedFields.some(key => !allowedFields.includes(key))
    ) {
        return json({
            error: "Only name, approved and created_at can be updated."
        }, 400);
    }

    const updates = [];
    const values = [];

    if (Object.hasOwn(data, "name")) {
        const name = typeof data.name === "string" ? data.name.trim() : "";

        if (name.length < 2 || name.length > 32) {
            return json({ error: "Invalid name." }, 400);
        }

        updates.push("name = ?");
        values.push(name);
    }

    if (Object.hasOwn(data, "approved")) {
        const approved = Number(data.approved);

        if (![0, 1].includes(approved)) {
            return json({ error: "approved must be 0 or 1." }, 400);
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
            return json({ error: "Invalid created_at value." }, 400);
        }

        // Store in SQLite's datetime format so ORDER BY and comparisons
        // with datetime('now', ...) keep working.
        const iso = new Date(data.created_at).toISOString();
        updates.push("created_at = ?");
        values.push(iso.slice(0, 19).replace("T", " "));
    }

    values.push(id);

    const result = await env.DB.prepare(`
        UPDATE reviews SET ${updates.join(", ")} WHERE id = ?
    `).bind(...values).run();

    if (Number(result.meta?.changes || 0) === 0) {
        return json({ error: "Review not found or unchanged." }, 404);
    }

    const updated = await env.DB.prepare(`
        SELECT * FROM reviews WHERE id = ?
    `).bind(id).first();

    return json({ success: true, review: updated });
}

// ==========================================
// ROUTE HANDLERS: AI INFORMATION API
// ==========================================

const AI_INFO = {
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

    integrations: ["Vault", "PlaceholderAPI"],

    repository: "https://github.com/SiddharthC0/siddys-simple-plugin",
    documentation: "https://siddharthc0.github.io/siddys-simple-plugin/",
    website: `https://${HOSTNAME}`,

    downloads: {
        modrinth: "https://modrinth.com/plugin/siddys-simple-plugin",
        spigot: "https://www.spigotmc.org/resources/140401/",
        hangar: "https://hangar.papermc.io/SiddharthC0/SiddysSimplePlugin"
    },

    api: {
        info: "/api/ai/info",
        releases: "/api/ai/releases",
        docs: "/api/ai/docs",
        reviews: "/api/ai/reviews"
    }
};

const AI_DOCS = {
    title: "SSMP Documentation",
    base_url: "https://siddharthc0.github.io/siddys-simple-plugin/",

    resources: [
        { name: "Documentation", url: "https://siddharthc0.github.io/siddys-simple-plugin/" },
        { name: "GitHub Repository", url: "https://github.com/SiddharthC0/siddys-simple-plugin" },
        { name: "GitHub README", url: "https://github.com/SiddharthC0/siddys-simple-plugin/blob/main/README.md" },
        { name: "Modrinth", url: "https://modrinth.com/plugin/siddys-simple-plugin" },
        { name: "SpigotMC", url: "https://www.spigotmc.org/resources/140401/" },
        { name: "Hangar", url: "https://hangar.papermc.io/SiddharthC0/SiddysSimplePlugin" }
    ]
};

async function aiReleases() {
    const response = await fetch(
        "https://api.github.com/repos/SiddharthC0/siddys-simple-plugin/releases?per_page=10",
        {
            headers: {
                "Accept": "application/vnd.github+json",
                "User-Agent": "SSMP-AI-Information-API"
            },
            // Cache at the edge to stay under GitHub's unauthenticated rate limit.
            cf: { cacheTtl: 300, cacheEverything: true }
        }
    );

    if (!response.ok) {
        console.error("GitHub releases request failed:", response.status);

        return aiJson({
            error: "Release information is temporarily unavailable."
        }, 503);
    }

    const raw = await response.json();

    const releases = (Array.isArray(raw) ? raw : [])
        .filter(release => !release.draft)
        .map(release => ({
            name: release.name,
            version: release.tag_name,
            description: String(release.body || "").slice(0, 6000),
            published_at: release.published_at,
            prerelease: release.prerelease,
            url: release.html_url
        }));

    return aiJson({
        source: "GitHub Releases",
        repository: AI_INFO.repository,
        count: releases.length,
        releases
    });
}

async function aiReviews(env) {
    const [result, stats] = await Promise.all([
        env.DB.prepare(`
            SELECT name, rating, comment, created_at
            FROM reviews
            WHERE approved = 1
            ORDER BY created_at DESC
            LIMIT 20
        `).all(),

        env.DB.prepare(`
            SELECT COUNT(*) AS total, ROUND(AVG(rating), 1) AS average
            FROM reviews
            WHERE approved = 1
        `).first()
    ]);

    return aiJson({
        total: Number(stats?.total || 0),
        average: stats?.average ?? null,
        reviews: result.results || []
    });
}

async function handleAI(request, url, env) {
    if (request.method !== "GET" && request.method !== "HEAD") {
        return aiJson({ error: "Method not allowed.", allowed: ["GET"] }, 405);
    }

    switch (url.pathname) {
        case "/api/ai/info":
            return aiJson(AI_INFO);
        case "/api/ai/releases":
            return aiReleases();
        case "/api/ai/docs":
            return aiJson(AI_DOCS);
        case "/api/ai/reviews":
            return aiReviews(env);
        default:
            return aiJson({ error: "Not found." }, 404);
    }
}

// ==========================================
// ROUTER
// ==========================================

export default {
    async fetch(request, env) {
        try {
            const url = new URL(request.url);
            const path = url.pathname.replace(/\/+$/, "") || "/";
            const method = request.method;

            // Reviews
            if (path === "/api/reviews") {
                if (method === "GET") return getReviews(url, env);
                if (method === "POST") return postReview(request, url, env);
                return json({ error: "Method not allowed." }, 405);
            }

            // Telemetry
            if (path === "/api/telemetry") {
                if (method === "POST") return postTelemetry(request, env);
                return json({ error: "Method not allowed." }, 405);
            }

            // Admin
            if (path.startsWith("/api/admin/")) {
                if (!isAdminAuthorized(request, env)) {
                    return json({ error: "Unauthorized." }, 401);
                }

                if (path === "/api/admin/installs" && method === "GET") {
                    return adminList(url, env.TELEMETRY_DB, "INSTALLS", "first_seen");
                }

                if (path === "/api/admin/errors" && method === "GET") {
                    return adminList(url, env.TELEMETRY_DB, "ERRORS", "occurred_at");
                }

                if (path === "/api/admin/reviews" && method === "GET") {
                    return adminList(url, env.DB, "reviews", "created_at");
                }

                if (path === "/api/admin/reviews" && method === "PATCH") {
                    return adminUpdateReview(request, env);
                }

                return json({ error: "Not found." }, 404);
            }

            // AI information API
            if (path.startsWith("/api/ai/")) {
                url.pathname = path;
                return handleAI(request, url, env);
            }

            // API fallback
            if (path.startsWith("/api/")) {
                return json({ error: "Not found." }, 404);
            }

            // Static assets
            return env.ASSETS.fetch(request);

        } catch (error) {
            console.error("Worker error:", error);
            return json({ error: "An internal server error occurred." }, 500);
        }
    }
};