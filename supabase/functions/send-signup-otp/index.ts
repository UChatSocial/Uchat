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
const USERNAME_REGEX = /^[a-z0-9_]{3,24}$/;

const DISPOSABLE_EMAIL_DOMAINS = new Set<string>([
  "10minutemail.com", "10minutemail.net", "10minutemail.org", "10mail.org",
  "20minutemail.com", "33mail.com", "anonbox.net", "bccto.me",
  "burnermail.io", "byom.de", "cock.li", "cuvox.de", "dayrep.com",
  "discard.email", "discardmail.com", "discardmail.de", "dispostable.com",
  "dodgit.com", "dropmail.me", "einrot.com", "emailfake.com",
  "emailondeck.com", "emailtemp.info", "emailtemporario.com.br",
  "fakemail.net", "fakemailgenerator.com", "fakeinbox.com",
  "fleckens.hu", "getairmail.com", "getnada.com", "generator.email",
  "grr.la", "guerrillamail.biz", "guerrillamail.com", "guerrillamail.de",
  "guerrillamail.info", "guerrillamail.net", "guerrillamail.org",
  "guerrillamailblock.com", "harakirimail.com", "inboxalias.com",
  "inboxbear.com", "inboxkitten.com", "instantemailaddress.com",
  "jetable.org", "kasmail.com", "koszmail.pl", "kurzepost.de",
  "letthemeatspam.com", "mail-temp.com", "mailcatch.com", "maildrop.cc",
  "mailexpire.com", "mailforspam.com", "mailinator.com", "mailinator.net",
  "mailinator.org", "mailinator2.com", "mailismagic.com", "mailmate.com",
  "mailmetrash.com", "mailmoat.com", "mailnesia.com", "mailnull.com",
  "mailsac.com", "mailtemp.info", "mailtothis.com", "meltmail.com",
  "mintemail.com", "mohmal.com", "mt2014.com", "mt2015.com",
  "mytemp.email", "mytempemail.com", "mytrashmail.com", "nada.email",
  "nada.ltd", "nospam.ze.tc", "nospamfor.us", "nowmymail.com",
  "objectmail.com", "one-time.email", "onewaymail.com", "opayq.com",
  "ownmail.net", "pookmail.com", "proxymail.eu", "putthisinyourspamdatabase.com",
  "quickinbox.com", "rcpt.at", "rhyta.com", "sharklasers.com",
  "shiftmail.com", "spam4.me", "spamavert.com", "spambob.com",
  "spambog.com", "spambog.de", "spambox.us", "spamex.com",
  "spamfree24.org", "spamgourmet.com", "spamherelots.com", "spamhole.com",
  "spaml.com", "spaml.de", "spamobox.com", "spamspot.com", "spamthis.co.uk",
  "superrito.com", "teleworm.us", "temp-mail.io", "temp-mail.org",
  "temp-mail.ru", "temp.email", "tempail.com", "tempalias.com",
  "tempemail.biz", "tempemail.co.za", "tempemail.com", "tempemail.net",
  "tempinbox.co.uk", "tempinbox.com", "tempmail.de", "tempmail.email",
  "tempmail.io", "tempmail.it", "tempmail.net", "tempmail.org",
  "tempmail.plus", "tempmailaddress.com", "tempmailo.com", "tempr.email",
  "temporaryemail.net", "temporaryforwarding.com", "temporaryinbox.com",
  "temporarymailaddress.com", "throwaway.email", "throwawayemailaddress.com",
  "throwawaymail.com", "tmail.ws", "tmpmail.net", "tmpmail.org",
  "trash-mail.at", "trash-mail.com", "trash-mail.de", "trashmail.at",
  "trashmail.com", "trashmail.de", "trashmail.io", "trashmail.me",
  "trashmail.net", "trashmail.org", "trashmail.ws", "trashmailer.com",
  "trashymail.com", "wegwerfmail.de", "wegwerfmail.net", "wegwerfmail.org",
  "yopmail.com", "yopmail.fr", "yopmail.net", "yuurok.com", "zehnminuten.de",
  "zippymail.info",
]);

function isDomainInBlocklist(domain: string): boolean {
  const parts = domain.toLowerCase().split(".").filter(Boolean);
  for (let i = 0; i <= parts.length - 2; i++) {
    const candidate = parts.slice(i).join(".");
    if (DISPOSABLE_EMAIL_DOMAINS.has(candidate)) {
      return true;
    }
  }
  return false;
}

