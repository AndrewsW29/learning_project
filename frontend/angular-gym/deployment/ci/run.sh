#!/usr/bin/env bash
# Pipeline entry point for this service. Usage: run.sh <build|test|lint|scan|image|tf-plan|tf-apply|config-seed|deploy|rollback> [env]
# Everything runs in containers; nothing is installed on the runner host (Principle VIII).
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../../../.." && pwd)"
# shellcheck source=pipeline.env
source "$HERE/pipeline.env"
# Containers that write into the checkout run as the runner user: files owned by root would block the runner's next git clean/checkout.
# Trivy vulnerability DBs (incl. the large Java DB) persist here, outside the checkout, so they are downloaded once, not every job.
TRIVY_CACHE="${TRIVY_CACHE:-$HOME/.cache/trivy}"
DOCKER_USER="--user $(id -u):$(id -g) -e HOME=/tmp"
SVC_DIR="$ROOT/$SERVICE_DIR"
TAG="${IMAGE_TAG:-${CI_COMMIT_SHA:-${GITHUB_SHA:-local}}}"; TAG="${TAG:0:12}"
# Images live in the private registry on the OpenStack build host (FR-018); stages that only build or test never push.
IMAGE="${REGISTRY_ENDPOINT:-registry.invalid}/bank-$SERVICE_NAME:$TAG"
node_in_container() { docker run --rm $DOCKER_USER -v "$SVC_DIR":/app -w /app "$NODE_IMAGE" sh -c "$*"; }

