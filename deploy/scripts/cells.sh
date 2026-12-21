# shellcheck shell=bash
# Helpers for scripts that change the routing control (cells.yaml) or the rule
# switches (transfer-check-rules.properties) in a copy of the config.

# set_slice <cells.yaml> <cell> <slice> <legacy|service>
# Rewrites the file and renames it into place, as an operator's edit would.
set_slice() {
  local file="$1" cell="$2" slice="$3" target="$4" tmp
  tmp="$(mktemp "$(dirname "$file")/.cells.XXXXXX")"
  awk -v cell="$cell" -v slice="$slice" -v target="$target" '
    /^  [^ ]/   { in_cell = ($1 == cell ":") }
    /^    [^ ]/ { in_slices = in_cell && ($1 == "slices:") }
    in_slices && $1 == slice ":" { sub(slice ": .*", slice ": " target); done = 1 }
    { print }
    END { if (!done) { print "set_slice: " cell "/" slice " not found" > "/dev/stderr"; exit 1 } }
  ' "$file" > "$tmp"
  chmod a+r "$tmp"
  mv "$tmp" "$file"
}

# set_rule <transfer-check-rules.properties> <cell> <rule> <on|off>
set_rule() {
  local file="$1" cell="$2" rule="$3" value="$4" tmp
  grep -q "^$cell\.$rule=" "$file" || { echo "set_rule: $cell.$rule not found" >&2; return 1; }
  tmp="$(mktemp "$(dirname "$file")/.rules.XXXXXX")"
  sed "s/^$cell\.$rule=.*/$cell.$rule=$value/" "$file" > "$tmp"
  chmod a+r "$tmp"
  mv "$tmp" "$file"
}
