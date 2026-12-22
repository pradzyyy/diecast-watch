#!/bin/bash
# usage: release.sh LEVEL [app]  - signs the live files, and the apk too with "app"
set -e; cd "$(dirname "$0")"; mkdir -p release
[ "$2" = app ] && cp Garage.apk release/
cp assets/{extract.js,rules.json,ui.html} release/
python3 - "$1" <<'P'
import json,hashlib,re,sys
h=lambda f:hashlib.sha256(open('release/'+f,'rb').read()).hexdigest()
import subprocess
v=int(re.search(r"versionCode='(\d+)'",subprocess.run(['aapt','dump','badging','release/Garage.apk'],capture_output=True,text=True).stdout).group(1))
json.dump(dict(level=int(sys.argv[1]),needs=5,app=v,apk=h('Garage.apk'),files={f:h(f) for f in('extract.js','rules.json','ui.html')}),open('release/update.json','w'),indent=1)
P
openssl pkcs12 -in key.jks -nocerts -nodes -passin file:key.pass 2>/dev/null | openssl dgst -sha256 -sign /dev/stdin release/update.json | base64 -w0 > release/update.json.sig
keytool -exportcert -rfc -keystore key.jks -storepass "$(cat key.pass)" -alias k 2>/dev/null | openssl x509 -pubkey -noout > /tmp/pub.pem
base64 -d release/update.json.sig > /tmp/s; openssl dgst -sha256 -verify /tmp/pub.pem -signature /tmp/s release/update.json
