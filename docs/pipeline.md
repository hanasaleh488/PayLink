# Pipeline and local deployment

File: `.github/workflows/pipeline.yml`

| Job | When | What it does |
|---|---|---|
| build-and-test | Every push and pull request | Compile, Checkstyle, all tests against PostgreSQL, coverage check (70%), reports as download |
| images | After the tests | Builds both images, starts the whole stack, checks its health |
| deploy | Push to `main` only | On your own machine: builds the images, deploys, checks health, rolls back if unhealthy |

## Set up the local deployment once

1. In GitHub open **Settings, Actions, Runners, New self-hosted runner** and follow the commands on your machine. It needs Docker, `bash` and `curl`. On Windows, use WSL.
2. In **Settings, Secrets and variables, Actions, Variables** add `DEPLOY_LOCALLY` with the value `true`. Without it the deploy job is skipped.
3. Optional: put your own passwords into the environment of the runner. The names are in `.env.example`.

Use a self-hosted runner only with a **private** repository. In a public one, a stranger's pull request could run code on your machine.

## Rollback

- **Automatic:** `scripts/deploy.sh` starts the new version and waits for its health check. If that fails, it starts the previous version again and the job fails.
- **By hand:** `scripts/rollback.sh` goes back to the version before the last successful deployment.
- **Database:** Flyway only goes forward. A migration must therefore still work with the previous version: add a column in one release, remove the old one in a later release.

## Protect the main branch

**Settings, Branches, Add rule** for `main`: require a pull request with one approval, and require the checks `build-and-test` and `images`.
