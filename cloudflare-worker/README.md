# ImageKit Signed Direct Upload Worker (Cloudflare Workers Free Tier)

> **Security notice:** Because an ImageKit **private key** was pasted in chat earlier, make sure the value stored in `IMAGEKIT_PRIVATE_KEY` is your **newly regenerated/rotated** private key from the ImageKit Dashboard (Developer Options -> API Keys). Never place the private key in the Android app, `BuildConfig`, `strings.xml`, or Git.

Live Worker URL:
`https://image-upload.maa736462.workers.dev`

## Exact Code to Deploy
Copy the full contents of `cloudflare-worker/imagekit-worker.js` into your Cloudflare Worker editor (`image-upload`) and click **Deploy**.

## Variables & Secrets in Cloudflare Dashboard
Go to **Workers & Pages -> `image-upload` -> Settings -> Variables and Secrets**:

| Name | Type | Purpose |
| --- | --- | --- |
| `IMAGEKIT_PRIVATE_KEY` | **Secret** | Newly rotated ImageKit private key |
| `FIREBASE_WEB_API_KEY` | **Secret** | Firebase Project Web API key (Project Settings -> General) |
| `ADMIN_EMAILS` | **Secret** (or Var) | Comma-separated verified admin emails allowed to delete any public image |
| `IMAGEKIT_PUBLIC_KEY` | Variable | Public ImageKit key (`public_...`) required for `POST /auth` signed direct uploads |
| `IMAGEKIT_URL_ENDPOINT` | Variable | `https://ik.imagekit.io/alyemenservices` |

## Verify After Deploying
Open in your browser:
`https://image-upload.maa736462.workers.dev/health`

Expected JSON:
```json
{
  "ok": true,
  "service": "alyemenservices-imagekit-proxy",
  "mode": "signed-direct+proxy",
  "configured": {
    "privateKey": true,
    "publicKey": true,
    "firebaseWebApiKey": true,
    "urlEndpoint": "https://ik.imagekit.io/alyemenservices"
  }
}
```
If `privateKey`, `publicKey`, or `firebaseWebApiKey` is `false`, add the missing entry in Cloudflare Dashboard and redeploy.
