#!/usr/bin/env python3
"""
Parses ivpn/mailx api/internal/transport/api/routes.go (pinned commit 593d037)
and generates:
  1. docs/mailx-api-contract.generated.md
  2. rust/nythe-net/tests/generated_contract.rs

Run with `--check` in CI to fail on any drift between upstream routes.go and Nythe.
"""

from __future__ import annotations

import argparse
import pathlib
import re
import sys
import urllib.request

PINNED_COMMIT = "593d037c72e10a4a191e7106a2f92c2b2422b108"
RAW_ROUTES_URL = (
    f"https://raw.githubusercontent.com/ivpn/mailx/{PINNED_COMMIT}"
    "/api/internal/transport/api/routes.go"
)

# Policy / server-internal routes deliberately excluded from Nythe client calls
EXCLUDED_BY_POLICY: set[tuple[str, str]] = {
    ("POST", "/v1/register"),
    ("POST", "/v1/register/begin"),
    ("POST", "/v1/register/finish"),
    ("PUT", "/v1/rotatepasession"),
    ("POST", "/v1/login/begin"),
    ("POST", "/v1/login/finish"),
    ("PUT", "/v1/sub/update"),
}

INTERNAL_SERVER_ONLY: set[tuple[str, str]] = {
    ("GET", "/readyz"),
    ("POST", "/v1/email"),
    ("POST", "/v1/email/domain/check"),
    ("POST", "/v1/pasession/add"),
    ("POST", "/v1/deactivate-one-click/:alias"),
    ("POST", "/v1/delete-one-click/:alias"),
    ("POST", "/v1/block-email-one-click/:alias"),
    ("POST", "/v1/block-domain-one-click/:alias"),
    ("GET", "/docs/*"),
}

PUBLIC_INCLUDED: set[tuple[str, str]] = {
    ("GET", "/livez"),
    ("GET", "/v1/announcements"),
    ("POST", "/v1/login"),
    ("POST", "/v1/initiatepasswordreset"),
    ("PUT", "/v1/resetpassword"),
    ("POST", "/v1/login/passkey/begin"),
    ("POST", "/v1/login/passkey/finish"),
    ("POST", "/v1/api/authenticate"),
}


def parse_routes(source: str) -> list[tuple[str, str, str]]:
    """Returns sorted list of (METHOD, PATH, SCOPE)."""
    routes: list[tuple[str, str]] = []

    # Fiber healthcheck.New() exposes /livez and /readyz
    if "healthcheck.New()" in source:
        routes.append(("GET", "/livez"))
        routes.append(("GET", "/readyz"))

    # RFC 8058 oneClickRoutes (4 signed POST endpoints; paths from api/internal/model/unsubscribe.go)
    one_click_map = {
        "OneClickDeactivatePath": "/v1/deactivate-one-click/:alias",
        "OneClickDeletePath": "/v1/delete-one-click/:alias",
        "OneClickBlockEmailPath": "/v1/block-email-one-click/:alias",
        "OneClickBlockDomainPath": "/v1/block-domain-one-click/:alias",
    }
    for key, full_path in one_click_map.items():
        if key in source:
            routes.append(("POST", full_path))

    group_prefixes = {
        "h.Server": "",
        "email": "/v1/email",
        "session": "/v1/pasession",
        "api": "/v1/api",
        "v1": "/v1",
        "docs": "/docs",
    }

    pattern = re.compile(
        r"\b(h\.Server|email|session|api|v1|docs)\.(Get|Post|Put|Delete)\(\s*\"([^\"]*)\""
    )
    for match in pattern.finditer(source):
        target, verb, sub = match.groups()
        prefix = group_prefixes[target]
        path = (prefix + sub) if sub else prefix
        routes.append((verb.upper(), path))

    # Deduplicate while preserving deterministic sort
    unique = sorted(set(routes), key=lambda r: (r[1], r[0]))
    classified: list[tuple[str, str, str]] = []
    for method, path in unique:
        key = (method, path)
        if key in INTERNAL_SERVER_ONLY:
            scope = "InternalServerOnly"
        elif key in EXCLUDED_BY_POLICY:
            scope = "ExcludedByPolicy"
        elif key in PUBLIC_INCLUDED:
            scope = "Public"
        elif path.startswith("/v1/api/"):
            scope = "AccessKeySession"
        else:
            scope = "FullSession"
        classified.append((method, path, scope))
    return classified


def render_markdown(routes: list[tuple[str, str, str]]) -> str:
    included = [r for r in routes if r[2] in ("Public", "FullSession", "AccessKeySession")]
    excluded = [r for r in routes if r[2] in ("ExcludedByPolicy", "InternalServerOnly")]
    lines = [
        "# Mailx API Contract (Auto-Generated)",
        "",
        f"- **Source:** `ivpn/mailx` `api/internal/transport/api/routes.go` (`{PINNED_COMMIT}`)",
        f"- **Total Server Routes:** `{len(routes)}`",
        f"- **Included Client Routes:** `{len(included)}` (`Public`: {sum(1 for r in routes if r[2]=='Public')}, `FullSession`: {sum(1 for r in routes if r[2]=='FullSession')}, `AccessKeySession`: {sum(1 for r in routes if r[2]=='AccessKeySession')})",
        f"- **Excluded Routes:** `{len(excluded)}` (`ExcludedByPolicy`: {sum(1 for r in routes if r[2]=='ExcludedByPolicy')}, `InternalServerOnly`: {sum(1 for r in routes if r[2]=='InternalServerOnly')})",
        "",
        "| Method | Path | Nythe `EndpointScope` |",
        "|---|---|---|",
    ]
    for method, path, scope in routes:
        lines.append(f"| `{method}` | `{path}` | `{scope}` |")
    lines.append("")
    return "\n".join(lines)


