"""Port the Tectonic and Terralith world generation data into Gu World, renamed to the guworld namespace.

    python -B tools/port_terrain.py [--assets DIR] [--guworld DIR] [--vanilla JAR]

Reads the extracted mods under ../Assets/RE-mods/terrain (read only, never executed) and rewrites Gu World's
src/ported/resources from scratch, so an upstream upgrade is: extract the new jars, bump the folder names below, rerun.

Layers, lowest first (a later file with the same path wins), as the two mods stack in a real NeoForge pack:
    Terralith 2.6.2 data   Tectonic 3.0.28 data   Tectonic overlay.terratonic (it loads when Terralith is present)
Every other overlay stays out: their config defaults are off (ore_fix, no_carvers, ultrasmooth, jungle pillars) or
they belong to another mod or Minecraft version. Terralith's config modules bake at their defaults, except
custom_structures, which Alex turned off: no structure, structure set, template pool or processor is ported.

What is kept: whatever the overworld dimension reaches (biomes, features, carvers, density functions, noises, the
noise settings, block tags), plus the minecraft: and c: biome tags with their entries trimmed to what exists.
Lithostitched worldgen modifiers: the add_features ones that Tectonic's defaults turn on (underground river lanterns
and lichen; river ice is off) become NeoForge biome modifiers, and the placement modifiers they use become Gu World's
(guworld:noise_slope, guworld:sample_density for lithostitched:condition + sample_density); the rest (the island
remover, height limits, frozen ocean ice) are off by default and stay out.
Terralith's Simplified Chinese biome names go to src/ported/biome_names.json (outside the resources, read by Gu
World's language datagen), keyed by the ported biome id.

Renaming, so no terralith: or tectonic: id is left:
    terralith:X, tectonic:X                       -> guworld:X (a clash between the two fails the run)
    minecraft:X density functions, noises         -> guworld:X (Terralith and Tectonic override them)
    minecraft:overworld noise settings            -> guworld:terrain (shared by every surface dimension)
    minecraft:X placed/configured features, carvers -> guworld:X, rewritten only where a biome lists them and where a
                                                     placed feature names its configured feature (elsewhere the same
                                                     string can be a feature type)
    minecraft:X biomes, minecraft: and c: tags, wolf variants stay where they are (中州 overrides), and so do the
    two badlands noises Tectonic overrides (badlands_pillar_roof, badlands_surface): vanilla SurfaceSystem reads them
    by id, so they are global overrides as in the real pack
Vanilla's own data (the Minecraft data jar, --vanilla) fills two gaps the renaming would leave: vanilla density
functions that read an overridden function or noise become guworld: copies, and vanilla biomes of the overworld that
list an overridden feature or carver are written back with those renamed (see pull_vanilla). Four Terralith placed
features get the biome filter they lack (BIOME_FILTERED); every minecraft: block tag Terralith adds to is kept.
Terralith's overworld dimension becomes the overworld of the default world preset (minecraft:normal) instead: a
datapack dimension would beat every preset (WorldDimensions.bake), so superflat, amplified and large biomes keep
their vanilla overworld.
Tectonic's config functions become Gu World's knob functions (guworld:knob, guworld:knob_noise, guworld:knob_clamp),
which each dimension's Region fills when its RandomState is built; tectonic:invert becomes guworld:invert. Every named
density function is wrapped in guworld:shared so a noise chunk expands it once (see SharedSubtree in Gu World), and
the pure column functions get column caches (see COLUMNS).
"""
from __future__ import annotations

import argparse
import json
import shutil
import sys
import zipfile
from collections import deque
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TERRALITH = 'Terralith_1.21.1_v2.6.2_Neoforge'
TECTONIC = 'tectonic-3.0.28-neoforge-21.1'
OUT = 'src/ported/resources'
NAMES = 'src/ported/biome_names.json'
NS = 'guworld'
MODIFIERS = 'lithostitched/worldgen_modifier'
REGISTRIES = ('dimension', 'worldgen/biome', 'worldgen/configured_carver', 'worldgen/configured_feature',
              'worldgen/density_function', 'worldgen/noise', 'worldgen/noise_settings', 'worldgen/placed_feature',
              'tags/block', 'tags/worldgen/biome', 'wolf_variant', MODIFIERS)
