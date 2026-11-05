#!/usr/bin/env bash
set -euo pipefail

IMAGE="images.mindoo.ru/fitai-backend:latest"

docker build --platform linux/amd64 -t "$IMAGE" .
docker push "$IMAGE"
