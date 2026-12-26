#!/bin/bash
# Builds the Honeydusk mod JAR for one version of the game, one file for Fabric and NeoForge. Needs a JDK 25, that
# version's Minecraft client JAR with its libraries, and the libraries of Fabric Loader and of NeoForge:
#   JAVA_HOME=... MINECRAFT_JAR=... MINECRAFT_LIBRARIES=... FABRIC_LIBRARIES=... NEOFORGE_LIBRARIES=... ./build.sh
# GAME_VERSION names the version to build for. Without it the build is for the version the main sources are written
# against. A folder under versions/ adapts the sources to another version of the game: `remove` lists the source
# files that version has no use for, `rewrite.sed` renames what the game names differently there, `java/` holds
# files that take the place of the main ones, `base` names another version folder to apply first, and `fabric-range`
# and `neoforge-range` hold the game versions the build runs on. A version without `fabric-range` is built for
# NeoForge alone, and `java-release` names the Java release of a version that does not run on Java 25.
# The part that runs shader packs is built for the games listed in src/packs/games, PACKS=0 leaves it out.
set -euo pipefail
cd "$(dirname "$0")"
version=$(grep -m1 '"version"' src/main/resources/fabric.mod.json | sed 's/.*: *"\(.*\)".*/\1/')
game=${GAME_VERSION:-}
release=25
adapt=versions/$game
work=build/work${game:+-$game}
jar=build/honeydusk-$version${game:++mc$game}.jar
rm -rf "$work" "$jar"
mkdir -p "$work/src" "$work/classes"
cp -r src/main/java/. "$work/src/"
cp -r src/main/resources/. "$work/classes/"
# The licence travels with every jar.
cp LICENSE COPYING "$work/classes/"
# Applies one version folder to the sources, after the version it names in `base`, if any.
adapt() {
    [ -f "versions/$1/base" ] && adapt "$(cat "versions/$1/base")"
    while read -r file || [ -n "$file" ]; do
        [ -n "$file" ] && rm -f "$work/src/$file"
    done < "versions/$1/remove"
    find "$work/src" -name '*.java' -exec sed -i -f "versions/$1/rewrite.sed" {} +
    [ -d "versions/$1/java" ] && cp -r "versions/$1/java/." "$work/src/"
    return 0
}
if [ -n "$game" ]; then
    adapt "$game"
    if [ -f "$adapt/fabric-range" ]; then
        sed -i "s/\"minecraft\": \"[^\"]*\"/\"minecraft\": \"$(cat "$adapt/fabric-range")\"/" "$work/classes/fabric.mod.json"
    else
        rm -rf "$work/classes/fabric.mod.json" "$work/src/honeydusk/fabric"
    fi
    if [ -f "$adapt/java-release" ]; then
        release=$(cat "$adapt/java-release")
        sed -i "s/JAVA_25/JAVA_$release/" "$work/classes/honeydusk.mixins.json"
    fi
    sed -i "s/^versionRange = .*/versionRange = \"$(cat "$adapt/neoforge-range")\"/" "$work/classes/META-INF/neoforge.mods.toml"
fi
# MixinExtras lies inside the Fabric loader, NeoForge brings its own.
mkdir -p "$work/tools"
(cd "$work/tools" && "$JAVA_HOME/bin/jar" xf "$(find "$FABRIC_LIBRARIES" -name 'fabric-loader-*.jar' | sort | tail -1)" META-INF/jars)
classpath="$MINECRAFT_JAR:$(find "$work/tools" -name 'mixinextras*.jar'):$(find "$MINECRAFT_LIBRARIES" "$FABRIC_LIBRARIES" "$NEOFORGE_LIBRARIES" -name '*.jar' | tr '\n' ':')"
"$JAVA_HOME/bin/javac" --release "$release" -proc:none -Xlint:-options -d "$work/classes" -cp "$classpath" $(find "$work/src" -name '*.java')
# The mixin list keeps the mixins this build has.
sed -i 's/\r$//' "$work/classes/honeydusk.mixins.json"
for mixin in $(grep -o '^ *"[A-Z][A-Za-z]*",\?$' "$work/classes/honeydusk.mixins.json" | tr -d '", '); do
    [ -f "$work/classes/honeydusk/mixin/$mixin.class" ] || sed -i "/\"$mixin\"/d" "$work/classes/honeydusk.mixins.json"
done
sed -i -z 's/,\(\s*\]\)/\1/' "$work/classes/honeydusk.mixins.json"
if [ "${PACKS:-1}" = 1 ] && grep -qx "${game:-main}" src/packs/games 2>/dev/null; then
    . tools/packs/build.sh
fi
"$JAVA_HOME/bin/jar" --create --file "$jar" -C "$work/classes" .
echo "BUILT $jar"