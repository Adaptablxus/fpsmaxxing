#!/usr/bin/env bash
set -euo pipefail

: "${VERSION:?VERSION is required}"
: "${MODRINTH_TOKEN:?MODRINTH_TOKEN is required}"

PROJECT_ID="kA3JYFQu"
FABRIC_JAR="FPSMaxx-${VERSION}-fabric-mc26.3.jar"
NEOFORGE_JAR="FPSMaxx-${VERSION}-neoforge-mc26.3.jar"

for jar in "${FABRIC_JAR}" "${NEOFORGE_JAR}"; do
  if [[ ! -f "${jar}" ]]; then
    echo "Missing ${jar}" >&2
    exit 1
  fi
done

# A project that is still under review returns 404 from the public project
# endpoint even with a valid token, but version uploads are still accepted.
# Attempt the upload so the version is queued and appears automatically once
# the project is approved.
PROJECT_STATUS=$(curl --silent --show-error --output /dev/null --write-out '%{http_code}' \
  "https://api.modrinth.com/v2/project/${PROJECT_ID}" \
  -H "Authorization: Bearer ${MODRINTH_TOKEN}" \
  -H "User-Agent: FPSMaxx-release-workflow")
if [[ "${PROJECT_STATUS}" == "404" ]]; then
  echo "Modrinth project ${PROJECT_ID} is not public yet; uploading the version anyway."
fi

CHANGELOG_FILE="modrinth-changelogs/${VERSION}.md"
if [[ ! -f "${CHANGELOG_FILE}" ]]; then
  echo "Missing ${CHANGELOG_FILE}" >&2
  echo "Add a per-version changelog with a 'How it optimizes' section." >&2
  exit 1
fi
CHANGELOG=$(<"${CHANGELOG_FILE}")
if [[ "${CHANGELOG}" != *"How it optimizes"* ]]; then
  echo "${CHANGELOG_FILE} must contain a 'How it optimizes' section." >&2
  exit 1
fi

upload_version() {
  local loader="$1"
  local jar="$2"
  local name="$3"
  local version_number="$4"
  local dependencies="$5"
  local data="version-${loader}.json"
  local response="version-${loader}-response.json"

  jq -n \
    --arg name "${name}" \
    --arg version_number "${version_number}" \
    --arg changelog "${CHANGELOG}" \
    --arg project_id "${PROJECT_ID}" \
    --argjson dependencies "${dependencies}" \
    --arg loader "${loader}" \
    '{
      name: $name,
      version_number: $version_number,
      changelog: $changelog,
      dependencies: $dependencies,
      game_versions: ["26.3"],
      version_type: "release",
      loaders: [$loader],
      featured: false,
      status: "listed",
      project_id: $project_id,
      file_parts: ["file"],
      primary_file: "file",
      environment: "client_only"
    }' > "${data}"

  local http_code
  http_code=$(curl --silent --show-error --retry 3 --retry-delay 2 \
    --output "${response}" --write-out '%{http_code}' \
    -X POST "https://api.modrinth.com/v2/version" \
    -H "Authorization: Bearer ${MODRINTH_TOKEN}" \
    -H "User-Agent: FPSMaxx-release-workflow" \
    -F "data=<${data};type=application/json" \
    -F "file=@${jar};type=application/java-archive")

  if [[ "${http_code}" != 2* ]]; then
    echo "Modrinth upload failed for ${loader} (HTTP ${http_code}):" >&2
    cat "${response}" >&2
    exit 1
  fi

  echo "Uploaded ${jar} to Modrinth as ${version_number}."
}

upload_version \
  "fabric" \
  "${FABRIC_JAR}" \
  "FPSMaxx ${VERSION} (Fabric 26.3)" \
  "${VERSION}-fabric" \
  '[{"project_id":"P7dR8mSH","dependency_type":"required"},{"project_id":"AANobbMI","dependency_type":"optional"}]'

upload_version \
  "neoforge" \
  "${NEOFORGE_JAR}" \
  "FPSMaxx ${VERSION} (NeoForge 26.3)" \
  "${VERSION}-neoforge" \
  '[{"project_id":"AANobbMI","dependency_type":"optional"}]'
