---
name: bill-vps-deploy
description: Deploy the Bill Spring Boot application to the production VPS through the repository's Coolify source-deploy workflow when the user requests a deployment.
---

# Bill VPS deploy

Use this skill only for deployment requests concerning the Bill project (`Emanuelmeira/bill`). The production application is deployed by Coolify from `master`. The old Docker Compose/Nginx Proxy Manager deployment was removed.

## Required workflow

1. Inspect the worktree, current branch, remotes, and recent deployment workflow. Preserve unrelated user changes.
2. Run `mvn test` and confirm all tests pass before publishing changes.
3. Commit the intended changes and push them to `origin master` only when the user has requested deployment.
4. The GitHub Actions workflow `.github/workflows/deploy.yml` runs tests and triggers the configured Coolify webhook for the latest `master` commit. Do not publish Docker Hub images or SSH to modify an old Compose stack.
5. Verify the matching Actions run and Coolify deployment. Check the new Bill container logs for `Tomcat started` and `Started BillApplication` and verify the public HTTPS service responds.

## Operational constraints

- Do not print, commit, or change production secrets. Keep runtime credentials in Coolify.
- If tests fail or the workflow cannot confirm the deployed commit, stop and report the exact blocker. Do not claim deployment success based only on a successful Git push or an `Up` container.
- Deployment targets the `master` branch. Preserve unrelated changes and do not reset the worktree.