# Overridden vanilla entries whose id string also names a feature or carver type, so they are renamed by field only.
FIELD_RENAMED = ('worldgen/configured_carver', 'worldgen/configured_feature', 'worldgen/placed_feature')
KEPT_VANILLA = ('dimension', 'worldgen/biome', 'tags/block', 'tags/worldgen/biome', 'wolf_variant')
VANILLA_REGISTRIES = ('worldgen/biome', 'worldgen/density_function', 'worldgen/noise')
# Overridden vanilla noises that vanilla code reads by id (SurfaceSystem): renamed they would do nothing, so they stay.
READ_BY_ID = {('minecraft', 'worldgen/noise', 'badlands_pillar_roof'),
              ('minecraft', 'worldgen/noise', 'badlands_surface')}
# Placed features Terralith lists in biomes without the trailing biome filter, so they spill over biome edges.
BIOME_FILTERED = {('terralith', 'worldgen/placed_feature', path) for path in
                  ('sakura/birch', 'sakura/birch_sparse', 'volcano/crater_fixer', 'desert/spires/calcite_tip')}
TYPES = {'tectonic:config_constant': 'knob', 'tectonic:config_noise': 'knob_noise',
         'tectonic:config_clamp': 'knob_clamp', 'tectonic:invert': 'invert',
         'lithostitched:noise_slope': 'noise_slope'}
# Pure column functions (no y anywhere below them): each gets flat_cache(cache_2d(...)), as does the inside of every
# top-level flat_cache. Values do not change; the aquifer's surface probe walks neighbouring columns every 4 blocks and
# without cache_2d recomputes Tectonic's whole shifted noise and spline chain each step (from the old Gu World port,
# where it was a third of the noise fill).
COLUMNS = {'overworld/temperature', 'overworld/vegetation', 'noise/continent/erosion_folded',
           'noise/continent/ridges_folded', 'region/diamond/dune/spline', 'terrain_spline/factor/continents',
           'terrain_spline/factor/islands', 'underground_river/spline/continents', 'underground_river/spline/erosion',
           'overworld/spike/size_spline'}
# Tectonic 3.0.28's defaults for the config tests its worldgen modifiers ask (ConfigState.test).
TESTS = {'river_lanterns': True, 'river_ice': False}
SETTINGS = ('minecraft', 'worldgen/noise_settings', 'overworld')
SETTINGS_ID = f'{NS}:terrain'
# Terralith's zh_cn leaves these in English.
NAME_GAPS = {'biome.terralith.deep_warm_ocean': '暖水深海'}
DROPPED_KEYS = ('neoforge:conditions', 'fabric:load_conditions', 'preliminary_surface_level')

Key = tuple[str, str, str]  # (namespace, registry folder, path)


def layers(assets: Path) -> list[Path]:
    tectonic = assets / TECTONIC / '_extracted/resourcepacks/tectonic'
    return [assets / TERRALITH / '_extracted/data', tectonic / 'data', tectonic / 'overlay.terratonic/data']


def load(roots: list[Path], vanilla: Path | None = None) -> dict[Key, object]:
    """Every kept JSON file of the stacked layers, keyed by (namespace, registry, path); later layers win, except the
    noise settings' surface rule: terratonic's copy is an older Terralith's (icy_spires, no deep_warm_ocean), so the
    surface rule comes from Terralith itself and the rest of the settings (the noise router) from Tectonic. With the
    vanilla data jar, the vanilla entries the renaming reaches join in (see pull_vanilla)."""
    entries = stack(roots)
    entries[SETTINGS]['surface_rule'] = stack(roots[:1])[SETTINGS]['surface_rule']
    if vanilla is not None:
        pull_vanilla(entries, read_vanilla(vanilla))
    return entries


def read_vanilla(jar: Path) -> dict[Key, object]:
    """Minecraft's own biome, density function and noise JSON from its data jar (moddev's client-extra jar)."""
    entries: dict[Key, object] = {}
    with zipfile.ZipFile(jar) as archive:
        for name in archive.namelist():
            for registry in VANILLA_REGISTRIES:
                prefix = f'data/minecraft/{registry}/'
                if name.startswith(prefix) and name.endswith('.json'):
                    entries[('minecraft', registry, name[len(prefix):-len('.json')])] = \
                        json.loads(archive.read(name).decode('utf-8'))
    return entries


