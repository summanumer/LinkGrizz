# Manual WhatsApp setup - current guide

App ID and App Secret are now configured on screen for each workspace. The previous
server-file instructions for those values are superseded. Only encryption key
configuration remains server-owned; legacy file settings are optional compatibility.

Follow [META_TEST_NUMBER_SETUP.md](META_TEST_NUMBER_SETUP.md) for the complete flow:
workspace app settings -> add Meta test number -> HTTPS tunnel -> generated callback
and verify token -> Meta Verify and save -> messages subscription -> signed receipt.

Implementation and limits: [reference-based Channels checkpoint](checkpoints/CP07_REFERENCE_CHANNELS.md).
Durable webhook receipt is implemented; Inbox processing and replies are still pending.
