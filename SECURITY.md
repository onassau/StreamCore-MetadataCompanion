# Security policy

Report suspected vulnerabilities privately to the repository owner. Never include API keys, IPTV URLs, account credentials, device certificates or private logs in public issues. The companion uses on-device credential storage and user-managed provider tokens. No production provider access in CI. Signing secrets must be scoped to the companion-signing environment; never copy Core's signing key. Public artifact distribution stays disabled until audit and rights review. All workflows require full-length SHA pins, least-privilege tokens and scanned artifacts.