def render_rust_test(routes: list[tuple[str, str, str]]) -> str:
    entries = []
    for method, path, scope in routes:
        entries.append(f'    ("{method}", "{path}", EndpointScope::{scope}),')
    body = "\n".join(entries)
    return f"""// AUTO-GENERATED by scripts/sync_mailx_contract.py from ivpn/mailx ({PINNED_COMMIT}).
// Do NOT hand-edit; re-run scripts/sync_mailx_contract.py to update.

use nythe_net::endpoints::{{ALL_ROUTES, EndpointScope, find_route}};

#[rustfmt::skip]
const EXPECTED_ROUTES: &[(&str, &str, EndpointScope)] = &[
{body}
];

#[test]
fn mailx_contract_matches_all_108_routes_exactly() {{
    assert_eq!(EXPECTED_ROUTES.len(), 108, "expected 108 ivpn/mailx routes");
    assert_eq!(
        ALL_ROUTES.len(),
        EXPECTED_ROUTES.len(),
        "nythe-net ALL_ROUTES count drifted from ivpn/mailx routes.go"
    );

    let mut included_count = 0usize;
    let mut excluded_count = 0usize;
    for &(method, path, expected_scope) in EXPECTED_ROUTES {{
        let route = find_route(method, path)
            .unwrap_or_else(|| panic!("missing route in nythe-net: {{method}} {{path}}"));
        assert_eq!(
            route.scope, expected_scope,
            "scope mismatch for {{method}} {{path}}"
        );
        if expected_scope.is_client_callable() {{
            included_count += 1;
        }} else {{
            excluded_count += 1;
        }}
    }}

    assert_eq!(
        included_count, 92,
        "expected exactly 92 client-callable routes"
    );
    assert_eq!(
        excluded_count, 16,
        "expected exactly 16 excluded/internal routes"
    );
}}

#[test]
fn nonexistent_bulk_pause_and_empty_trash_are_never_registered() {{
    assert!(find_route("POST", "/v1/aliases/bulk/pause").is_none());
    assert!(find_route("DELETE", "/v1/aliases/trash").is_none());
}}

#[test]
fn access_key_session_blocks_full_session_and_excluded_routes() {{
    let bulk_enable = find_route("POST", "/v1/aliases/bulk/enable").expect("route exists");
    assert!(!bulk_enable.scope.allows_access_key());

    let sub_update = find_route("PUT", "/v1/sub/update").expect("route exists");
    assert!(!sub_update.scope.is_client_callable());
    assert!(!sub_update.scope.allows_full_session());
    assert!(!sub_update.scope.allows_access_key());

    let api_aliases = find_route("GET", "/v1/api/aliases").expect("route exists");
    assert!(api_aliases.scope.allows_access_key());
}}
"""


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--routes-file", type=pathlib.Path, help="Local path to routes.go")
    parser.add_argument("--check", action="store_true", help="Fail if generated files differ")
    args = parser.parse_args()

    repo_root = pathlib.Path(__file__).resolve().parent.parent
    if args.routes_file:
        source = args.routes_file.read_text(encoding="utf-8")
    else:
        with urllib.request.urlopen(RAW_ROUTES_URL, timeout=15) as resp:
            source = resp.read().decode("utf-8")

    routes = parse_routes(source)
    if len(routes) != 108:
        print(f"ERROR: expected 108 routes from routes.go, parsed {len(routes)}", file=sys.stderr)
        return 1

    md_path = repo_root / "docs" / "mailx-api-contract.generated.md"
    rs_path = repo_root / "rust" / "nythe-net" / "tests" / "generated_contract.rs"
    md_content = render_markdown(routes)
    rs_content = render_rust_test(routes)

    if args.check:
        ok = True
        for path, expected in [(md_path, md_content), (rs_path, rs_content)]:
            if not path.exists() or path.read_text(encoding="utf-8") != expected:
                print(f"DRIFT DETECTED: {path}", file=sys.stderr)
                ok = False
        if ok:
            print(f"OK: {len(routes)} routes verified with zero drift.")
            return 0
        return 1

    md_path.parent.mkdir(parents=True, exist_ok=True)
    rs_path.parent.mkdir(parents=True, exist_ok=True)
    md_path.write_text(md_content, encoding="utf-8")
    rs_path.write_text(rs_content, encoding="utf-8")
    print(f"Generated {md_path} and {rs_path} ({len(routes)} routes).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
