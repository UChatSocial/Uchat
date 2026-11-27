# UChat Web (WhatsApp Web-Style QR Linked Client)

A standalone static web client for **UChat** that pairs with your UChat Android app using a live QR code or 8-character pairing code—just like WhatsApp Web.

## Quick 3-Step Launch (Free on Vercel / Netlify / Cloudflare Pages)

1. **Update Supabase Schema**
   - Open your **Supabase Dashboard → SQL Editor** and run the latest `supabase_schema.sql` from the repository root.
   - This adds the `qr_link_requests` table and atomic QR pairing / device revocation RPCs (`uchat_web_create_qr`, `uchat_approve_qr_link`, `uchat_web_claim_qr`, `uchat_list_linked_devices`, `uchat_revoke_linked_device`, `uchat_revoke_all_web_devices`).

2. **Configure Your Public Supabase URL & Anon Key**
   - Copy `config.example.js` to `config.js` inside `uchat-web/` and set your `SUPABASE_URL` and public `SUPABASE_ANON_KEY`.
   - *(Or deploy directly without `config.js` and enter them on the first-run setup screen.)*

3. **Deploy `uchat-web/`**
   - **Vercel / Netlify / Cloudflare Pages:** Upload or connect the `uchat-web/` folder as a static site (no build step required; HTTPS is provisioned automatically).
   - Open your deployed URL on your computer, then on your Android phone open **UChat → Settings → Linked Devices → Link a Device (Scan QR)** and scan the QR code (or type the 8-character code).
