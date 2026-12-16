---
name: bill-vps-deploy
description: Deploy the Bill Spring Boot application to its Docker Hub repository and production VPS when the user requests a build or deploy of this application.
---

# Bill VPS deploy

Use this skill for deploy requests concerning the Bill project (`emmitmeira/bill`). Preserve the repository's existing deployment shape and complete the full workflow below.

## Target details

- Git remote: `origin` (`git@github.com:Emanuelmeira/bill.git`)
- Production branch: `main`
- Docker image: `emmitmeira/bill`
- VPS: `root@161.97.186.85`
- VPS compose directory: `/opt/bill`
- VPS compose file: `/opt/bill/docker-compose.prod.yml`

## Required workflow

1. Inspect the worktree, current branch, remote, project version, and image tag. Keep unrelated user changes; do not reset or discard them.
2. Increment the Maven project version in `pom.xml` for the release unless the user specifies a version. Keep `docker-compose.prod.yml` aligned with that version.
3. Run the production build with `mvn clean package`. This runs the tests and the configured Docker build. Confirm the build succeeds before publishing.
4. Create a descriptive Git commit and push it to `origin main`.
5. Publish both Docker tags:
   - `docker push emmitmeira/bill:<version>`
   - `docker push emmitmeira/bill:latest`
6. SSH to the VPS with `ssh root@161.97.186.85`.
7. In `/opt/bill`, update only the Bill image tag in `docker-compose.prod.yml` to `emmitmeira/bill:<version>`. Preserve the Nginx Proxy Manager, MongoDB, networks, volumes, and environment settings.
8. Run exactly:
   - `docker compose -f docker-compose.prod.yml pull`
   - `docker compose -f docker-compose.prod.yml up -d`
9. Verify with `docker compose -f docker-compose.prod.yml ps` and application logs. Confirm the app container uses the intended version, is `Up`, and Spring Boot reports Tomcat started.

## Operational constraints

- The user explicitly requesting deploy authorizes the Git push, Docker Hub publication, SSH compose update, and compose restart for this Bill deployment.
- Never expose, print, or change production credentials. Do not replace environment-backed credentials with hardcoded values.
- A compose pull may download large MongoDB/Nginx images; wait for completion before judging the deploy.
- If Docker Hub publication fails, stop before running the VPS pull/up and report the exact blocker. Do not deploy an unverified or unavailable tag.
- If the VPS compose still references the previous version, update it before the final pull/up.
- A container being `Up` is not sufficient: verify the startup log reaches `Tomcat started` and `Started BillApplication`.
