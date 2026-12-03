#!/bin/bash
mkdir -p /tmp/home; export WINEDEBUG=-all HOME=/tmp/home WINEPREFIX=/tmp/home/wine WINEARCH=win32
echo "preverify $*" >> /tmp/preverify.log
a=(); for x in "$@"; do
 if [[ "$x" == *:* || "$x" == /* ]]; then o=; IFS=: read -ra ps <<<"$x"; for p in "${ps[@]}"; do o="$o${o:+;}Z:${p//\//\\}"; done; a+=("$o"); else a+=("$x"); fi; done
exec wine /sdk/preverify.exe "${a[@]}"
