#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
dotnet run --project "$ROOT/src/dotnet/DirectorioCM/DirectorioCM.csproj" -- "$@"
