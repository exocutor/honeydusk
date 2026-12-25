# Adds the part that runs shader packs to the classes of a build. build.sh reads this file for the games listed in
# src/packs/games. The library comes from Maven Central once and stays
# in PACKS_LIBRARIES, which is ~/.cache/honeydusk unless it is set.
packs=src/packs
libraries=${PACKS_LIBRARIES:-$HOME/.cache/honeydusk}
mkdir -p "$libraries" "$work/tools" "$work/packs"
jcpp=$libraries/jcpp-1.4.14.jar
# builds may run side by side, so the file comes into its place whole
if [ ! -s "$jcpp" ]; then
    curl -fsSL -o "$jcpp.$$" https://repo1.maven.org/maven2/org/anarres/jcpp/1.4.14/jcpp-1.4.14.jar
    mv "$jcpp.$$" "$jcpp"
fi
echo "e47d785bff4d116bf5223b96aabd57a03498a91bd259b4919ded6c511b47cc8c  $jcpp" | sha256sum --check --quiet
tools="$work/tools:$(find "$FABRIC_LIBRARIES" -name 'asm*.jar' | tr '\n' ':')"
"$JAVA_HOME/bin/javac" -proc:none -d "$work/tools" -cp "$tools" tools/packs/*.java $packs/java/honeydusk/packs/start/GameOpening.java
"$JAVA_HOME/bin/java" -cp "$tools" Relocate "$work/libraries.jar" "$jcpp"
# Fabric Loader carries MixinExtras inside, NeoForge ships it as well.
(cd "$work/tools" && "$JAVA_HOME/bin/jar" --extract --file "$(find "$FABRIC_LIBRARIES" -name "fabric-loader-*.jar" | head -1)" META-INF/jars)
extras=$(find "$work/tools/META-INF/jars" -name "mixinextras-*.jar")
cp -r $packs/java/. "$work/packs/"
cp -r $packs/resources/. "$work/classes/"
cp $packs/README.md $packs/LICENSE-APACHE "$work/classes/honeydusk/packs/"
if [ -d "versions/$game/packs" ]; then
    while read -r file || [ -n "$file" ]; do
        [ -n "$file" ] && rm -f "$work/packs/$file"
    done < "versions/$game/packs/remove"
    find "$work/packs" -name "*.java" -exec sed -i -f "versions/$game/packs/rewrite.sed" {} +
    cp -r "versions/$game/packs/java/." "$work/packs/"
    [ -d "versions/$game/packs/resources" ] && cp -r "versions/$game/packs/resources/." "$work/classes/"
fi
interfaces=tools/packs/game.interfaces
[ -f "versions/$game/packs/game.interfaces" ] && interfaces=versions/$game/packs/game.interfaces
"$JAVA_HOME/bin/java" -cp "$tools" OpenGame "$MINECRAFT_JAR" "$work/classes/honeydusk/packs/game.open" "$interfaces" "$work/game.jar"
"$JAVA_HOME/bin/javac" --release "$release" -proc:none -nowarn -Xlint:-options -Xmaxerrs 1000 -d "$work/classes" \
    -cp "$work/game.jar:$work/classes:$work/libraries.jar:$extras:$classpath" $(find "$work/packs" -name '*.java')
(cd "$work/classes" && "$JAVA_HOME/bin/jar" --extract --file ../libraries.jar && rm -rf META-INF/MANIFEST.MF)
# Every class in the package of the mixins is one.
(cd "$work/classes/honeydusk/packs/iris/mixin" && find . -name '*.class' ! -name '*$*' | sed 's|^\./||; s|\.class$||; s|/|.|g' | sort) \
    > "$work/classes/honeydusk/packs/mixins"
notice="Shader packs run through a fork of Iris, which is unstable and neither made nor supported by the Iris team."
for file in fabric.mod.json META-INF/neoforge.mods.toml; do
    [ -f "$work/classes/$file" ] && sed -i "/^ *\"\?description\"\? *[:=]/s/\.\"/. $notice\"/" "$work/classes/$file"
done
[ -f "$work/classes/fabric.mod.json" ] && sed -i 's/"mixins": \["honeydusk.mixins.json"\]/"mixins": ["honeydusk.mixins.json", "honeydusk.packs.mixins.json"]/' "$work/classes/fabric.mod.json"
sed -i '0,/^config = "honeydusk.mixins.json"/s//config = "honeydusk.mixins.json"\n\n[[mixins]]\nconfig = "honeydusk.packs.mixins.json"/' "$work/classes/META-INF/neoforge.mods.toml"
