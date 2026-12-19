# ImageKit Upload Proxy (Cloudflare Workers Free Tier)

> **Security notice:** Because your ImageKit **private key** was pasted in chat, **rotate/regenerate** it in the ImageKit Dashboard (Developer Options → API Keys) before deploying. Never place the private key inside the Android app, `BuildConfig`, `strings.xml`, or Git.

## Setup Steps (Free, no credit card needed for Workers Free plan)

1. Install Wrangler:
   ```bash
   npm install -g wrangler
   wrangler login
   ```
2. Configure secrets from inside `cloudflare-worker/`:
   ```bash
   wrangler secret put IMAGEKIT_PRIVATE_KEY
   wrangler secret put FIREBASE_WEB_API_KEY
   wrangler secret put ADMIN_EMAILS
   ```
   - `IMAGEKIT_PRIVATE_KEY`: Your **newly regenerated** private key from ImageKit.
   - `FIREBASE_WEB_API_KEY`: Your Firebase Web API key (from Firebase Console → Project Settings).
   - `ADMIN_EMAILS`: Comma-separated verified admin emails allowed to delete any public image.
3. Deploy:
   ```bash
   wrangler deploy
   ```
4. Set `IMAGE_WORKER_URL` to the deployed `https://<name>.<subdomain>.workers.dev` URL in your build environment / GitHub Actions Secrets.

## What is protected
- Only verified, non-anonymous Firebase users can upload.
- Only `image/webp`, `image/jpeg`, `image/png` up to 500 KB are accepted.
- Sensitive KYC paths (`id_card`, `selfie`, `license`, `passport`, `/kyc/`) are blocked from ImageKit.
- Only the uploader (via `uid_` tag) or a listed admin can delete an uploaded image.