def pull_vanilla(entries: dict[Key, object], vanilla: dict[Key, object]) -> None:
    """Adds the vanilla entries the renaming would otherwise cut off: every vanilla density function that reads an
    overridden density function or noise, directly or through another such function (it becomes a guworld: copy, so
    it reads the override, as in the real pack), and every vanilla biome the overworld lists that names an overridden
    placed feature or carver (written back as a minecraft: biome with those renamed, like Terralith's own)."""
    overridden = {f'minecraft:{key[2]}' for key in entries if key[0] == 'minecraft' and key not in READ_BY_ID
                  and key[1] in ('worldgen/density_function', 'worldgen/noise')}
    functions = {key: value for key, value in vanilla.items() if key[1] == 'worldgen/density_function'
                 and key not in entries}
    tainted: set[Key] = set()
    while True:
        found = {key for key, value in functions.items() if key not in tainted
                 and any(text in overridden for text in strings(value))}
        if not found:
            break
        tainted |= found
        overridden |= {f'minecraft:{key[2]}' for key in found}
    for key in tainted:
        entries[key] = functions[key]
    renamed_features = {f'minecraft:{key[2]}' for key in entries if key[0] == 'minecraft'
                        and key[1] in ('worldgen/placed_feature', 'worldgen/configured_carver')}
    table = entries[('minecraft', 'dimension', 'overworld')]['generator']['biome_source']['biomes']
    for biome in {row['biome'] for row in table if row['biome'].startswith('minecraft:')}:
        key = ('minecraft', 'worldgen/biome', biome.split(':', 1)[1])
        if key not in entries and key in vanilla \
                and any(item in renamed_features for item, _ in listed(key, vanilla[key])):
            entries[key] = vanilla[key]


def stack(roots: list[Path]) -> dict[Key, object]:
    entries: dict[Key, object] = {}
    for root in roots:
        for file in sorted(root.rglob('*.json')):
            namespace, rest = file.relative_to(root).as_posix().split('/', 1)
            registry = next((r for r in REGISTRIES if rest.startswith(r + '/')), None)
            if registry is None:
                continue
            path = rest[len(registry) + 1:-len('.json')]
            entries[(namespace, registry, path)] = json.loads(file.read_text(encoding='utf-8'))
    return entries


def renamed(key: Key) -> Key:
    namespace, registry, path = key
    if key == SETTINGS:
        return NS, registry, 'terrain'
    if key in READ_BY_ID:
        return key
    if namespace in ('terralith', 'tectonic') or namespace == 'minecraft' and registry not in KEPT_VANILLA:
        return NS, registry, path
    return key


def plan(entries: dict[Key, object]) -> tuple[dict[str, str], dict[str, dict[str, str]]]:
    """(id renames applied to every string but a type, per registry id renames applied only in the fields that
    name that registry: see listed)."""
    everywhere: dict[str, str] = {}
    by_field: dict[str, dict[str, str]] = {registry: {} for registry in FIELD_RENAMED}
    targets: dict[Key, Key] = {}
    for key in entries:
        new = renamed(key)
        if new == key:
            continue
        if new in targets and targets[new] != key:
            sys.exit(f'{key} and {targets[new]} both become {new}')
        targets[new] = key
        old_id, new_id = f'{key[0]}:{key[2]}', f'{new[0]}:{new[2]}'
        if key == SETTINGS:
            continue
        if key[0] == 'minecraft' and key[1] in FIELD_RENAMED:
            by_field[key[1]][old_id] = new_id
        else:
            everywhere[old_id] = new_id
            if key[1].startswith('tags/'):
                everywhere['#' + old_id] = '#' + new_id
    return everywhere, by_field


def strings(value):
    if isinstance(value, str):
        yield value
    elif isinstance(value, list):
        for item in value:
            yield from strings(item)
    elif isinstance(value, dict):
        for item in value.values():
            yield from strings(item)


def listed(key: Key, value) -> set[tuple[str, str]]:
    """(id, registry) of the placed features and carvers a biome lists, or of the configured feature a placed
    feature names."""
    if key[1] == 'worldgen/biome':
        carvers = value.get('carvers', [])
        carvers = [c for step in carvers.values() for c in ([step] if isinstance(step, str) else step)] \
            if isinstance(carvers, dict) else ([carvers] if isinstance(carvers, str) else carvers)
        return {(f, 'worldgen/placed_feature') for step in value.get('features', []) for f in step} \
            | {(c, 'worldgen/configured_carver') for c in carvers}
    if key[1] == 'worldgen/placed_feature' and isinstance(value.get('feature'), str):
        return {(value['feature'], 'worldgen/configured_feature')}
    return set()


