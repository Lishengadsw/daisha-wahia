#!/usr/bin/env sh
# 发布新版本：需要传入版本号，例如 sh release.sh v0.4.0
# 凭据从 git credential manager（系统凭据）读取，不保存在本仓库中。
set -e
VERSION="$1"
if [ -z "$VERSION" ]; then
  echo "用法: sh release.sh v0.4.0"
  exit 1
fi

DIR=$(cd "$(dirname "$0")" && pwd)
cd "$DIR"

NAME="黛莎·瓦希娅 $VERSION"
APK="app/build/outputs/apk/debug/app-debug.apk"
ASSET="daisha-wahia.apk"
UPLOAD_APK="app/build/outputs/$ASSET"
NOTES="RELEASE_NOTES.md"

if [ ! -f "$APK" ]; then
  echo "未找到 APK，请先运行 sh build-apk.sh"
  exit 1
fi

echo "编译 $VERSION ..."
sh build-apk.sh
cp "$APK" "$UPLOAD_APK"

echo "提交并打 tag ..."
git add -A
git commit -m "$NAME" || true
git tag -a "$VERSION" -m "$NAME" || true
git push origin main
git push origin "$VERSION"

echo "创建 Release ..."
python - "$VERSION" "$NAME" <<'PY'
import json, subprocess, sys, urllib.request, urllib.error, pathlib
version, name = sys.argv[1], sys.argv[2]
cred = subprocess.run(['git','credential','fill'], input='protocol=https\nhost=github.com\n\n',
                      text=True, capture_output=True).stdout
token = next((l.split('=',1)[1] for l in cred.splitlines() if l.startswith('password=')), '').strip()
if not token:
    raise SystemExit('未找到 GitHub 凭据，请先运行 git credential approve')
h = {'Authorization':'Bearer '+token, 'User-Agent':'workbuddy-release',
     'Accept':'application/vnd.github+json', 'X-GitHub-Api-Version':'2022-11-28'}
base = 'https://api.github.com/repos/Lishengadsw/daisha-wahia'
notes = pathlib.Path('RELEASE_NOTES.md').read_text(encoding='utf-8')
payload = json.dumps({'tag_name':version,'name':name,'body':notes,
                      'draft':False,'prerelease':False}).encode()
req = urllib.request.Request(base+'/releases', data=payload, method='POST',
                             headers={**h,'Content-Type':'application/json'})
try:
    with urllib.request.urlopen(req, timeout=40) as r:
        release = json.load(r)
except urllib.error.HTTPError as e:
    raise SystemExit('创建 Release 失败: '+e.read().decode()[:300])
apk = pathlib.Path('app/build/outputs/daisha-wahia.apk')
data = apk.read_bytes()
url = release['upload_url'].split('{')[0] + '?name=daisha-wahia.apk'
req = urllib.request.Request(url, data=data, method='POST',
    headers={**h,'Content-Type':'application/vnd.android.package-archive','Content-Length':str(len(data))})
try:
    with urllib.request.urlopen(req, timeout=120) as r:
        asset = json.load(r)
    print('Release:', release['html_url'])
    print('APK:', asset['browser_download_url'])
except urllib.error.HTTPError as e:
    print('APK 上传失败:', e.read().decode()[:300])
PY
