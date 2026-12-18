# Prompt for the homelab session

Paste everything below the line into a Claude Code session started on the homelab machine (the one with `kubectl`, `vault`, `docker`, root access and the Caddy and WireGuard setup).

---

You are deploying a finished student project, CoachBook, to my homelab. Work step by step, show me the plan and the diff before anything changes, and stop to ask when something is missing. Everything you write (commits, comments, docs) is plain English. Never print a secret value in the chat or in a file; when you need one from me, ask for it and pipe it straight into Vault.

## What is being deployed

CoachBook is a Spring Boot and Thymeleaf app (UAS PG191). Three images and two stateful pods in namespace `apps`:

| Pod | Image | Port | Public name |
|---|---|---|---|
| coachbook-frontend | `ghcr.io/arisros/coachbook-frontend:<sha>` | 8080, NodePort 30700 | https://coachbook-app.arisjirat.com |
| coachbook-backend | `ghcr.io/arisros/coachbook-backend:<sha>` | 8090, NodePort 30701 | https://coachbook-api.arisjirat.com |
| coachbook-mockpay | `ghcr.io/arisros/coachbook-mockpay:<sha>` | 8095, NodePort 30702 | https://coachbook-pay.arisjirat.com |
| coachbook-mysql | `mysql:8.4` | 3306, ClusterIP | none |

Sources:
- App repo: `github.com/arisros/coachbook-app` (public, branch `main`). Its workflow `.github/workflows/build.yml` runs the tests, pushes the three images tagged with the 7 character commit sha, and then rewrites the image tags in `homelab-platform/apps/coachbook/overlays/production/kustomization.yaml` using the repository secret `GITOPS_TOKEN`.
- Platform repo: `github.com/arisros/homelab-platform`. The manifests are on the branch **`feat/coachbook`** (not merged): `apps/coachbook/` (base, overlay, `DEPLOY.md`), `argocd/applications/apps/coachbook.yaml`, and new blocks in `vps/caddy/Caddyfile` and `vps/caddy/Caddyfile.homelab`, plus three rows in `CLAUDE.md`. Read `apps/coachbook/DEPLOY.md` first; it is the source of truth for the steps below.

## Rules

1. Read `CLAUDE.md`, `docs/deployment/app-deployment-guide.md` and `apps/coachbook/DEPLOY.md` of the platform repo before acting.
2. Do not push to `master`, change the VPS, or touch DNS, Vault, the firewall or Caddy before I have said yes to that specific step.
3. Do not touch any other app. Ports 30700, 30701 and 30702 are meant to be free: verify with `kubectl get svc -A -o wide | grep -E '3070[0-2]'` and `ss -ltn | grep -E ':3070[0-2]'`.
4. Secrets only in Vault, path `secret/apps/coachbook`. Check keys by name (`vault kv get -format=json secret/apps/coachbook | jq '.data.data | keys'`), never print values.
5. Images are pinned by sha, never `latest`.

## Steps

### 1. Get the branch and review it
```sh
cd <homelab-platform checkout>
git fetch origin
git diff --stat origin/master...origin/feat/coachbook
git diff origin/master...origin/feat/coachbook -- vps CLAUDE.md argocd
```
If `origin/feat/coachbook` does not exist, ask me to run `git push origin feat/coachbook` from my laptop. Summarise the diff for me in a few lines and check it against the conventions in `CLAUDE.md` (labels, probes, resource limits, no `latest`). Render it: `kubectl kustomize apps/coachbook/overlays/production | grep -E '^kind:|image:'`.

### 2. Confirm the images exist
```sh
gh run list --repo arisros/coachbook-app --limit 5
gh run view <id> --repo arisros/coachbook-app
```
All three `images` jobs must be green. The `deploy` job needs the repository secret `GITOPS_TOKEN`; if it failed on the checkout, ask me for a token that can push to `arisros/homelab-platform` and set it with `gh secret set GITOPS_TOKEN --repo arisros/coachbook` (I paste the value; you do not echo it), then re-run the workflow. If you prefer, set the tags by hand in the overlay on the deploy branch: `kustomize edit set image ghcr.io/arisros/coachbook-backend=ghcr.io/arisros/coachbook-backend:<sha>` for the three images.

Check the cluster can pull them: the Deployments use the pull secret `ghcr-pull` in namespace `apps`. `kubectl -n apps get secret ghcr-pull`. Test one pull with `docker pull ghcr.io/arisros/coachbook-backend:<sha>` if you have a login.

### 3. Vault secret (ask me first)
Generate the random values yourself and ask me for the three I own:

