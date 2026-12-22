# Which files belong to the table generator. Sourced by tables.sh and ci/tables.sh.

table_root() {
  case "$1" in
    rust) echo source/rust/src ;;
    java) echo source/java/src/main/java ;;
  esac
}

# The header is the first comment of the file; Java has its package and imports above it.
is_generated() {
  head -n 12 "$1" | grep -qF 'GENERATED FILE: do not edit. Written from `source/ts/src/'
}

files_in() { (cd "$1" && find . -type f | sed 's|^\./||' | LC_ALL=C sort); }

generated_in() {
  files_in "$1" | while IFS= read -r file; do
    if is_generated "$1/$file"; then printf '%s\n' "$file"; fi
  done
}