def reach(entries: dict[Key, object]) -> set[Key]:
    """Keys reachable from the overworld dimension and the vanilla and common biome tags."""
    by_id: dict[str, list[Key]] = {}
    for key in entries:
        # Rule tests name a block tag without the '#'.
        by_id.setdefault(f'{key[0]}:{key[2]}', []).append(key)
        if key[1].startswith('tags/'):
            by_id.setdefault(f'#{key[0]}:{key[2]}', []).append(key)
    roots = [('minecraft', 'dimension', 'overworld')] + [k for k in entries if k[1] == 'tags/worldgen/biome'
                                                          and k[0] in ('minecraft', 'c')] \
        + [k for k in entries if k[1] == MODIFIERS and is_added(entries[k])] \
        + [k for k in entries if k[0] == 'minecraft' and k[1] in ('tags/block', 'wolf_variant')] \
        + [k for k in READ_BY_ID if k in entries]
    seen = set(roots)
    pending = deque(roots)
    while pending:
        key = pending.popleft()
        value = entries[key]
        fields = listed(key, value)
        for text in strings(value):
            for target in by_id.get(text, ()):
                if target[0] == 'minecraft' and target[1] in FIELD_RENAMED and (text, target[1]) not in fields:
                    continue
                if target not in seen:
                    seen.add(target)
                    pending.append(target)
    return seen


def is_added(modifier) -> bool:
    """Whether a Lithostitched worldgen modifier adds features under Tectonic's default config."""
    predicate = modifier.get('predicate')
    return modifier.get('type') == 'lithostitched:add_features' and (predicate is None
                                                                     or TESTS[predicate['key']])


def biome_modifier(modifier):
    """The NeoForge biome modifier that does what a Lithostitched add_features modifier does."""
    return {'type': 'neoforge:add_features', 'biomes': modifier['biomes'], 'features': modifier['features'],
            'step': modifier['step']}


def rewrite(value, everywhere: dict[str, str]):
    if isinstance(value, str):
        return everywhere.get(value, value)
    if isinstance(value, list):
        return [rewrite(item, everywhere) for item in value]
    if isinstance(value, dict):
        condition = value.get('condition') if value.get('type') == 'lithostitched:condition' else None
        if isinstance(condition, dict) and condition.get('type') == 'lithostitched:sample_density':
            value = {**{k: v for k, v in condition.items() if k != 'type'}, 'type': f'{NS}:sample_density'}
        out = {}
        for name, item in value.items():
            if name in DROPPED_KEYS:
                continue
            if name == 'type' and isinstance(item, str):
                out[name] = f'{NS}:{TYPES[item]}' if item in TYPES else item
            else:
                out[name] = rewrite(item, everywhere)
        return out
    return value


def rename_fields(key: Key, value, by_field: dict[str, dict[str, str]]):
    placed, carver = by_field['worldgen/placed_feature'], by_field['worldgen/configured_carver']
    if key[1] == 'worldgen/biome':
        value['features'] = [[placed.get(f, f) for f in step] for step in value.get('features', [])]
        carvers = value.get('carvers')
        if isinstance(carvers, dict):
            value['carvers'] = {s: carver.get(c, c) if isinstance(c, str) else [carver.get(x, x) for x in c]
                                for s, c in carvers.items()}
        elif isinstance(carvers, list):
            value['carvers'] = [carver.get(c, c) for c in carvers]
    elif key[1] == 'worldgen/placed_feature' and isinstance(value.get('feature'), str):
        configured = by_field['worldgen/configured_feature']
        value['feature'] = configured.get(value['feature'], value['feature'])
    return value


def column_cached(function, column: bool):
    """The function behind flat_cache(cache_2d(...)) when it is a listed column function, the inside of a top-level
    flat_cache wrapped in cache_2d, or the function as it is."""
    grid = lambda inner: {'type': 'minecraft:flat_cache', 'argument': {'type': 'minecraft:cache_2d', 'argument': inner}}
    if column:
        return grid(function)
    inner = function.get('argument')
    if function.get('type') == 'minecraft:flat_cache' and not (isinstance(inner, dict)
                                                                 and inner.get('type') == 'minecraft:cache_2d'):
        return grid(inner)
    return function


def preset(overworld):
    """The default world preset with the ported overworld; the Nether and the End as vanilla writes them."""
    return {'dimensions': {
        'minecraft:overworld': overworld,
        'minecraft:the_nether': {'type': 'minecraft:the_nether', 'generator': {
            'type': 'minecraft:noise', 'settings': 'minecraft:nether',
            'biome_source': {'type': 'minecraft:multi_noise', 'preset': 'minecraft:nether'}}},
        'minecraft:the_end': {'type': 'minecraft:the_end', 'generator': {
            'type': 'minecraft:noise', 'settings': 'minecraft:end', 'biome_source': {'type': 'minecraft:the_end'}}}}}


