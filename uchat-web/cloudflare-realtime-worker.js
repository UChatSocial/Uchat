/**
 * Cloudflare Realtime TURN Endpoint for your existing UChat Cloudflare Worker
 * (`https://uchat.verify-uchat.workers.dev`)
 *
 * Setup (takes ~2 minutes in Cloudflare Dashboard):
 * 1. Open Cloudflare Dashboard -> Realtime -> TURN -> Create TURN Key.
 * 2. Copy the TURN Key ID and API Token.
 * 3. In your UChat Worker -> Settings -> Variables and Secrets, add:
 *      - CF_TURN_KEY_ID      (Plaintext or Secret)
 *      - CF_TURN_API_TOKEN   (Secret)
 * 4. Add the route block below inside your Worker's `fetch(request, env)` handler
 *    (right alongside your `/upload/` and `/stats` routes).
 */

export async function handleRealtimeIceRequest(request, env, corsHeaders, verifiedUserId) {
  if (request.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: corsHeaders });
  }
  if (request.method !== "POST") {
    return new Response(JSON.stringify({ ok: false, error: "Method not allowed" }), {
      status: 405,
      headers: { ...corsHeaders, "Content-Type": "application/json" }
    });
  }

  if (!env.CF_TURN_KEY_ID || !env.CF_TURN_API_TOKEN) {
    return new Response(
      JSON.stringify({ ok: false, error: "Cloudflare Realtime TURN secrets not configured on Worker" }),
      { status: 503, headers: { ...corsHeaders, "Content-Type": "application/json" } }
    );
  }

  let ttl = 86400;
  try {
    const body = await request.json();
    if (body && typeof body.ttl === "number") {
      ttl = Math.max(300, Math.min(86400, Math.floor(body.ttl)));
    }
  } catch (_) {}

  const cfUrl = `https://rtc.live.cloudflare.com/v1/turn/keys/${env.CF_TURN_KEY_ID}/credentials/generate-ice-servers`;
  const payload = { ttl };
  if (verifiedUserId) {
    payload.customIdentifier = String(verifiedUserId).replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 32);
  }

  const cfResp = await fetch(cfUrl, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${env.CF_TURN_API_TOKEN}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify(payload)
  });

  if (!cfResp.ok) {
    const errText = await cfResp.text();
    return new Response(
      JSON.stringify({ ok: false, error: "Cloudflare TURN error", detail: errText }),
      { status: 502, headers: { ...corsHeaders, "Content-Type": "application/json" } }
    );
  }

  const data = await cfResp.json();
  return new Response(
    JSON.stringify({
      ok: true,
      provider: "cloudflare-realtime",
      iceServers: data.iceServers || []
    }),
    {
      status: 200,
      headers: {
        ...corsHeaders,
        "Content-Type": "application/json",
        "Cache-Control": "no-store"
      }
    }
  );
}

/*
 * Example integration inside your existing Worker fetch(request, env):
 *
 * if (url.pathname === "/realtime/ice") {
 *   const userId = await verifyUChatToken(request, env); // same x-uchat-token check as /upload/
 *   if (!userId) {
 *     return new Response(JSON.stringify({ ok: false, error: "Unauthorized" }), { status: 401, headers: corsHeaders });
 *   }
 *   return handleRealtimeIceRequest(request, env, corsHeaders, userId);
 * }
 */