stage="${1:?stage required}"; env_name="${2:-}"
case "$stage" in
  build) node_in_container "rm -rf node_modules && npm ci && npm run build" ;;
  test)
    docker build -f "$SVC_DIR/deployment/docker/Dockerfile.test" -t angular-gym-test "$SVC_DIR"
    docker run --rm angular-gym-test ;;
  lint)
    # Legacy placeholder folders must not come back (spec 001 FR-012, spec 002 FR-012)
    for legacy in src/app/components src/app/services src/assets/properties; do
      if [ -e "$SVC_DIR/$legacy" ]; then echo "legacy folder present: $legacy" >&2; exit 1; fi
    done
    bash "$ROOT/config/ux-ui/check-screens.sh"
    docker run --rm -i hadolint/hadolint < "$SVC_DIR/deployment/docker/Dockerfile"
    for e in dev; do
      docker run --rm -v "$SVC_DIR/deployment/k8s":/k "$KUBECTL_IMAGE" kustomize "/k/overlays/$e" \
        | docker run --rm -i "$KUBECONFORM_IMAGE" -strict -summary -
    done
    # Private TF_DATA_DIR: the shell runner reuses the checkout, and a :plan job leaves .terraform/ there with the pg state backend saved;
    # `init -backend=false` would then try to connect to it (pq: Could not detect default username). Lint must never touch state.
    tfdata="$(mktemp -d)"; trap 'rm -rf "$tfdata"' EXIT
    tfl() { docker run --rm $DOCKER_USER -v "$SVC_DIR/deployment/terraform":/tf -v "$tfdata":/tfdata -e TF_DATA_DIR=/tfdata -w /tf "$TERRAFORM_IMAGE" "$@"; }
    tfl init -backend=false -input=false
    tfl validate ;;
  scan)
    mkdir -p "$TRIVY_CACHE"
    docker run --rm -v "$TRIVY_CACHE":/root/.cache/trivy -v "$SVC_DIR":/src "$TRIVY_IMAGE" fs --timeout 30m --exit-code 1 --severity HIGH,CRITICAL --scanners vuln,secret /src
    docker build -f "$SVC_DIR/deployment/docker/Dockerfile" -t "$IMAGE" "$SVC_DIR"
    docker run --rm -v "$TRIVY_CACHE":/root/.cache/trivy -v /var/run/docker.sock:/var/run/docker.sock "$TRIVY_IMAGE" image --timeout 30m --exit-code 1 --severity HIGH,CRITICAL --scanners vuln,secret "$IMAGE" ;;
  image)
    : "${BUILD_HOST_IP:?set BUILD_HOST_IP (platform output build_host_ip)}"; : "${REGISTRY_ENDPOINT:?set REGISTRY_ENDPOINT (platform output registry_endpoint)}"
    # Build and push on the OpenStack build host: the Docker CLI talks to its daemon over SSH.
    export DOCKER_HOST="ssh://${BUILD_HOST_USER:-debian}@$BUILD_HOST_IP"   # login user of the build VM image (Debian: debian)
    docker build -f "$SVC_DIR/deployment/docker/Dockerfile" -t "$IMAGE" "$SVC_DIR"
    docker push "$IMAGE" ;;
  config-seed)
    : "${env_name:?config-seed needs dev}"
    # Writes this service's configuration and credentials to OpenStack Barbican from the CI secrets and variables
    # named in deployment/config/keys.yaml. Values are never printed.
    bash "$ROOT/deployment/ci/barbican.sh" seed "$env_name" "$SERVICE_DIR" ;;
  deploy)
    : "${env_name:?deploy needs dev}"; : "${KUBECONFIG_FILE:?set KUBECONFIG_FILE}"; : "${REGISTRY_ENDPOINT:?set REGISTRY_ENDPOINT}"
    kc() { docker run --rm -i -v "$KUBECONFIG_FILE":/kc:ro -e KUBECONFIG=/kc "$KUBECTL_IMAGE" "$@"; }
    # Any failing command below: say which step and which command (the command text, never its expanded secrets), then dump the cluster state.
    step="starting"
    set -E   # let the ERR trap fire for failures inside the kc function too
    trap 'rc=$?; [ "$BASHPID" = "$$" ] || exit $rc; echo "ERROR: deploy of $SERVICE_NAME/$env_name failed (exit $rc) during step \"$step\" at run.sh line $LINENO: $BASH_COMMAND" >&2; KUBECONFIG_FILE="$KUBECONFIG_FILE" KUBECTL_IMAGE="$KUBECTL_IMAGE" WORKLOAD_NAME="$WORKLOAD_NAME" bash "$ROOT/deployment/ci/diagnose.sh" k8s; exit $rc' ERR
    echo "==> deploy $SERVICE_NAME to $env_name: image $IMAGE"
    step="checking the cluster is reachable"; echo "==> $step"; kc version
    step="rendering configuration from Barbican"; echo "==> $step"
    # Configuration and credentials come from OpenStack Barbican (read-only credential), rendered as the ConfigMap
    # <workload>-env and the Secret <workload>-secret. Their hash goes on the pod template, so changed values restart the pods.
    cfg="$(bash "$ROOT/deployment/ci/barbican.sh" render "$env_name" "$SERVICE_DIR" latest)"
    cfg_hash="$(printf %s "$cfg" | sha256sum | cut -c1-12)"
    # the namespace must exist before the rendered ConfigMap and Secret are applied
    step="applying namespace, ConfigMap and Secret"; echo "==> $step (config hash $cfg_hash)"
    kc apply -f - < "$SVC_DIR/deployment/k8s/base/namespace.yaml"
    printf %s "$cfg" | kc apply -f -
    step="applying workload manifests"; echo "==> $step"
    docker run --rm -v "$SVC_DIR/deployment/k8s":/k "$KUBECTL_IMAGE" kustomize "/k/overlays/$env_name" \
      | sed "s#REGISTRY/bank-$SERVICE_NAME#${REGISTRY_ENDPOINT}/bank-$SERVICE_NAME#; s#:SET_BY_CI#:$TAG#; s#bank/config-hash: unset#bank/config-hash: \"$cfg_hash\"#" \
      | kc apply -f -
    step="waiting for rollout of $WORKLOAD_NAME (300s)"; echo "==> $step"
    kc -n bank-challange rollout status "deploy/$WORKLOAD_NAME" --timeout=300s
    # isolation (FR-021): the deny-all, same-namespace, DNS and service policies must all exist
    [ "$(kc -n bank-challange get networkpolicy -o name | wc -l)" -ge 4 ] || { echo "network policies missing in bank-challange" >&2; exit 1; } ;;
  rollback)
    : "${env_name:?rollback needs dev}"; : "${KUBECONFIG_FILE:?set KUBECONFIG_FILE}"
    kc() { docker run --rm -i -v "$KUBECONFIG_FILE":/kc:ro -e KUBECONFIG=/kc "$KUBECTL_IMAGE" "$@"; }
    # Restore the previous configuration together with the previous image: rollout undo alone would keep the new values.
    if prev="$(bash "$ROOT/deployment/ci/barbican.sh" render "$env_name" "$SERVICE_DIR" previous)"; then
      printf %s "$prev" | kc apply -f -
    else
      echo "WARNING: no previous configuration in Barbican; rolling back the image only" >&2
    fi
    kc -n bank-challange rollout undo "deploy/$WORKLOAD_NAME"
    kc -n bank-challange rollout status "deploy/$WORKLOAD_NAME" --timeout=300s ;;
  tf-plan|tf-apply)
    : "${env_name:?tf stages need dev}"
    tfdir="$SVC_DIR/deployment/terraform"
    # State lives in PostgreSQL: database tfstate_<env>, schema <service>_<env>, TLS verify-ca (chain only, host is an IP) with the homelab CA.
    # The conn_str holds no credentials; PGUSER and PGPASSWORD are passed through the environment.
    ca_file="${TFSTATE_CA_FILE:-/usr/local/share/ca-certificates/homelab-ca.crt}"
    # Report every missing CI/CD variable at once (names only, never values). On GitLab, TFVARS_B64 is mapped from <SERVICE>_TFVARS_B64
    # in deployment/ci/gitlab/*.yml; PGUSER/PGPASSWORD from TFSTATE_DB_USER/TFSTATE_DB_PASSWORD.
    missing=""
    for v in TFVARS_B64 PGUSER PGPASSWORD TFSTATE_DB_HOST OS_AUTH_URL OS_AUTH_TYPE OS_REGION_NAME OS_APPLICATION_CREDENTIAL_ID OS_APPLICATION_CREDENTIAL_SECRET TF_VAR_k3s_token; do
      [ -n "${!v:-}" ] || missing="$missing $v"
    done
    [ -r "$ca_file" ] || missing="$missing (CA file $ca_file not readable on this runner)"
    if [ -n "$missing" ]; then
      svc_var="$(printf %s "$SERVICE_NAME" | tr 'a-z-' 'A-Z_')_TFVARS_B64"
      {
        echo "ERROR: missing or empty for environment '$env_name':$missing"
        echo "Create the variables in GitLab (Settings > CI/CD > Variables) with scope '$env_name', protected (protected variables are only passed on protected branches). TFVARS_B64 comes from $svc_var; TFSTATE_DB_HOST is the state server IP address (no DNS in the homelab). See deployment/platform/README.md, \"GitLab CI variables\"."
        if [ "${CI_COMMIT_REF_PROTECTED:-}" = false ]; then echo "This job ran on branch '${CI_COMMIT_REF_NAME:-?}', which is NOT protected, so GitLab passed none of the protected variables. Protect the branch (Settings > Repository > Protected branches); deployment/check-branch-protection.sh checks it."; fi
      } | tee "$ROOT/terraform-plan-$SERVICE_NAME-$env_name.txt" >&2   # the job artifact exists even when the preflight fails (names only, never values)
      exit 1
    fi
    state_host="$TFSTATE_DB_HOST"
    state_conn="postgres://${state_host}:5432/tfstate_${env_name}?sslmode=${TFSTATE_SSLMODE:-verify-ca}&sslrootcert=${ca_file}"
    state_schema="${SERVICE_NAME//-/_}_${env_name}"
    # tfvars is git-ignored; it comes from a CI secret (GitHub: TFVARS_B64, GitLab: <SERVICE>_TFVARS_B64).
    mkdir -p "$tfdir/environments" && printf %s "$TFVARS_B64" | base64 -d > "$tfdir/environments/$env_name.tfvars"
    tf() { docker run --rm $DOCKER_USER --add-host "cloud.homelab.lan:${OS_CATALOG_IP:?set OS_CATALOG_IP (LAN address of the OpenStack API)}" -v "$tfdir":/tf -v "$ca_file":"$ca_file":ro -w /tf -e OS_AUTH_URL -e OS_AUTH_TYPE -e OS_APPLICATION_CREDENTIAL_ID -e OS_APPLICATION_CREDENTIAL_SECRET -e OS_REGION_NAME -e OS_CACERT="$ca_file" -e TF_VAR_k3s_token -e PGUSER -e PGPASSWORD -e TF_LOG "$TERRAFORM_IMAGE" "$@"; }
    tf init -input=false -backend-config="conn_str=$state_conn" -backend-config="schema_name=$state_schema"
    tf plan -input=false -var-file="environments/$env_name.tfvars" -out=plan.tfplan | tee "$ROOT/terraform-plan-$SERVICE_NAME-$env_name.txt"
    rc=0
    if [ "$stage" = tf-apply ]; then echo "==> terraform apply ($SERVICE_NAME, $env_name)"; tf apply -input=false -auto-approve plan.tfplan || rc=$?; fi
    rm -f "$tfdir/environments/$env_name.tfvars"
    if [ "$rc" -ne 0 ]; then
      echo "ERROR: terraform apply failed (exit $rc) for $SERVICE_NAME/$env_name. Terraform only reports the resource state; the OpenStack reason follows. Set the CI variable TF_LOG=DEBUG and retry for the full provider HTTP trace." >&2
      OS_CACERT="$ca_file" bash "$ROOT/deployment/ci/diagnose.sh" openstack
      exit "$rc"
    fi ;;
  *) echo "unknown stage $stage" >&2; exit 2 ;;
esac