def trim_tag(value, existing: set[str]):
    kept = []
    for entry in value.get('values', []):
        name = entry['id'] if isinstance(entry, dict) else entry
        if ':' not in name or name.startswith('minecraft:') or name.startswith('#minecraft:') \
                or name.startswith('#c:') or name in existing:
            kept.append(entry)
    return {'replace': value.get('replace', False), 'values': kept}


def clear(out: Path) -> None:
    """Deletes every file under out, then the folders that empty out (an IDE watching a folder may keep it)."""
    if not out.exists():
        return
    for file in out.rglob('*'):
        if file.is_file():
            file.unlink()
    for folder in sorted((f for f in out.rglob('*') if f.is_dir()), key=lambda f: len(f.parts), reverse=True):
        shutil.rmtree(folder, ignore_errors=True)


def port(assets: Path, out: Path, vanilla: Path | None = None) -> dict[str, int]:
    entries = load(layers(assets), vanilla)
    everywhere, by_field = plan(entries)
    kept = reach(entries)
    existing = set()
    for key in kept:
        new = renamed(key)
        existing.add(('#' if key[1].startswith('tags/') else '') + f'{new[0]}:{new[2]}')
    clear(out)
    counts: dict[str, int] = {}
    leftovers: set[str] = set()
    for key in sorted(kept):
        value = rename_fields(key, rewrite(entries[key], everywhere), by_field)
        if key[1].startswith('tags/'):
            value = trim_tag(value, existing)
            if not value['values']:
                continue
        if key in BIOME_FILTERED and {'type': 'minecraft:biome'} not in value['placement']:
            value['placement'].append({'type': 'minecraft:biome'})
        if key[1] == 'worldgen/density_function' and isinstance(value, dict):
            value = {'type': f'{NS}:shared', 'argument': column_cached(value, key[2] in COLUMNS)}
        namespace, registry, path = renamed(key)
        if key[1] == MODIFIERS:
            registry, value = 'neoforge/biome_modifier', biome_modifier(value)
        if key[1] == 'dimension':
            value['generator']['settings'] = SETTINGS_ID
            namespace, registry, path, value = 'minecraft', 'worldgen/world_preset', 'normal', preset(value)
        leftovers.update(text for text in strings(value) if text.split(':', 1)[0].lstrip('#')
                         in ('terralith', 'tectonic', 'lithostitched') and not text.startswith('terralith:comment_'))
        file = out / 'data' / namespace / registry / (path + '.json')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n', encoding='utf-8', newline='\n')
        counts[registry] = counts.get(registry, 0) + 1
    if leftovers:
        sys.exit(f'unported references remain: {sorted(leftovers)[:20]}')
    return counts


def write_names(assets: Path, kept: list[str], out: Path) -> None:
    lang = json.loads((assets / TERRALITH / '_extracted/assets/terralith/lang/zh_cn.json').read_text(encoding='utf-8'))
    lang.update(NAME_GAPS)
    names = {f'{NS}:{path}': lang[f"biome.terralith.{path.replace('/', '.')}"] for path in sorted(kept)}
    out.write_text(json.dumps(names, indent=2, ensure_ascii=False) + '\n', encoding='utf-8', newline='\n')


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('--assets', type=Path, default=ROOT.parent / 'Assets/RE-mods/terrain')
    parser.add_argument('--guworld', type=Path, default=ROOT.parent / 'mcmod-guworld')
    parser.add_argument('--vanilla', type=Path, help='Minecraft data jar (default: moddev client-extra in Gu World)')
    args = parser.parse_args(argv)
    vanilla = args.vanilla or next(iter(sorted((args.guworld / 'build/moddev/artifacts').glob(
        '*-client-extra-aka-minecraft-resources.jar'))), None)
    if vanilla is None or not vanilla.exists():
        sys.exit('no Minecraft data jar: build Gu World once (gradlew.bat build) or pass --vanilla')
    counts = port(args.assets, args.guworld / OUT, vanilla)
    biomes = args.guworld / OUT / 'data' / NS / 'worldgen/biome'
    write_names(args.assets, [f.relative_to(biomes).with_suffix('').as_posix() for f in biomes.rglob('*.json')],
                args.guworld / NAMES)
    for registry, count in sorted(counts.items()):
        print(f'{count:5d}  {registry}')
    print(f'{sum(counts.values()):5d}  files in {args.guworld / OUT}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
