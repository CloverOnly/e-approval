#!/usr/bin/env bash
# Run on yjsv as yj. Only approved Git main commits may be built/deployed.
set -euo pipefail
umask 077

fail() { printf '%s\n' "$1" >&2; exit 1; }

if [[ -n ${SSH_ORIGINAL_COMMAND:-} ]]; then
  [[ $SSH_ORIGINAL_COMMAND =~ ^paperiko-release\ (check|deploy)\ ([0-9a-f]{40})$ ]] || fail 'Unsupported release request.'
  set -- "${BASH_REMATCH[1]}" "${BASH_REMATCH[2]}"
fi
[[ $# -eq 2 && $1 =~ ^(check|deploy)$ && $2 =~ ^[0-9a-f]{40}$ ]] || fail 'Usage: paperiko-release check|deploy <approved-main-sha>'
mode=$1
target=$2
[[ $(hostname) == yjsv && $(id -un) == yj ]] || fail 'Unexpected server or user.'
root="$HOME/paperiko-erp"
repo="$root/source"
[[ -d $repo/.git ]] || fail 'Clone the ERP repository into ~/paperiko-erp/source first.'
exec 9>"$root/.release.lock"
flock -n 9 || fail 'Another ERP release is in progress.'

origin=$(git -C "$repo" remote get-url origin)
case "$origin" in
  https://github.com/CloverOnly/e-approval.git|git@github.com:CloverOnly/e-approval.git) ;;
  *) fail 'Unexpected ERP Git remote.' ;;
esac
[[ $(git -C "$repo" symbolic-ref --short HEAD) == main ]] || fail 'The server repository must be on main.'
[[ -z $(git -C "$repo" status --porcelain --untracked-files=all) ]] || fail 'Server repository has uncommitted changes.'
git -C "$repo" fetch --no-tags origin refs/heads/main
[[ $(git -C "$repo" rev-parse FETCH_HEAD) == "$target" ]] || fail 'Approved SHA is not the current remote main tip.'
previous=''
if [[ -f $root/deployed.sha ]]; then
  read -r previous < "$root/deployed.sha"
  [[ $previous =~ ^[0-9a-f]{40}$ ]] || fail 'Invalid previous release record.'
  git -C "$repo" merge-base --is-ancestor "$previous" "$target" || fail 'Deployment would go outside the previous release history.'
  git -C "$repo" log --oneline "$previous..$target"
fi
export JAVA_HOME="$root/java"
export PATH="$JAVA_HOME/bin:$PATH"
[[ -x $JAVA_HOME/bin/javac ]] || fail 'Install JDK 17, not just JRE, for server-side builds.'
[[ $("$JAVA_HOME/bin/javac" -version 2>&1) =~ ^javac\ 17(\.|$) ]] || fail 'The ERP Java installation must be JDK 17.'
systemctl --user is-active moa.service
systemctl --user is-active moa-tunnel.service
[[ $(podman inspect --format '{{.State.Health.Status}}' paperico-oracle) == healthy ]] || fail 'ERP Oracle container is not healthy.'
printf 'Deployed: %s\nApproved: %s\n' "${previous:-none}" "$target"
[[ $mode == deploy ]] || exit 0

[[ -f $root/.env && $(stat -c %a "$root/.env") == 600 ]] || fail 'Prepare the private server .env (mode 600).'
[[ -d $root/files ]] || fail 'Prepare the persistent attachment directory.'
[[ -f $HOME/.config/systemd/user/paperiko-erp.service ]] || fail 'Install the reviewed ERP user service first.'
[[ ! -e $root/.release-in-progress ]] || fail 'An earlier release was interrupted; review the JAR/DB and resolve before another deployment.'
[[ -f $root/.backup-approved-sha && $(cat "$root/.backup-approved-sha") == "$target" ]] || fail 'Verify a consistent ERP Oracle/files backup and approve this SHA first.'
if [[ -e $root/app.jar && -z $previous ]]; then
  fail 'Existing app.jar has no Git release record; review the existing installation before replacing it.'
fi

# Build an immutable Git archive, separate from both live data and the checkout.
stage=$(mktemp -d "$root/.release.XXXXXXXX")
trap 'rm -rf -- "$stage"' EXIT
git -C "$repo" archive "$target" | tar -x -C "$stage"
(
  cd "$stage"
  bash gradlew --no-daemon --max-workers=2 bootJar
)
artifact="$stage/build/libs/e-approval-0.0.1-SNAPSHOT.jar"
[[ -s $artifact ]] || fail 'Build did not produce the expected executable JAR.'
sha256sum "$artifact"

# Never write into Moa. Preserve the last JAR for a reviewed recovery.
# Flyway may change the schema: do not automatically roll back only the JAR.
install -m 600 "$artifact" "$stage/app.jar.new"
if [[ -f $root/app.jar ]]; then
  install -m 600 "$root/app.jar" "$stage/app.jar.previous"
  mv -f -- "$stage/app.jar.previous" "$root/app.jar.previous"
fi
rm -- "$root/.backup-approved-sha"
printf '%s\n' "$target" > "$root/.release-in-progress"
mv -f -- "$stage/app.jar.new" "$root/app.jar"
if ! systemctl --user enable paperiko-erp.service || ! systemctl --user restart paperiko-erp.service; then
  systemctl --user stop paperiko-erp.service || true
  fail 'ERP failed to start. Review logs and DB schema before recovery.'
fi
healthy=false
for attempt in {1..30}; do
  if [[ $(curl --silent --max-time 5 -o /dev/null -w '%{http_code}' http://127.0.0.1:8081/login || true) == 200 ]]; then
    healthy=true
    break
  fi
  sleep 2
done
if [[ $healthy != true ]]; then
  systemctl --user stop paperiko-erp.service || true
  fail 'ERP health check failed. Previous JAR is retained; DB recovery requires review.'
fi
systemctl --user is-active paperiko-erp.service
systemctl --user is-active moa.service
systemctl --user is-active moa-tunnel.service
printf '%s\n' "$target" > "$stage/deployed.sha"
mv -f -- "$stage/deployed.sha" "$root/deployed.sha"
rm -- "$root/.release-in-progress"
printf 'ERP deployed: %s\n' "$target"
