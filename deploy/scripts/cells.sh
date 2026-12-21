# shellcheck shell=bash
# Helpers for scripts that change the routing control in a copy of cells.yaml.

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
