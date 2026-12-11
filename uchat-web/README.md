# UChat Web (WhatsApp Web-Style QR Linked Client)

A standalone static web client for **UChat** that pairs with your UChat Android app using a live QR code or 8-character pairing code—just like WhatsApp Web.

## Quick 3-Step Launch (Free on Vercel / Netlify / Cloudflare Pages)

1. **Update Supabase Schema**
   - Open your **Supabase Dashboard → SQL Editor** and run the latest `supabase_schema.sql` from the repository root.
   - This adds the `qr_link_requests` table and atomic QR pairing / device revocation RPCs (`uchat_web_create_qr`, `uchat_approve_qr_link`, `uchat_web_claim_qr`, `uchat_list_linked_devices`, `uchat_revoke_linked_device`, `uchat_revoke_all_web_devices`).

2. **Configure Your Public Supabase URL, Anon Key & R2 Media Gateway**
   - Copy `config.example.js` to `config.js` inside `uchat-web/` and set your `SUPABASE_URL`, public `SUPABASE_ANON_KEY`, and `MEDIA_API_URL` (`https://uchat.verify-uchat.workers.dev`).
   - *(Or deploy directly without `config.js` and enter Supabase details on the first-run setup screen — `MEDIA_API_URL` defaults to your Cloudflare R2 gateway automatically.)*

3. **Deploy `uchat-web/`**
   - **Cloudflare Pages (`uchatsocial.pages.dev`) / Netlify / Vercel:** Upload or connect the `uchat-web/` folder as a static site (no build step required; `_redirects` is included for `/u/<username>`, `/download-apk`, and `/admin-apk`).
   - Open your deployed URL on your computer, then on your Android phone open **UChat → Settings → Linked Devices → Link a Device (Scan QR)** and scan the QR code (or type the 8-character code).

## Public Profile Preview & Admin APK Releases

- **Shared Profile Links:** Opening `https://uchatsocial.pages.dev/u/<username>` shows the user's profile picture, display name (with verified badge if applicable), `@username`, bio, date of joining, an **Open in UChat App** button, and a **Download UChat** button.
- **Direct APK Download Link:** `https://uchatsocial.pages.dev/download-apk` immediately downloads the latest uploaded Android APK (useful for users and payment gateway verification).
- **Admin APK Upload:** Click **Admin APK Upload** on the home page (or open `https://uchatsocial.pages.dev/admin-apk`), sign in with your UChat admin account (`@uchat`), and upload the signed `.apk` file. Every **Download UChat** button and `/download-apk` updates automatically.
