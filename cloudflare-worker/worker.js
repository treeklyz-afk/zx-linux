const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Cosoc-Key, Range",
  "Access-Control-Max-Age": "86400",
};

function json(data, status = 200) {
  return new Response(JSON.stringify(data, null, 2), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", ...CORS_HEADERS },
  });
}

function sanitizeSlug(raw) {
  const cleaned = String(raw || "")
    .toLowerCase()
    .replace(/[^a-z0-9-]/g, "-")
    .replace(/-+/g, "-")
    .replace(/^-|-$/g, "")
    .slice(0, 40);
  if (cleaned.length >= 2) return cleaned;
  return "app-" + Math.random().toString(36).slice(2, 8);
}

function isSafeHttpUrl(u) {
  if (!u || typeof u !== "string") return false;
  try {
    const parsed = new URL(u.trim());
    return parsed.protocol === "https:" || parsed.protocol === "http:";
  } catch {
    return false;
  }
}

function normalizeBase(u) {
  return String(u || "").trim().replace(/\/+$/, "");
}

function logEvent(level, event, extra = {}) {
  console.log(JSON.stringify({ level, event, ts: new Date().toISOString(), ...extra }));
}

async function proxyToTarget(request, targetBase, subPath, search) {
  const base = normalizeBase(targetBase);
  const pathPart = subPath.startsWith("/") ? subPath : "/" + subPath;
  const targetUrl = base + pathPart + (search || "");
  const headers = new Headers(request.headers);
  const tParsed = new URL(targetUrl);
  headers.set("Host", tParsed.host);
  headers.delete("cf-connecting-ip");
  headers.delete("cf-ray");
  headers.set("X-Forwarded-By", "ZX-Cosoc-Gateway");

  const init = {
    method: request.method,
    headers,
    redirect: "follow",
  };
  if (request.method !== "GET" && request.method !== "HEAD") {
    init.body = request.body;
  }
  const resp = await fetch(targetUrl, init);
  const outHeaders = new Headers(resp.headers);
  for (const [k, v] of Object.entries(CORS_HEADERS)) outHeaders.set(k, v);
  outHeaders.set("X-Cosoc-Upstream", tParsed.origin);
  return new Response(resp.body, {
    status: resp.status,
    statusText: resp.statusText,
    headers: outHeaders,
  });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname;
    const origin = url.origin;

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    if (path === "/" || path === "/api/cosoc/health") {
      return json({
        ok: true,
        service: "ZX Linux Cosoc Unified Gateway",
        version: "8.1.0",
        edge: request.cf?.colo || "global",
        kvReady: Boolean(env.COSOC_KV),
        endpoints: {
          register: origin + "/api/cosoc/register",
          config: origin + "/api/cosoc/config/{slug}",
          gateway: origin + "/g/{slug}/",
          apiRoute: origin + "/g/{slug}/api/*",
          mediaRoute: origin + "/g/{slug}/media/*",
          videoMeta: origin + "/api/cosoc/video-meta?url=<direct-video-url>",
        },
        timestamp: new Date().toISOString(),
      });
    }

    if (path === "/api/cosoc/register" && request.method === "POST") {
      let body;
      try {
        body = await request.json();
      } catch {
        return json({ ok: false, error: "Invalid JSON body" }, 400);
      }

      const slug = sanitizeSlug(body.slug || body.name || "");
      const name = String(body.name || slug).slice(0, 64);
      const backendUrl = isSafeHttpUrl(body.backendUrl) ? normalizeBase(body.backendUrl) : "";
      const hostingUrl = isSafeHttpUrl(body.hostingUrl) ? normalizeBase(body.hostingUrl) : "";
      const storageUrl = isSafeHttpUrl(body.storageUrl) ? normalizeBase(body.storageUrl) : "";
      const apiPrefix = String(body.apiPrefix || "/api").startsWith("/") ? String(body.apiPrefix || "/api") : "/api";
      const mediaPrefix = String(body.mediaPrefix || "/media").startsWith("/") ? String(body.mediaPrefix || "/media") : "/media";

      if (!backendUrl && !hostingUrl && !storageUrl) {
        return json({ ok: false, error: "Provide at least one URL: backendUrl, hostingUrl, or storageUrl" }, 400);
      }

      const existingRaw = await env.COSOC_KV.get("route:" + slug);
      let existing = null;
      if (existingRaw) {
        try { existing = JSON.parse(existingRaw); } catch {}
      }
      const providedKey = request.headers.get("X-Cosoc-Key") || body.adminKey || "";
      if (existing && existing.adminKey && providedKey !== existing.adminKey) {
        const newSlug = slug + "-" + Math.random().toString(36).slice(2, 6);
        const adminKey = crypto.randomUUID().replace(/-/g, "");
        const rec = {
          slug: newSlug, name, backendUrl, hostingUrl, storageUrl,
          apiPrefix, mediaPrefix,
          backendLabel: String(body.backendLabel || "Backend").slice(0, 32),
          hostingLabel: String(body.hostingLabel || "Hosting").slice(0, 32),
          storageLabel: String(body.storageLabel || "Storage").slice(0, 32),
          adminKey,
          updatedAt: new Date().toISOString(),
          createdAt: new Date().toISOString(),
        };
        await env.COSOC_KV.put("route:" + newSlug, JSON.stringify(rec));
        logEvent("info", "cosoc_register_new", { slug: newSlug });
        return json({
          ok: true,
          slug: newSlug,
          adminKey,
          publicUrl: origin + "/g/" + newSlug,
          apiUrl: origin + "/g/" + newSlug + apiPrefix,
          mediaUrl: origin + "/g/" + newSlug + mediaPrefix,
          configUrl: origin + "/g/" + newSlug + "/.cosoc",
          routes: { backendUrl, hostingUrl, storageUrl },
        }, 201);
      }

      const adminKey = existing?.adminKey || crypto.randomUUID().replace(/-/g, "");
      const rec = {
        slug, name, backendUrl, hostingUrl, storageUrl,
        apiPrefix, mediaPrefix,
        backendLabel: String(body.backendLabel || "Backend").slice(0, 32),
        hostingLabel: String(body.hostingLabel || "Hosting").slice(0, 32),
        storageLabel: String(body.storageLabel || "Storage").slice(0, 32),
        adminKey,
        createdAt: existing?.createdAt || new Date().toISOString(),
        updatedAt: new Date().toISOString(),
      };
      await env.COSOC_KV.put("route:" + slug, JSON.stringify(rec));
      logEvent("info", "cosoc_register", { slug, hasBackend: Boolean(backendUrl), hasHosting: Boolean(hostingUrl), hasStorage: Boolean(storageUrl) });

      return json({
        ok: true,
        slug,
        adminKey,
        publicUrl: origin + "/g/" + slug,
        apiUrl: origin + "/g/" + slug + apiPrefix,
        mediaUrl: origin + "/g/" + slug + mediaPrefix,
        configUrl: origin + "/g/" + slug + "/.cosoc",
        routes: { backendUrl, hostingUrl, storageUrl },
      }, existing ? 200 : 201);
    }

    const cfgMatch = path.match(/^\/api\/cosoc\/config\/([a-z0-9-]+)$/i);
    if (cfgMatch && request.method === "GET") {
      const slug = sanitizeSlug(cfgMatch[1]);
      const raw = await env.COSOC_KV.get("route:" + slug);
      if (!raw) return json({ ok: false, error: "Route not found" }, 404);
      const rec = JSON.parse(raw);
      return json({
        ok: true,
        slug: rec.slug,
        name: rec.name,
        publicUrl: origin + "/g/" + rec.slug,
        apiUrl: rec.backendUrl ? origin + "/g/" + rec.slug + rec.apiPrefix : "",
        mediaUrl: rec.storageUrl ? origin + "/g/" + rec.slug + rec.mediaPrefix : "",
        routes: {
          backendLabel: rec.backendLabel,
          backendUrl: rec.backendUrl,
          hostingLabel: rec.hostingLabel,
          hostingUrl: rec.hostingUrl,
          storageLabel: rec.storageLabel,
          storageUrl: rec.storageUrl,
        },
        updatedAt: rec.updatedAt,
      });
    }

    if (path === "/api/cosoc/video-meta" && request.method === "GET") {
      const target = url.searchParams.get("url") || "";
      if (!isSafeHttpUrl(target)) {
        return json({ ok: false, error: "Invalid video URL" }, 400);
      }
      try {
        const res = await fetch(target, { method: "HEAD", redirect: "follow" });
        return json({
          ok: res.ok,
          status: res.status,
          finalUrl: res.url,
          contentType: res.headers.get("content-type") || "",
          contentLength: res.headers.get("content-length") || "",
          acceptRanges: res.headers.get("accept-ranges") || "",
        });
      } catch (err) {
        return json({ ok: false, error: String(err?.message || err) }, 502);
      }
    }

    const gwMatch = path.match(/^\/g\/([a-z0-9-]+)(\/.*)?$/i);
    if (gwMatch) {
      const slug = sanitizeSlug(gwMatch[1]);
      const restPath = gwMatch[2] || "/";
      const raw = await env.COSOC_KV.get("route:" + slug);
      if (!raw) {
        return json({ ok: false, error: "Cosoc gateway route '" + slug + "' not found" }, 404);
      }
      const rec = JSON.parse(raw);

      if (restPath === "/.cosoc" || restPath === "/.cosoc/") {
        return json({
          ok: true,
          slug: rec.slug,
          name: rec.name,
          publicUrl: origin + "/g/" + rec.slug,
          backend: rec.backendUrl ? { label: rec.backendLabel, url: rec.backendUrl, route: rec.apiPrefix + "/*" } : null,
          hosting: rec.hostingUrl ? { label: rec.hostingLabel, url: rec.hostingUrl, route: "/*" } : null,
          storage: rec.storageUrl ? { label: rec.storageLabel, url: rec.storageUrl, route: rec.mediaPrefix + "/*" } : null,
          updatedAt: rec.updatedAt,
          edge: request.cf?.colo || "global",
        });
      }

      try {
        if (rec.backendUrl && (restPath === rec.apiPrefix || restPath.startsWith(rec.apiPrefix + "/"))) {
          const stripped = restPath.slice(rec.apiPrefix.length) || "/";
          return await proxyToTarget(request, rec.backendUrl, stripped, url.search);
        }
        if (rec.storageUrl && (restPath === rec.mediaPrefix || restPath.startsWith(rec.mediaPrefix + "/"))) {
          const stripped = restPath.slice(rec.mediaPrefix.length) || "/";
          return await proxyToTarget(request, rec.storageUrl, stripped, url.search);
        }
        if (rec.hostingUrl) {
          return await proxyToTarget(request, rec.hostingUrl, restPath, url.search);
        }
        if (rec.backendUrl) {
          return await proxyToTarget(request, rec.backendUrl, restPath, url.search);
        }
        if (rec.storageUrl) {
          return await proxyToTarget(request, rec.storageUrl, restPath, url.search);
        }
      } catch (err) {
        logEvent("error", "cosoc_proxy_error", { slug, error: String(err?.message || err) });
        return json({ ok: false, error: "Upstream unreachable: " + String(err?.message || err) }, 502);
      }
      return json({ ok: false, error: "No upstream attached to this Cosoc route" }, 502);
    }

    return json({ ok: false, error: "Not found", path }, 404);
  },
};
