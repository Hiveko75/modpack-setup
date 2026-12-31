#!/usr/bin/env bash
# Run from the repository root in GitHub Actions. No packaging or publishing.
set -euo pipefail
project=Hiveko75_modpack-setup
output="$PWD/build/sonar"
targets=(1.21.1 1.21.11 26.1.2 26.2 26.3 26.4)

module() {
    local name=$1 folder=$2 version=$3 java=25
    local build="$output/$version"
    [[ $version == 1.* ]] && java=21
    local home="JAVA_HOME_${java}_X64"
    modules+=("$name")
    cat <<EOF
$name.sonar.projectBaseDir=$folder
$name.sonar.sources=.
$name.sonar.java.source=$java
$name.sonar.java.jdkHome=${!home}
$name.sonar.java.binaries=$build/main
$name.sonar.java.libraries=$(cat "$build/libraries")
$name.sonar.coverage.jacoco.xmlReportPaths=$build/jacoco.xml
EOF
}

configure() {
    local mc folder file relative
    local -a modules=()
    for mc in "${targets[@]}"; do
        echo "::group::Minecraft $mc"
        # Only results of this run count. analysisCoverage runs the tests, and fails without a complete result of every one.
        rm -rf "${output:?}/$mc"
        local -a args=(-I "$PWD/.github/sonar/bytecode.gradle" "-PanalysisTarget=$mc" analysisBytecode analysisCoverage)
        if [[ $mc == 1.* ]]; then
            ./gradlew -p "mc$mc" "${args[@]}"
        else
            bash .github/mc-gradle.sh "$mc" "-Pmc=$mc" "${args[@]}"
        fi
        for file in libraries test-libraries jacoco.xml lines; do
            [[ -s "$output/$mc/$file" ]] || { echo "Missing $file for $mc"; exit 1; }
        done
        for folder in src/main platform/mc26 "platform/mc$mc"; do
            local -a sources=()
            mapfile -t sources < <(git ls-files "$folder/java/*.java")
            (( ${#sources[@]} > 0 )) || { echo "Empty source root $folder"; exit 1; }
            for file in "${sources[@]}"; do
                relative=${file#"$folder/java/"}
                [[ -f "$output/$mc/main/${relative%.java}.class" ]] || { echo "Missing $mc class for $file"; exit 1; }
            done
        done
        echo "::endgroup::"
    done
    {
        echo "sonar.projectKey=$project"
        echo "sonar.organization=hiveko75"
        echo "sonar.sourceEncoding=UTF-8"
        echo "sonar.sources=.github"
        echo "sonar.java.source=25"
        echo "sonar.java.binaries=$output/26.4/main"
        # The tests are the same for every version, so they are indexed once too.
        echo "sonar.tests=tests/java"
        echo "sonar.java.jdkHome=$JAVA_HOME_25_X64"
        echo "sonar.java.test.binaries=$output/26.4/test,$output/26.4/main"
        echo "sonar.java.test.libraries=$(cat "$output/26.4/libraries"),$(cat "$output/26.4/test-libraries")"
        # Index each shared file once. 26.3 consumes mc26 without the 26.4 rewrites.
        module common src/main 26.4
        module shared platform/mc26 26.3
        for mc in "${targets[@]}"; do
            module "mc${mc//./_}" "platform/mc$mc" "$mc"
        done
        local IFS=,
        echo "sonar.modules=${modules[*]}"
    } > sonar-project.properties
    latest > "$output/previous"
}

api() {
    curl --fail --silent --show-error --retry 3 --max-time 30 "https://sonarcloud.io/api/$1"
}

# file, lines with code, of these reached by the tests, branches, of these reached: from the reports of this run, by the same source roots as the modules
measured() {
    local mc
    reached src/main 26.4
    reached platform/mc26 26.3
    for mc in "${targets[@]}"; do
        reached "platform/mc$mc" "$mc"
    done
}

reached() {
    git ls-files "$1/java/*.java" | awk -v root="$1/java/" 'BEGIN { FS = OFS = "\t" }
        NR == FNR { tracked[$1]; next }
        (root $1) in tracked { print root $1, $2, $3, $4, $5 }' - "$output/$2/lines"
}

# The same from SonarQube, for one page of its answer
shown() {
    jq -r '.components[] | select(.path | endswith(".java"))
        | [.path, ([.measures[] | select(.metric == "lines_to_cover").value][0]), ([.measures[] | select(.metric == "uncovered_lines").value][0]),
            ([.measures[] | select(.metric == "conditions_to_cover").value][0]), ([.measures[] | select(.metric == "uncovered_conditions").value][0])]
        | select(.[1] != null) | @tsv' | awk 'BEGIN { FS = OFS = "\t" } $2 > 0 { print $1, $2, $2 - $3, $4 + 0, $4 - $5 }'
}

latest() {
    api "project_analyses/search?project=$project&branch=main&ps=1" | jq -ec '.analyses[0]'
}

verify() {
    local analysis previous page result
    previous=$(jq -er '.key' "$output/previous")
    for _ in {1..60}; do
        analysis=$(latest)
        if jq -e --arg old "$previous" --arg sha "$GITHUB_SHA" '.key != $old and .revision == $sha' <<< "$analysis" > /dev/null; then
            break
        fi
        sleep 5
    done
    jq -e --arg old "$previous" --arg sha "$GITHUB_SHA" '.key != $old and .revision == $sha' <<< "$analysis"
    # The tests have to be known as tests, and nothing else.
    git ls-files '*.java' | sed -E 's|^tests/java/|UTS &|; t; s|^|FIL |' | LC_ALL=C sort > "$output/tracked"
    grep -q '^UTS ' "$output/tracked"
    grep -q '^FIL ' "$output/tracked"
    : > "$output/indexed"
    for ((page=1; ; page++)); do
        result=$(api "components/tree?component=$project&branch=main&qualifiers=FIL,UTS&ps=500&p=$page")
        jq -r '.components[] | select(.language == "java") | "\(.qualifier) \(.path)"' <<< "$result" >> "$output/indexed"
        (( page * 500 < $(jq -er '.paging.total' <<< "$result") )) || break
    done
    # The coverage SonarQube shows has to be the one of this run, in every file.
    measured | LC_ALL=C sort > "$output/measured"
    [[ -s "$output/measured" ]]
    : > "$output/shown"
    for ((page=1; ; page++)); do
        result=$(api "measures/component_tree?component=$project&branch=main&metricKeys=lines_to_cover,uncovered_lines,conditions_to_cover,uncovered_conditions&qualifiers=FIL&ps=500&p=$page")
        shown <<< "$result" >> "$output/shown"
        (( page * 500 < $(jq -er '.paging.total' <<< "$result") )) || break
    done
    [[ $(latest | jq -er '.key') == $(jq -er '.key' <<< "$analysis") ]] || exit 1
    LC_ALL=C sort -o "$output/indexed" "$output/indexed"
    diff -u "$output/tracked" "$output/indexed"
    LC_ALL=C sort -o "$output/shown" "$output/shown"
    diff -u "$output/measured" "$output/shown"
    echo "Verified $(wc -l < "$output/indexed") Java files and the coverage of $(wc -l < "$output/shown") for $GITHUB_SHA"
}

case "$1" in
    configure) configure ;;
    verify) verify ;;
    *) exit 2 ;;
esac