async function fetchWithTimeout(url: string, headers: Record<string, string>, timeoutMs = 2500): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { method: "GET", headers, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

async function checkEmailDomainAllowed(email: string): Promise<{ ok: true } | { ok: false; error: string }> {
  const atIdx = email.lastIndexOf("@");
  const domain = atIdx >= 0 ? email.slice(atIdx + 1).trim().toLowerCase() : "";
  if (!domain) {
    return { ok: false, error: "Please enter a valid email address." };
  }

  // Layer 1: Built-in disposable domain + subdomain blocklist
  if (isDomainInBlocklist(domain)) {
    return {
      ok: false,
      error: "Temporary or disposable email addresses are not allowed. Please use a permanent email (e.g. Gmail, Outlook, Yahoo, iCloud).",
    };
  }

  // Layer 2: Live disposable check (privacy-safe: sends ONLY dummy `check@<domain>`, never the real email)
  try {
    const res = await fetchWithTimeout(
      `https://disposable.debounce.io/?email=${encodeURIComponent(`check@${domain}`)}`,
      { Accept: "application/json" },
      2500,
    );
    if (res.ok) {
      const data = await res.json().catch(() => null) as { disposable?: string | boolean } | null;
      if (data && (data.disposable === "true" || data.disposable === true)) {
        return {
          ok: false,
          error: "Temporary or disposable email addresses are not allowed. Please use a permanent email (e.g. Gmail, Outlook, Yahoo, iCloud).",
        };
      }
    }
  } catch {
    // Fail open on timeout/network hiccup so legitimate users aren't blocked
  }

  // Layer 3: Verify domain actually accepts email via DNS-over-HTTPS MX record (fail-open on network error)
  try {
    const dnsRes = await fetchWithTimeout(
      `https://cloudflare-dns.com/dns-query?name=${encodeURIComponent(domain)}&type=MX`,
      { Accept: "application/dns-json" },
      2500,
    );
    if (dnsRes.ok) {
      const dns = await dnsRes.json().catch(() => null) as { Status?: number; Answer?: Array<{ type?: number }> } | null;
      if (dns) {
        if (dns.Status === 3) {
          return { ok: false, error: "This email domain does not exist. Please check your email address." };
        }
        if (dns.Status === 0 && Array.isArray(dns.Answer)) {
          const hasMx = dns.Answer.some((rec) => rec?.type === 15);
          if (!hasMx) {
            return { ok: false, error: "This email domain cannot receive emails. Please use a valid permanent email." };
          }
        } else if (dns.Status === 0 && !dns.Answer) {
          return { ok: false, error: "This email domain cannot receive emails. Please use a valid permanent email." };
        }
      }
    }
  } catch {
    // Fail open on timeout/network hiccup
  }

  return { ok: true };
}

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

function buildOtpHtml(code: string, purpose: "signup" | "reset"): string {
  // Code is strictly 6 ASCII digits [0-9] generated server-side.
  const isReset = purpose === "reset";
  const subtitle = isReset ? "Password Reset" : "Email Verification";
  const intro = isReset
    ? "Use the verification code below to reset your UChat account password:"
    : "Use the verification code below to finish creating your UChat account:";
  const footer = isReset
    ? "If you didn't request a password reset, you can safely ignore this email—your account remains secure."
    : "If you didn't request this code, you can safely ignore this email.";

  return `<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"></head>
<body style="margin:0;padding:24px;background:#f2f8f5;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Arial,sans-serif;color:#152922;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:18px;border:1px solid #d5ece0;overflow:hidden;">
    <tr>
      <td style="background:linear-gradient(135deg,#049245,#00c853);padding:22px 24px;text-align:center;">
        <div style="font-size:24px;font-weight:800;color:#ffffff;letter-spacing:-0.4px;">UChat</div>
        <div style="font-size:12px;color:#e8fff1;margin-top:4px;">${subtitle}</div>
      </td>
    </tr>
    <tr>
      <td style="padding:28px 24px;">
        <p style="margin:0 0 12px;font-size:15px;line-height:1.5;color:#152922;">
          ${intro}
        </p>
        <div style="margin:20px 0;padding:18px;background:#f0fbf5;border:1.5px dashed #00b853;border-radius:14px;text-align:center;">
          <span style="font-size:34px;font-weight:800;letter-spacing:8px;color:#065f30;font-family:'Courier New',monospace;">${code}</span>
        </div>
        <p style="margin:0 0 8px;font-size:13px;line-height:1.5;color:#4f6b60;">
          This code expires in <strong>10 minutes</strong>. For your security, never share this code with anyone.
        </p>
        <p style="margin:14px 0 0;font-size:12px;color:#789288;">
          ${footer}
        </p>
      </td>
    </tr>
  </table>
</body>
</html>`;
}

function mapBrevoError(status: number, errText: string): string {
  const errObj = (() => {
    try {
      return JSON.parse(errText) as { code?: string; message?: string };
    } catch {
      return {};
    }
  })();
  const brevoCode = String(errObj?.code ?? "").toLowerCase();
  const brevoMsg = String(errObj?.message ?? "").toLowerCase();
  if (brevoMsg.includes("unrecognised ip") || brevoMsg.includes("unrecognized ip") || brevoMsg.includes("ip address")) {
    return "Brevo blocked the server IP. Go to Brevo → Security → Authorized IPs and turn off IP restriction.";
  }
  if (status === 401 || brevoCode === "unauthorized") {
    return "Brevo API key invalid (HTTP 401). Make sure BREVO_API_KEY starts with xkeysib- and has no extra spaces.";
  }
  if (status === 403 || brevoCode === "permission_denied") {
    return "Brevo permission denied (HTTP 403). Enable Transactional email = All on the API key and verify your Brevo account is activated.";
  }
  if (brevoMsg.includes("sender") || brevoCode === "invalid_parameter") {
    return "Brevo rejected sender settings. Verify BREVO_SENDER_EMAIL matches your verified Brevo sender exactly.";
  }
  if (status === 402 || brevoMsg.includes("credit") || brevoMsg.includes("quota")) {
    return "Brevo email quota reached. Please try again later.";
  }
  return `Brevo rejected sending (HTTP ${status}). Check Supabase Edge Function logs for details.`;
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
    const brevoApiKey = (Deno.env.get("BREVO_API_KEY") ?? "").trim();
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

    let body: { email?: unknown; username?: unknown; purpose?: unknown };
    try {
      body = await req.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON body." }, 400);
    }

    const purpose: "signup" | "reset" =
      typeof body?.purpose === "string" && body.purpose.trim().toLowerCase() === "reset"
        ? "reset"
        : "signup";

    const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
    if (!email || email.length > 160 || !EMAIL_REGEX.test(email)) {
      return jsonResponse({ error: "Please enter a valid email address." }, 400);
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    if (purpose === "reset") {
      const username = typeof body?.username === "string"
        ? body.username.trim().toLowerCase().replace(/^@+/, "")
        : "";
      if (!USERNAME_REGEX.test(username)) {
        return jsonResponse({ error: "Please enter a valid @username." }, 400);
      }

      const otpCode = generateSixDigitOtp();
      const codeHash = await sha256Hex(`${username}:${email}:${otpCode}`);

      const { data: issueData, error: issueErr } = await adminClient.rpc(
        "uchat_issue_password_reset_otp_hash",
        {
          p_username: username,
          p_email: email,
          p_code_hash: codeHash,
        },
      );

      if (issueErr) {
        const msg = issueErr.message || "Unable to issue reset code.";
        const lower = msg.toLowerCase();
        const status = lower.includes("wait") || lower.includes("too many") ? 429 : 400;
        return jsonResponse({ error: msg }, status);
      }

      // Only send email if username + verified email actually matched; always return generic 200 to prevent enumeration
      if (issueData?.matched === true) {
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
            subject: `${otpCode} is your UChat password reset code`,
            htmlContent: buildOtpHtml(otpCode, "reset"),
            textContent: `Your UChat password reset code is ${otpCode}. It expires in 10 minutes. If you didn't request this, ignore this email.`,
          }),
        });

        if (!brevoRes.ok) {
          const errText = await brevoRes.text().catch(() => "");
          console.error("Brevo API error (reset):", brevoRes.status, errText);
          await adminClient.rpc("uchat_cancel_password_reset_otp", {
            p_username: username,
            p_email: email,
            p_code_hash: codeHash,
          });
          return jsonResponse({ error: mapBrevoError(brevoRes.status, errText) }, 502);
        }
      }

      return jsonResponse({
        sent: true,
        email,
        cooldown_seconds: Number(issueData?.cooldown_seconds ?? 60),
        expires_in_seconds: Number(issueData?.expires_in_seconds ?? 600),
        message: "If that username and email match an account, a 6-digit reset code has been sent.",
      });
    }

    // Signup flow: block disposable/temp mails & non-existent domains before consuming Brevo quota
    const domainCheck = await checkEmailDomainAllowed(email);
    if (!domainCheck.ok) {
      return jsonResponse({ error: domainCheck.error }, 400);
    }

    const otpCode = generateSixDigitOtp();
    const codeHash = await sha256Hex(`${email}:${otpCode}`);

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
        htmlContent: buildOtpHtml(otpCode, "signup"),
        textContent: `Your UChat verification code is ${otpCode}. It expires in 10 minutes. Do not share this code with anyone.`,
      }),
    });

    if (!brevoRes.ok) {
      const errText = await brevoRes.text().catch(() => "");
      console.error("Brevo API error:", brevoRes.status, errText);
      await adminClient.rpc("uchat_cancel_signup_otp", {
        p_email: email,
        p_code_hash: codeHash,
      });
      return jsonResponse({ error: mapBrevoError(brevoRes.status, errText) }, 502);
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
