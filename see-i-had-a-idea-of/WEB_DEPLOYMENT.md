# Webvex web deployment

## GitHub Pages

Push this repository to GitHub with the `main` branch. The workflow in `.github/workflows/deploy-web.yml` publishes the static dashboard from `web/` to GitHub Pages.

## Render API

Create a new Web Service in Render from the repository, or use `render.yaml`. Set `WEB_ORIGIN` to the exact GitHub Pages origin. The API currently exposes only `/health` and `/api/v1`; authentication, database access, and evidence endpoints must be implemented before production use.

Never commit passwords, API tokens, private keys, or camera/location evidence. Configure secrets in Render's environment settings.
