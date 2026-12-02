"""The Terralith + Tectonic port: renaming, field renames, types, column caches, modifiers, preset, names."""
from __future__ import annotations

import json
import tempfile
import unittest
import zipfile
from pathlib import Path

import port_terrain as port


def write(root: Path, path: str, value) -> None:
    file = root / path
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(value), encoding='utf-8')


def read(root: Path, path: str):
    return json.loads((root / path).read_text(encoding='utf-8'))


class PortTest(unittest.TestCase):

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        base = Path(self.temp.name)
        self.assets, self.out = base / 'assets', base / 'out'
        terralith = self.assets / port.TERRALITH / '_extracted/data'
        tectonic = self.assets / port.TECTONIC / '_extracted/resourcepacks/tectonic'
        rule = {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:temperature'}}
        write(terralith, 'minecraft/dimension/overworld.json', {
            'neoforge:conditions': [], 'type': 'minecraft:overworld', 'generator': {
                'type': 'minecraft:noise', 'settings': 'minecraft:overworld', 'biome_source': {
                    'type': 'minecraft:multi_noise', 'biomes': [{'biome': 'terralith:dunes', 'parameters': {}},
                                                               {'biome': 'minecraft:plains', 'parameters': {}}]}}})
        write(terralith, 'minecraft/worldgen/noise_settings/overworld.json', {'surface_rule': rule})
        write(terralith, 'terralith/worldgen/biome/dunes.json',
              {'features': [['minecraft:disk_sand', 'terralith:dunes/rock']], 'carvers': ['minecraft:canyon']})
        write(terralith, 'minecraft/worldgen/biome/plains.json', {'features': [['minecraft:disk_sand']]})
        write(terralith, 'minecraft/worldgen/placed_feature/disk_sand.json',
              {'feature': 'minecraft:disk_sand', 'placement': []})
        write(terralith, 'terralith/worldgen/placed_feature/dunes/rock.json',
              {'feature': 'minecraft:forest_rock', 'placement': []})
        write(terralith, 'terralith/worldgen/structure/tower.json', {'type': 'minecraft:jigsaw'})
        write(terralith, 'minecraft/tags/worldgen/biome/is_overworld.json',
              {'values': ['terralith:dunes', 'terralith:gone']})
        write(terralith, 'minecraft/worldgen/configured_carver/canyon.json', {'type': 'minecraft:canyon'})
        write(tectonic / 'data', 'tectonic/worldgen/density_function/__constants/ocean_offset.json',
              {'type': 'tectonic:config_constant', 'key': 'ocean_offset'})
        write(tectonic / 'data', 'tectonic/worldgen/density_function/noise/erosion.json', {'type': 'minecraft:add'})
        write(tectonic / 'data', 'tectonic/worldgen/density_function/temperature.json', {
            'type': 'minecraft:flat_cache',
            'argument': {'type': 'minecraft:shifted_noise', 'noise': 'minecraft:temperature'}})
        write(tectonic / 'data', 'tectonic/lithostitched/worldgen_modifier/lanterns.json', {
            'predicate': {'type': 'tectonic:config', 'key': 'river_lanterns'}, 'type': 'lithostitched:add_features',
            'biomes': '#minecraft:is_overworld', 'features': 'tectonic:lanterns', 'step': 'vegetal_decoration'})
        write(tectonic / 'data', 'tectonic/lithostitched/worldgen_modifier/ice.json', {
            'predicate': {'type': 'tectonic:config', 'key': 'river_ice'}, 'type': 'lithostitched:add_features',
            'biomes': '#c:is_snowy', 'features': 'tectonic:ice', 'step': 'vegetal_decoration'})
        write(tectonic / 'data', 'tectonic/worldgen/placed_feature/lanterns.json', {'feature': 'tectonic:lanterns',
            'placement': [{'type': 'lithostitched:condition', 'condition': {
                'type': 'lithostitched:sample_density', 'density_function': 'tectonic:noise/erosion',
                'min_inclusive': 1, 'max_inclusive': 1}}, {'type': 'lithostitched:noise_slope', 'slope': 3}]})
        write(tectonic / 'overlay.terratonic/data', 'minecraft/worldgen/noise_settings/overworld.json', {
            'surface_rule': {'old': True}, 'noise_router': {
                'continents': 'tectonic:__constants/ocean_offset', 'erosion': 'tectonic:noise/erosion',
                'temperature': 'tectonic:temperature', 'final_density': 'tectonic:caves',
                'preliminary_surface_level': 'minecraft:gone'}})
        write(terralith, 'minecraft/worldgen/noise/temperature.json', {'firstOctave': -9})
        lang = self.assets / port.TERRALITH / '_extracted/assets/terralith/lang/zh_cn.json'
        write(lang.parent, 'zh_cn.json', {'biome.terralith.dunes': '沙丘'})
        write(terralith, 'terralith/worldgen/placed_feature/sakura/birch.json',
              {'feature': 'terralith:sakura/birch', 'placement': [{'type': 'minecraft:count'}]})
        write(terralith, 'terralith/worldgen/biome/sakura.json', {'features': [['terralith:sakura/birch']]})
        write(terralith, 'minecraft/tags/block/nylium.json', {'values': ['moss_block', 'terralith:gone']})
        write(terralith, 'minecraft/wolf_variant/ashen.json', {'biomes': '#c:has_wolf_variant/ashen'})
        write(tectonic / 'data', 'minecraft/worldgen/noise/badlands_surface.json', {'firstOctave': -7})
        write(terralith, 'minecraft/worldgen/noise/spaghetti_2d_thickness.json', {'firstOctave': -11})
        write(tectonic / 'data', 'tectonic/worldgen/density_function/caves.json',
              {'type': 'minecraft:add', 'argument1': 'minecraft:overworld/caves/spaghetti_2d',
               'argument2': 'tectonic:temperature'})
        overworld = read(terralith, 'minecraft/dimension/overworld.json')
        overworld['generator']['biome_source']['biomes'] += [{'biome': 'minecraft:ocean', 'parameters': {}},
                                                              {'biome': 'minecraft:river', 'parameters': {}},
                                                              {'biome': 'terralith:sakura', 'parameters': {}}]
        write(terralith, 'minecraft/dimension/overworld.json', overworld)
        self.jar = base / 'vanilla.jar'
        with zipfile.ZipFile(self.jar, 'w') as jar:
            jar.writestr('data/minecraft/worldgen/density_function/overworld/caves/spaghetti_2d.json',
                         json.dumps({'type': 'minecraft:noise', 'noise': 'minecraft:spaghetti_2d_thickness'}))
            jar.writestr('data/minecraft/worldgen/density_function/y.json', json.dumps({'type': 'minecraft:y'}))
            jar.writestr('data/minecraft/worldgen/biome/ocean.json',
                         json.dumps({'features': [['minecraft:disk_sand']]}))
            jar.writestr('data/minecraft/worldgen/biome/river.json', json.dumps({'features': [['minecraft:kelp']]}))
        port.port(self.assets, self.out, self.jar)

    def tearDown(self):
        self.temp.cleanup()

    def test_overworld_goes_into_the_default_preset_with_shared_settings(self):
        preset = read(self.out, 'data/minecraft/worldgen/world_preset/normal.json')['dimensions']
        overworld = preset['minecraft:overworld']
        self.assertEqual('minecraft:overworld', overworld['type'])
        self.assertEqual('guworld:terrain', overworld['generator']['settings'])
        self.assertNotIn('neoforge:conditions', overworld)
        self.assertEqual(['guworld:dunes', 'minecraft:plains', 'minecraft:ocean', 'minecraft:river', 'guworld:sakura'],
                         [row['biome'] for row in overworld['generator']['biome_source']['biomes']])
        self.assertEqual('minecraft:nether', preset['minecraft:the_nether']['generator']['settings'])
        self.assertFalse((self.out / 'data/minecraft/dimension').exists())

    def test_settings_take_terralith_surface_rules_and_tectonic_router(self):
        settings = read(self.out, 'data/guworld/worldgen/noise_settings/terrain.json')
        self.assertEqual('minecraft:temperature', settings['surface_rule']['if_true']['type'])
        self.assertEqual('guworld:noise/erosion', settings['noise_router']['erosion'])
        self.assertNotIn('preliminary_surface_level', settings['noise_router'])

    def test_vanilla_features_are_renamed_only_where_a_biome_lists_them(self):
        self.assertEqual([['guworld:disk_sand', 'guworld:dunes/rock']],
                         read(self.out, 'data/guworld/worldgen/biome/dunes.json')['features'])
        self.assertEqual(['guworld:canyon'], read(self.out, 'data/guworld/worldgen/biome/dunes.json')['carvers'])
        self.assertEqual([['guworld:disk_sand']],
                         read(self.out, 'data/minecraft/worldgen/biome/plains.json')['features'])
        self.assertEqual('minecraft:disk_sand',
                         read(self.out, 'data/guworld/worldgen/placed_feature/disk_sand.json')['feature'])
        self.assertEqual('minecraft:forest_rock',
                         read(self.out, 'data/guworld/worldgen/placed_feature/dunes/rock.json')['feature'])

    def test_structures_stay_out_and_tags_lose_missing_entries(self):
        self.assertFalse((self.out / 'data/guworld/worldgen/structure').exists())
        self.assertEqual(['guworld:dunes'],
                         read(self.out, 'data/minecraft/tags/worldgen/biome/is_overworld.json')['values'])

    def test_config_functions_become_shared_knobs_and_columns_get_caches(self):
        knob = read(self.out, 'data/guworld/worldgen/density_function/__constants/ocean_offset.json')
        self.assertEqual({'type': 'guworld:shared', 'argument': {'type': 'guworld:knob', 'key': 'ocean_offset'}},
                         knob)
        temperature = read(self.out, 'data/guworld/worldgen/density_function/temperature.json')['argument']
        self.assertEqual('minecraft:cache_2d', temperature['argument']['type'])
        self.assertEqual('guworld:temperature', temperature['argument']['argument']['noise'])

    def test_default_modifiers_become_biome_modifiers_with_ported_placements(self):
        modifier = read(self.out, 'data/guworld/neoforge/biome_modifier/lanterns.json')
        self.assertEqual({'type': 'neoforge:add_features', 'biomes': '#minecraft:is_overworld',
                          'features': 'guworld:lanterns', 'step': 'vegetal_decoration'}, modifier)
        self.assertFalse((self.out / 'data/guworld/neoforge/biome_modifier/ice.json').exists())
        placement = read(self.out, 'data/guworld/worldgen/placed_feature/lanterns.json')['placement']
        self.assertEqual({'type': 'guworld:sample_density', 'density_function': 'guworld:noise/erosion',
                          'min_inclusive': 1, 'max_inclusive': 1}, placement[0])
        self.assertEqual('guworld:noise_slope', placement[1]['type'])

    def test_vanilla_gaps_are_filled_from_the_data_jar(self):
        caves = read(self.out, 'data/guworld/worldgen/density_function/caves.json')['argument']
        self.assertEqual('guworld:overworld/caves/spaghetti_2d', caves['argument1'])
        self.assertEqual('guworld:spaghetti_2d_thickness', read(
            self.out, 'data/guworld/worldgen/density_function/overworld/caves/spaghetti_2d.json')['argument']['noise'])
        self.assertFalse((self.out / 'data/guworld/worldgen/density_function/y.json').exists())
        self.assertEqual([['guworld:disk_sand']],
                         read(self.out, 'data/minecraft/worldgen/biome/ocean.json')['features'])
        self.assertFalse((self.out / 'data/minecraft/worldgen/biome/river.json').exists())

    def test_read_by_id_noises_tags_variants_and_biome_filters(self):
        self.assertEqual({'firstOctave': -7}, read(self.out, 'data/minecraft/worldgen/noise/badlands_surface.json'))
        self.assertEqual(['moss_block'], read(self.out, 'data/minecraft/tags/block/nylium.json')['values'])
        self.assertTrue((self.out / 'data/minecraft/wolf_variant/ashen.json').exists())
        self.assertEqual({'type': 'minecraft:biome'},
                         read(self.out, 'data/guworld/worldgen/placed_feature/sakura/birch.json')['placement'][-1])

    def test_names_come_from_terralith_chinese(self):
        names = self.out.parent / 'names.json'
        port.write_names(self.assets, ['dunes'], names)
        self.assertEqual({'guworld:dunes': '沙丘'}, json.loads(names.read_text(encoding='utf-8')))


if __name__ == '__main__':
    unittest.main()
