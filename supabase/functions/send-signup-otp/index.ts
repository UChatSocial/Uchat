// Supabase Edge Function: send-signup-otp
// Sends a 6-digit email verification code via Brevo (https://api.brevo.com/v3/smtp/email).
//
// Required Supabase Secrets (set via Dashboard -> Edge Functions -> Secrets OR `supabase secrets set`):
//   BREVO_API_KEY       - Your Brevo v3 API key (xkeysib-...)
//   BREVO_SENDER_EMAIL  - Verified sender email in Brevo (e.g. noreply@yourdomain.com or verified Gmail)
//   BREVO_SENDER_NAME   - Optional sender display name (defaults to "UChat")
//
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided automatically by Supabase Edge Functions.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const EMAIL_REGEX = /^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$/i;

function jsonResponse(body: Record<string, unknown>, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function generateSixDigitOtp(): string {
  const arr = new Uint32Array(1);
  // Rejection sampling avoids modulo bias
  const limit = 4_294_000_000;
  let value = 0;
  do {
    crypto.getRandomValues(arr);
    value = arr[0];
  } while (value >= limit);
  const code = value % 1_000_000;
  return code.toString().padStart(6, "0");
}

async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const hashBuffer = await crypto.subtle.digest("SHA-256", data);
  const hashArray = Array.from(new Uint8Array(hashBuffer));
  return hashArray.map((b) => b.toString(16).padStart(2, "0")).join("");
}

function buildOtpHtml(code: string): string {
  // Code is strictly 6 ASCII digits [0-9] generated server-side.
  return `<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"></head>
<body style="margin:0;padding:24px;background:#f2f8f5;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Arial,sans-serif;color:#152922;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:18px;border:1px solid #d5ece0;overflow:hidden;">
    <tr>
      <td style="background:linear-gradient(135deg,#049245,#00c853);padding:22px 24px;text-align:center;">
        <div style="font-size:24px;font-weight:800;color:#ffffff;letter-spacing:-0.4px;">UChat</div>
        <div style="font-size:12px;color:#e8fff1;margin-top:4px;">Email Verification</div>
      </td>
    </tr>
    <tr>
      <td style="padding:28px 24px;">
        <p style="margin:0 0 12px;font-size:15px;line-height:1.5;color:#152922;">
          Use the verification code below to finish creating your UChat account:
        </p>
        <div style="margin:20px 0;padding:18px;background:#f0fbf5;border:1.5px dashed #00b853;border-radius:14px;text-align:center;">
          <span style="font-size:34px;font-weight:800;letter-spacing:8px;color:#065f30;font-family:'Courier New',monospace;">${code}</span>
        </div>
        <p style="margin:0 0 8px;font-size:13px;line-height:1.5;color:#4f6b60;">
          This code expires in <strong>10 minutes</strong>. For your security, never share this code with anyone.
        </p>
        <p style="margin:14px 0 0;font-size:12px;color:#789288;">
          If you didn't request this code, you can safely ignore this email.
        </p>
      </td>
    </tr>
  </table>
</body>
</html>`;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed." }, 405);
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    const brevoApiKey = Deno.env.get("BREVO_API_KEY") ?? "";
    const senderEmail = (Deno.env.get("BREVO_SENDER_EMAIL") ?? "").trim();
    const senderName = (Deno.env.get("BREVO_SENDER_NAME") ?? "UChat").trim() || "UChat";

    if (!supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ error: "Server configuration missing Supabase credentials." }, 500);
    }
    if (!brevoApiKey || !senderEmail) {
      return jsonResponse(
        { error: "Brevo email service is not configured yet. Set BREVO_API_KEY and BREVO_SENDER_EMAIL in Supabase Edge Function secrets." },
        503,
      );
    }

    let body: { email?: unknown };
    try {
      body = await req.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON body." }, 400);
    }

    const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
    if (!email || email.length > 160 || !EMAIL_REGEX.test(email)) {
      return jsonResponse({ error: "Please enter a valid email address." }, 400);
    }

    const otpCode = generateSixDigitOtp();
    const codeHash = await sha256Hex(`${email}:${otpCode}`);

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    // Atomically checks email uniqueness, 60s resend cooldown, and 5/hour rate limit
    const { data: issueData, error: issueErr } = await adminClient.rpc("uchat_issue_signup_otp_hash", {
      p_email: email,
      p_code_hash: codeHash,
    });

    if (issueErr) {
      const msg = issueErr.message || "Unable to issue verification code.";
      const lower = msg.toLowerCase();
      const status = lower.includes("wait") || lower.includes("too many")
        ? 429
        : lower.includes("already")
          ? 409
          : 400;
      return jsonResponse({ error: msg }, status);
    }

    const brevoRes = await fetch("https://api.brevo.com/v3/smtp/email", {
      method: "POST",
      headers: {
        "api-key": brevoApiKey,
        "Content-Type": "application/json",
        "Accept": "application/json",
      },
      body: JSON.stringify({
        sender: { name: senderName, email: senderEmail },
        to: [{ email }],
        subject: `${otpCode} is your UChat verification code`,
        htmlContent: buildOtpHtml(otpCode),
        textContent: `Your UChat verification code is ${otpCode}. It expires in 10 minutes. Do not share this code with anyone.`,
      }),
    });

    if (!brevoRes.ok) {
      const errText = await brevoRes.text().catch(() => "");
      console.error("Brevo API error:", brevoRes.status, errText);
      // Roll back the stored OTP row so the user isn't stuck on a cooldown when delivery failed
      await adminClient.rpc("uchat_cancel_signup_otp", {
        p_email: email,
        p_code_hash: codeHash,
      });
      return jsonResponse(
        { error: "Unable to send verification email right now. Please check the email address or Brevo sender settings." },
        502,
      );
    }

    return jsonResponse({
      sent: true,
      email,
      cooldown_seconds: Number(issueData?.cooldown_seconds ?? 60),
      expires_in_seconds: Number(issueData?.expires_in_seconds ?? 600),
    });
  } catch (err) {
    console.error("send-signup-otp unexpected error:", err);
    return jsonResponse({ error: "Unexpected error sending verification code." }, 500);
  }
});
