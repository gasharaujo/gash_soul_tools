"""Run a muted 26.3 client in a disposable copy of a CurseForge profile."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
from zipfile import ZipFile


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def libraries_for_windows(libraries, install):
    artifacts = {}
    for lib in libraries:
        rules = lib.get("rules") or []
        allow = not rules
        for rule in rules:
            target = rule.get("os", {})
            if target.get("name", "windows") == "windows" and target.get("arch", "x86_64") in ("x86_64", "amd64"):
                allow = rule["action"] == "allow"
        artifact = lib.get("downloads", {}).get("artifact")
        if allow and artifact:
            coordinate = lib["name"].split(":")
            key = (*coordinate[:2], *coordinate[3:])
            artifacts[key] = install / "libraries" / artifact["path"]
    return list(artifacts.values())


def args_file(path, args):
    path.write_text("\n".join('"' + str(arg).replace("\\", "/").replace('"', '\\"') + '"' for arg in args),
                    encoding="utf-8")
    return "@" + str(path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("profile", choices=("26.1.2", "26.3", "LostLabs"))
    parser.add_argument("--jdk", type=Path, required=True)
    parser.add_argument("--solo", action="store_true")
    parser.add_argument("--language", default="en_us")
    parser.add_argument("--loader", help="Use an already installed NeoForge loader in the temporary profile")
    parser.add_argument("--skip-mark", action="append", default=[], help="Skip a matching profile jar during diagnosis")
    parser.add_argument("--extra-jar", action="append", type=Path, default=[])
    parser.add_argument("--probe-source", type=Path)
    args = parser.parse_args()
    tools = Path(__file__).resolve().parent
    project = tools.parents[1]
    game_port = "26.1.2" if args.profile == "26.1.2" else "26.3"
    port = project / f"neoforge-{game_port}"
    version = (project / "version.properties").read_text(encoding="utf-8").strip().split("=", 1)[1]
    jar = port / f"build/libs/gash_soul_tools-neoforge-{game_port}-{version}.jar"
    curseforge = Path.home() / "curseforge/minecraft"
    instance = curseforge / "Instances" / args.profile
    install = curseforge / "Install"
    versions = install / "versions"
    profile = read(instance / "minecraftinstance.json")
    game_version = profile["gameVersion"]
    loader = args.loader or profile["baseModLoader"]["name"]
    base = read(versions / game_version / (game_version + ".json"))
    neo = read(versions / loader / (loader + ".json"))
    libraries = libraries_for_windows(base["libraries"] + neo["libraries"], install)
    for library in libraries:
        if not library.is_file():
            raise FileNotFoundError(library)

    work = project / "verification"
    work.mkdir(exist_ok=True)
    game = Path(tempfile.mkdtemp(prefix=args.profile + "-client-", dir=work))
    print(game, flush=True)
    mods = game / "mods"
    mods.mkdir()
    if not args.solo:
        for name in ("config", "defaultconfigs", "datapacks", "resourcepacks"):
            if (instance / name).is_dir():
                shutil.copytree(instance / name, game / name)
        for path in (instance / "mods").glob("*.jar"):
            if not path.name.startswith("gash_soul_tools-") and not any(mark in path.name for mark in args.skip_mark):
                shutil.copyfile(path, mods / path.name)
    for extra in args.extra_jar:
        shutil.copyfile(extra, mods / extra.name)
    (game / "config").mkdir(exist_ok=True)
    fml = game / "config/fml.toml"
    if fml.exists():
        import re
        original = fml.read_text(encoding="utf-8")
        fml.write_text(re.sub(r"(?m)^earlyWindowControl\s*=.*$", "earlyWindowControl=false", original),
                       encoding="utf-8")
    else:
        fml.write_text("earlyWindowControl=false\n", encoding="utf-8")
    (game / "options.txt").write_text(
        f"lang:{args.language}\nsoundCategory_master:0.0\nfullscreen:false\npauseOnLostFocus:false\n"
        "renderDistance:4\nsimulationDistance:5\nmaxFps:30\nonboardAccessibility:false\n",
        encoding="utf-8",
    )
    patched = next((port / "build/moddev/artifacts").glob("*-merged.jar"))
    neoforge_version = loader.removeprefix("neoforge-")
    universal = install / f"libraries/net/neoforged/neoforge/{neoforge_version}/neoforge-{neoforge_version}-universal.jar"
    classes = game / "probe-classes"
    classes.mkdir()
    probe_source = args.probe_source or tools / "LostLabsProbe.java"
    if args.probe_source is None and game_port == "26.1.2":
        source = probe_source.read_text(encoding="utf-8").replace("client.gui.screen()", "client.screen")
        source = source.replace("WorldPresets::createTestWorldDimensions", "WorldPresets::createFlatWorldDimensions")
        source = source.replace("client.gameRenderer.mainRenderTarget()", "client.getMainRenderTarget()")
        probe_source = game / "LostLabsProbe.java"
        probe_source.write_text(source, encoding="utf-8")
    compiler = args_file(game / "compiler.args", [
        "-proc:none", "-cp", os.pathsep.join(map(str, [patched, universal, *libraries])),
        "-d", classes, probe_source,
    ])
    subprocess.run([str(args.jdk / "bin/javac.exe"), compiler], check=True)
    with ZipFile(mods / "soultech-client-probe.jar", "w") as probe:
        probe.writestr("META-INF/neoforge.mods.toml", f'''modLoader="javafml"
loaderVersion="[{11 if game_port == '26.1.2' else 12},)"
license="Local verification"
[[mods]]
modId="soultools_probe"
version="1.0.0"
[[dependencies.soultools_probe]]
modId="soultech"
type="required"
versionRange="[1.0.0,)"
ordering="AFTER"
side="CLIENT"
''')
        for cls in classes.rglob("*.class"):
            probe.write(cls, cls.relative_to(classes).as_posix())

    vanilla = versions / game_version / (game_version + ".jar")
    launch = args_file(game / "client.args", [
        "-Xmx5G", "-XX:ActiveProcessorCount=4", "--enable-native-access=ALL-UNNAMED",
        "--add-exports=java.base/jdk.internal.misc=ALL-UNNAMED",
        "--add-opens=java.base/java.lang.invoke=ALL-UNNAMED",
        "--add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming",
        f"-DlibraryDirectory={install / 'libraries'}",
        f"-Dorg.lwjgl.system.SharedLibraryExtractPath={game / 'natives'}",
        "-Dminecraft.launcher.brand=SoulToolsProbe", "-Dminecraft.launcher.version=1.0",
        "-cp", os.pathsep.join(map(str, [*libraries, vanilla])), neo["mainClass"],
        *neo["arguments"]["game"], "--gameDir", game, "--assetsDir", install / "assets",
        "--assetIndex", base["assetIndex"]["id"], "--username", "SoulToolsProbe",
        "--uuid", "20fa1319643e4f11afcabdabdc30a191", "--accessToken", "0",
        "--version", loader, "--width", "800", "--height", "450",
    ])
    env = os.environ | {"SDL_WINDOW_ACTIVATE_WHEN_SHOWN": "0", "SDL_WINDOW_ACTIVATE_WHEN_RAISED": "0"}
    log = game / "console.log"
    try:
        shutil.copyfile(jar, mods / jar.name)
        with log.open("w", encoding="utf-8") as output:
            result = subprocess.run([str(args.jdk / "bin/java.exe"), launch], cwd=game, env=env,
                                    creationflags=subprocess.CREATE_NO_WINDOW, stdout=output,
                                    stderr=subprocess.STDOUT, timeout=420)
        if result.returncode != 0 or "SOULTECH_CLIENT_WORLD_PASSED" not in log.read_text(encoding="utf-8", errors="replace"):
            raise RuntimeError(f"Client probe exited with {result.returncode}; see {log}")
        print("SOULTECH_CLIENT_WORLD_PASSED", flush=True)
    finally:
        (mods / jar.name).unlink(missing_ok=True)


if __name__ == "__main__":
    main()
