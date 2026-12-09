# Security

## Check you have the real app
Every release page shows the signing certificate SHA-256 of the official APK. Before installing:

    apksigner verify --print-certs MasterDM.apk

The "certificate SHA-256 digest" must match the release page. In the app, About -> "Is this the real Master DM?" shows the same fingerprint for the installed copy.

## How updates are protected
- The APK is signed with a private key that only exists in the maintainer's GitHub secrets and an offline backup. Android refuses to install an update signed by a different key over an existing install.
- Engine updates are signed with a second private key. The app contains only the matching public key and rejects any engine bundle whose signature does not verify, then also checks the SHA-256 and tests that each engine starts.
- The app never contains or downloads a private key.

## What this does not do
Anyone can modify the open-source code and build their own copy with their own key. That copy will not update from, or pass as, the official one.
Checks inside the app only warn; they never block downloads.

## Report a problem
Open a GitHub issue, or for something sensitive use the repository's "Report a vulnerability" button.