```sh
vault kv put secret/apps/coachbook \
  jwt-secret="$(openssl rand -base64 48)" \
  webhook-secret="$(openssl rand -base64 48)" \
  mockpay-server-key="$(openssl rand -hex 24)" \
  mysql-root-password="$(openssl rand -hex 16)" \
  mysql-password="$(openssl rand -hex 16)" \
  google-client-id="<ask me>" \
  google-client-secret="<ask me>" \
  admin-emails="<ask me: my Google addresses, comma separated>"
```
If the secret already exists, do not overwrite it: use `vault kv patch`. Verify the key names afterwards. `jwt-secret` and `webhook-secret` must be at least 32 bytes or the apps refuse to start.

### 4. Network, one port at a time (ask before each)
For 30700 (`coachbook-app.arisjirat.com`), 30701 (`coachbook-api.arisjirat.com`) and 30702 (`coachbook-pay.arisjirat.com`): homelab Caddy block, the `wg0` firewall rule, VPS Caddy block, Cloudflare A record (proxied, to the VPS IP). Either use `scripts/deploy-app.sh coachbook <domain> <port>` or apply the blocks already written in `vps/caddy/Caddyfile.homelab` and `vps/caddy/Caddyfile` (the VPS file is normally deployed by the `vps-deploy` workflow). Keep `trusted_proxies 10.10.0.2/32` on the homelab blocks: the frontend needs `X-Forwarded-Proto: https` to build correct redirects. Run `caddy validate` before every reload, and show me the diff first.

### 5. Merge and let ArgoCD sync (ask first)
Merge `feat/coachbook` into `master` (the app-of-apps root registers `argocd/applications/apps/coachbook.yaml`). Then:
```sh
kubectl -n argocd get app coachbook
kubectl -n apps get pods -l team=arisjirat | grep coachbook
kubectl -n apps logs deploy/coachbook-backend --tail=80 | grep -E 'Started|Flyway|Migrating|ERROR'
```
Expected: mysql Ready first, then the backend (Flyway applies V1 to V4 and the repeatable seed; about 40 seconds), then frontend and mockpay.

### 6. Smoke tests
```sh
curl -s https://coachbook-api.arisjirat.com/actuator/health            # {"status":"UP"}
curl -s -o /dev/null -w '%{http_code}\n' https://coachbook-api.arisjirat.com/sport/getAll     # 401, no token
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://coachbook-api.arisjirat.com/payment/webhook -d '{}' -H 'Content-Type: application/json'   # 401, unsigned
curl -s -o /dev/null -w '%{http_code}\n' https://coachbook-app.arisjirat.com/                    # 200
curl -s -o /dev/null -w '%{http_code}\n' https://coachbook-app.arisjirat.com/paket               # 200
curl -s https://coachbook-app.arisjirat.com/ | grep -oE '[0-9]+ paket, [0-9]+ coach'             # the four sports from the seed
curl -sD - -o /dev/null https://coachbook-app.arisjirat.com/admin | grep -i '^location'          # https://coachbook-app.arisjirat.com/login
curl -sD - -o /dev/null https://coachbook-app.arisjirat.com/oauth2/authorization/google | grep -io 'redirect_uri=[^&]*'   # https%3A%2F%2Fcoachbook-app.arisjirat.com%2Flogin%2Foauth2%2Fcode%2Fgoogle
curl -s https://coachbook-pay.arisjirat.com/ | grep -o dimatikan                            # charge list is off
```
Then ask me to do the browser part, because it needs my Google account: open the site, log in with Google in customer mode, open Paket, book a package for a weekday in the future, pay on the MockPay page, and confirm the booking turns "Terkonfirmasi". After that check `kubectl -n apps logs deploy/coachbook-backend | grep -E 'APPLIED|email to'`.

### 7. Report
Give me: the commit sha running, pod status and memory (`kubectl -n apps top pods | grep coachbook`), anything that deviated from `DEPLOY.md`, and a short list of what I still must do by hand (Google test users, editing one coach's email to my Gmail so coach mode can be shown).

## Known traps

- `ImagePullBackOff`: tags still `initial` (CI has not rewritten them yet), or `ghcr-pull` cannot read the package.
- Backend crash loop right after start: `JWT_SECRET` or `WEBHOOK_SECRET` shorter than 32 bytes, or MySQL not ready yet (it retries; give it a minute).
- Redirect loop or `redirect_uri_mismatch` on Google login: the homelab Caddy block is missing `trusted_proxies`, or the Google client lacks `https://coachbook-app.arisjirat.com/login/oauth2/code/google`, or my account is not a test user while the consent screen is in Testing.
- Booking works but the payment never confirms: the backend cannot reach `http://coachbook-mockpay:8095` or mockpay cannot reach `http://coachbook-backend:8090/payment/webhook`; check both services with `kubectl -n apps get endpoints`.
- mockpay forgets open charges when its pod restarts (in memory by design). A restart in the middle of a demo means booking again.

## Rollback

`kubectl -n argocd delete app coachbook` removes the pods but keeps the PVCs. To remove everything: delete the PVC `coachbook-mysql`, the Vault secret, the three Caddy blocks and DNS records, and revert the merge on `master`.
