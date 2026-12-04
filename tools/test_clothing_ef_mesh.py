"""The clothing Epic Fight mesh tool: OBJ cuts, joint weights per region, and the meshes written per outfit."""
from __future__ import annotations

import json
import os
import tempfile
import unittest

import clothing_ef_mesh as mesh

# Blockbench pixels (x, y up, -z front) of each school uniform cube: left limbs on -x, as the project has them.
CUBES = {
    'body_tunic': (-4.55, 4.55, 11.45, 24.55, -2.55, 2.55),
    'body_belt': (-4.65, 4.65, 13.6, 15.9, -2.65, 2.65),
    'body_hem_front': (-4.6, 4.6, 7.4, 12.6, -3.1, 0.1),
    'body_hem_back': (-4.61, 4.61, 7.39, 12.61, -0.11, 3.11),
    'left_outer_sleeve': (-8.65, -3.35, 16.1, 24.4, -2.65, 2.65),
    'left_inner_sleeve': (-8.35, -3.65, 16.65, 24.35, -2.35, 2.35),
    'left_sleeve_bandage': (-8.3, -3.7, 12.7, 17.3, -2.3, 2.3),
    'left_outer_sleeve_slim': (-7.65, -3.35, 16.1, 24.4, -2.65, 2.65),
    'left_inner_sleeve_slim': (-7.35, -3.65, 16.65, 24.35, -2.35, 2.35),
    'left_sleeve_bandage_slim': (-7.3, -3.7, 12.7, 17.3, -2.3, 2.3),
    'right_outer_sleeve': (3.35, 8.65, 16.1, 24.4, -2.65, 2.65),
    'right_inner_sleeve': (3.65, 8.35, 16.65, 24.35, -2.35, 2.35),
    'right_sleeve_bandage': (3.7, 8.3, 12.7, 17.3, -2.3, 2.3),
    'right_outer_sleeve_slim': (3.35, 7.65, 16.1, 24.4, -2.65, 2.65),
    'right_inner_sleeve_slim': (3.65, 7.35, 16.65, 24.35, -2.35, 2.35),
    'right_sleeve_bandage_slim': (3.7, 7.3, 12.7, 17.3, -2.3, 2.3),
    'left_leg_pants': (-4.4, 0.4, 5.6, 12.4, -2.4, 2.4),
    'left_leg_puttee': (-4.3, 0.3, 0.7, 6.3, -2.3, 2.3),
    'right_leg_pants': (-0.4, 4.4, 5.6, 12.4, -2.4, 2.4),
    'right_leg_puttee': (-0.3, 4.3, 0.7, 6.3, -2.3, 2.3),
    'left_boot_shoe': (-4.35, 0.35, -0.35, 2.35, -2.35, 2.35),
    'right_boot_shoe': (-0.35, 4.35, -0.35, 2.35, -2.35, 2.35),
}


def write_obj(path: str, cubes: dict[str, tuple]) -> None:
    """Each cube as six outward counter-clockwise quads in block units, the way Blockbench exports them."""
    lines, nv, nt, nn = [], 0, 0, 0
    for name, (x0, x1, y0, y1, z0, z1) in cubes.items():
        faces = [((0, 0, -1), [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)]),
                 ((0, 0, 1), [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]),
                 ((1, 0, 0), [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)]),
                 ((-1, 0, 0), [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)]),
                 ((0, 1, 0), [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)]),
                 ((0, -1, 0), [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)])]
        lines.append(f'o {name}')
        for k, (normal, quad) in enumerate(faces):
            lines.append('vn %g %g %g' % normal)
            nn += 1
            corners = []
            for j, p in enumerate(quad):
                lines.append('v %.6f %.6f %.6f' % tuple(c / 16 for c in p))
                lines.append('vt %.6f %.6f' % ((k * 4 + j) / 32, j / 4))
                nv += 1
                nt += 1
                corners.append(f'{nv}/{nt}/{nn}')
            lines.append('f ' + ' '.join(corners))
    with open(path, 'w', encoding='utf-8') as file:
        file.write('\n'.join(lines) + '\n')


def vertices(piece: dict) -> list[tuple[tuple, dict[str, float]]]:
    """(position in pixels, joint shares) per vertex of a written mesh."""
    v = piece['vertices']
    p, counts, idx, w = (v[k]['array'] for k in ('positions', 'vcounts', 'vindices', 'weights'))
    out, cursor = [], 0
    for n, count in enumerate(counts):
        shares = {}
        for _ in range(count):
            shares[mesh.JOINTS[idx[cursor]]] = w[idx[cursor + 1]]
            cursor += 2
        out.append((tuple(c * 16 for c in p[3 * n:3 * n + 3]), shares))
    return out


class WrittenMeshes(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.dir = tempfile.TemporaryDirectory()
        obj = os.path.join(cls.dir.name, 'uniform.obj')
        write_obj(obj, CUBES)
        cls.files = mesh.write_meshes('school_uniform', obj, os.path.join(cls.dir.name, 'out'))
        cls.pieces = {item: json.load(open(path, encoding='utf-8')) for item, path in cls.files.items()}

    @classmethod
    def tearDownClass(cls):
        cls.dir.cleanup()

    def test_each_item_gets_its_parts_with_triangles_inside_the_tables(self):
        items = mesh.OUTFITS['school_uniform']['items']
        self.assertEqual(set(items), set(self.pieces))
        for item, piece in self.pieces.items():
            v = piece['vertices']
            self.assertEqual(set(items[item]), set(v['parts']), item)
            for part in v['parts'].values():
                corners = part['array']
                self.assertTrue(corners and len(corners) % 9 == 0, item)
                for i in range(0, len(corners), 3):
                    self.assertLess(corners[i], v['positions']['count'], item)
                    self.assertLess(corners[i + 1], v['uvs']['count'], item)
                    self.assertLess(corners[i + 2], v['normals']['count'], item)

    def test_every_vertex_shares_one_over_at_most_three_joints(self):
        for item, piece in self.pieces.items():
            for position, shares in vertices(piece):
                self.assertLessEqual(len(shares), 3, (item, position))
                self.assertAlmostEqual(1.0, sum(shares.values()), delta=1e-3, msg=(item, position))

    def test_cloth_a_pixel_off_the_middle_follows_only_its_side(self):
        for item, piece in self.pieces.items():
            for (x, _, _), shares in vertices(piece):
                wrong = '_R' if x < -1 else '_L' if x > 1 else None
                if wrong:
                    self.assertFalse([j for j in shares if j.endswith(wrong)], (item, x, shares))

    def test_the_hem_below_10_px_follows_the_thighs_alone(self):
        hem = [(p, s) for p, s in vertices(self.pieces['school_uniform_chestplate']) if p[2] < 10.0 - 1e-6]
        self.assertTrue(hem)
        for (x, _, _), shares in hem:
            if x <= -1:
                self.assertEqual({'Thigh_L': 1.0}, shares)
            elif x >= 1:
                self.assertEqual({'Thigh_R': 1.0}, shares)
            else:
                self.assertEqual({'Thigh_L', 'Thigh_R'}, set(shares))

    def test_a_missing_cube_stops_the_tool(self):
        obj = os.path.join(self.dir.name, 'partial.obj')
        write_obj(obj, {k: v for k, v in CUBES.items() if k != 'left_boot_shoe'})
        with self.assertRaisesRegex(ValueError, 'left_boot_shoe'):
            mesh.write_meshes('school_uniform', obj, os.path.join(self.dir.name, 'partial'))


class DuandaMesh(unittest.TestCase):

    CUBES = {
        'body_tunic': (-4.45, 4.45, 11.55, 24.45, -2.45, 2.45),
        'body_hem_front': (-4.52, 4.52, 6.98, 12.02, -3.02, 0.02),
        'body_hem_back': (-4.53, 4.53, 6.97, 12.03, -0.03, 3.03),
        'left_sleeve': (-8.27, -3.73, 12.73, 24.27, -2.27, 2.27),
        'left_sleeve_slim': (-7.27, -3.73, 12.73, 24.27, -2.27, 2.27),
        'right_sleeve': (3.73, 8.27, 12.73, 24.27, -2.27, 2.27),
        'right_sleeve_slim': (3.73, 7.27, 12.73, 24.27, -2.27, 2.27),
    }

    @classmethod
    def setUpClass(cls):
        with tempfile.TemporaryDirectory() as tmp:
            obj = os.path.join(tmp, 'duanda.obj')
            write_obj(obj, cls.CUBES)
            files = mesh.write_meshes('duanda', obj, os.path.join(tmp, 'out'))
            cls.items = set(files)
            with open(files['duanda'], encoding='utf-8') as file:
                piece = json.load(file)
        positions = vertices(piece)
        cls.parts = {name: [positions[i] for i in sorted(set(part['array'][0::3]))]
                     for name, part in piece['vertices']['parts'].items()}

    def test_one_chest_mesh_with_both_sleeve_widths_and_the_hem_twice(self):
        self.assertEqual({'duanda'}, self.items)
        self.assertEqual({'torso', 'hemLeftForward', 'hemRightForward', 'leftArm', 'leftArmSlim', 'rightArm',
                          'rightArmSlim'}, set(self.parts))
        self.assertFalse([p for p, _ in self.parts['torso'] if p[2] < 10.0])

    def test_each_hem_keeps_the_front_on_one_thigh_and_the_back_on_the_other(self):
        for part, front, back in (('hemLeftForward', 'Thigh_L', 'Thigh_R'), ('hemRightForward', 'Thigh_R', 'Thigh_L')):
            low = [(p, s) for p, s in self.parts[part] if p[2] < 10.0 - 1e-6]
            middles = 0
            for (x, y, z), shares in low:
                self.assertTrue(set(shares) <= {'Thigh_L', 'Thigh_R'}, (part, x, y, z, shares))
                if abs(x) >= 4.0:
                    self.assertEqual({'Thigh_L' if x < 0 else 'Thigh_R': 1.0}, shares, (part, x, y, z))
                elif abs(x) < 1e-6 and abs(y) > 1.0:
                    middles += 1
                    self.assertEqual({front if y > 0 else back: 1.0}, shares, (part, x, y, z))
            self.assertTrue(middles)

    def test_both_hems_share_one_shape(self):
        def shape(part):
            return {tuple(round(c, 3) for c in p) for p, _ in self.parts[part]}
        self.assertEqual(shape('hemLeftForward'), shape('hemRightForward'))


class DachangMesh(unittest.TestCase):

    CUBES = {
        'body_tunic': (-5.4, 5.4, 11.1, 23.9, -3.4, 3.4),
        'body_hem_left_upper': (-5.9, -1.4, 4.9, 12.1, -3.5, 3.5),
        'body_hem_right_upper': (1.4, 5.9, 4.9, 12.1, -3.5, 3.5),
        'body_hem_left_lower': (-7.5, -2.2, 0.0, 5.9, -3.5, 3.5),
        'body_hem_right_lower': (2.2, 7.5, 0.0, 5.9, -3.5, 3.5),
        'body_hem_back_upper': (-3.0, 3.0, 6.4, 11.6, 1.6, 4.2),
        'body_hem_back_lower': (-4.0, 4.0, 0.3, 6.6, 2.0, 5.2),
    }
    for side, sign in (('left', -1), ('right', 1)):
        for piece in ('sleeve', 'sleeve_back', 'sleeve_mid', 'sleeve_drape'):
            for slim, outer in (('', 8.5), ('_slim', 7.5)):
                x = sorted((sign * 3.5, sign * outer))
                CUBES[f'{side}_{piece}{slim}'] = (x[0], x[1], 9.0, 24.4, -2.5, 2.5)

    @classmethod
    def setUpClass(cls):
        with tempfile.TemporaryDirectory() as tmp:
            obj = os.path.join(tmp, 'dachang.obj')
            write_obj(obj, cls.CUBES)
            files = mesh.write_meshes('dachang', obj, os.path.join(tmp, 'out'))
            with open(files['dachang'], encoding='utf-8') as file:
                cls.piece = json.load(file)
        v = cls.piece['vertices']
        positions = vertices(cls.piece)
        cls.parts = {name: [positions[i] for i in sorted(set(part['array'][0::3]))]
                     for name, part in v['parts'].items()}

    def test_the_tunic_keeps_no_hem_and_the_three_hems_share_one_shape(self):
        self.assertEqual({'torso', 'hemLeftForward', 'hemRightForward', 'hemDrape', 'leftArm', 'leftArmSlim',
                          'rightArm', 'rightArmSlim'}, set(self.parts))
        self.assertFalse([p for p, _ in self.parts['torso'] if p[2] < 11.1 - 1e-6])

        self.assertEqual(self.outline('hemLeftForward'), self.outline('hemDrape'))
        self.assertEqual(self.outline('hemRightForward'), self.outline('hemDrape'))

    def outline(self, part):
        """Bounding box and area in pixels: the hems are cut along other planes, so only their outline matches."""
        v = self.piece['vertices']
        p = [tuple(c * 16 for c in v['positions']['array'][3 * i:3 * i + 3])
             for i in v['parts'][part]['array'][0::3]]
        area = 0.0
        for a, b, c in zip(p[0::3], p[1::3], p[2::3]):
            u, w = [b[i] - a[i] for i in range(3)], [c[i] - a[i] for i in range(3)]
            cross = (u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0])
            area += sum(k * k for k in cross) ** 0.5 / 2
        return [round(f(q[i] for q in p), 3) for i in range(3) for f in (min, max)] + [round(area, 2)]

    def test_each_swinging_hem_opens_front_to_back_on_the_thighs_alone(self):
        for part, front, back in (('hemLeftForward', 'Thigh_L', 'Thigh_R'), ('hemRightForward', 'Thigh_R', 'Thigh_L')):
            low = [(p, s) for p, s in self.parts[part] if p[2] < mesh.HEM_FULL_Z - 1e-6]
            ends = set()
            for (x, y, z), shares in low:
                self.assertTrue(set(shares) <= {'Thigh_L', 'Thigh_R'}, (part, x, y, z, shares))
                if abs(y) >= mesh.DEPTH_REACH - 1e-6:
                    ends.add(y > 0)
                    self.assertEqual({front if y > 0 else back: 1.0}, shares, (part, x, y, z))
                elif abs(y) < 1e-6:
                    self.assertEqual({front: 0.5, back: 0.5}, shares, (part, x, y, z))
            self.assertEqual({True, False}, ends, part)

    def test_the_draped_hem_hands_over_to_the_shins_below_the_knee(self):
        low = [(p, s) for p, s in self.parts['hemDrape'] if p[2] < mesh.SHIN_FULL - 1e-6]
        self.assertTrue(low)
        for (x, _, z), shares in low:
            if x <= -1:
                self.assertEqual({'Leg_L': 1.0}, shares, (x, z))
            elif x >= 1:
                self.assertEqual({'Leg_R': 1.0}, shares, (x, z))
            else:
                self.assertEqual({'Thigh_L', 'Thigh_R'}, set(shares), (x, z))

    def test_the_draped_hem_is_cut_at_every_shin_row_and_bends_at_the_knee(self):
        left = [(p, s) for p, s in self.parts['hemDrape'] if p[0] <= -1]
        heights = {round(p[2], 4) for p, _ in left}
        for z in (6.5, 5.5, 4.5, 3.75, 3.0):
            self.assertIn(round(z, 4), heights)
        bent = [s for p, s in left if mesh.SHIN_FULL < p[2] < mesh.SHIN_TOP]
        self.assertTrue(any(set(s) == {'Thigh_L', 'Leg_L'} for s in bent))


BODY = mesh.OUTFITS['school_uniform']['body']


class Weights(unittest.TestCase):

    def test_the_tunic_runs_from_torso_at_its_hem_to_chest_at_its_collar(self):
        self.assertEqual({'Torso': 1.0}, mesh.weights_for('body', (0, 0, BODY[0]), mesh.HEM_FULL_Z, BODY))
        self.assertEqual({'Chest': 1.0}, mesh.weights_for('body', (0, 0, BODY[1]), mesh.HEM_FULL_Z, BODY))
        middle = mesh.weights_for('body', (0, 0, 18.0), mesh.HEM_FULL_Z, BODY)
        self.assertEqual({'Torso', 'Chest'}, set(middle))

    def test_hem_full_z_sets_where_the_torso_lets_go(self):
        self.assertEqual({'Thigh_L': 1.0}, mesh.weights_for('body', (-3, 0, 9.5), 10.0, BODY))
        self.assertIn('Torso', mesh.weights_for('body', (-3, 0, 9.5), 9.0, BODY))

    def test_the_seam_blends_both_thighs(self):
        self.assertEqual({'Thigh_L': 0.5, 'Thigh_R': 0.5}, mesh.weights_for('body', (0, 0, 8.0), 10.0, BODY))
        self.assertEqual({'Thigh_L': 0.5, 'Thigh_R': 0.5}, mesh.weights_for('body', (0, 0, 2.0), 10.0, BODY))

    def test_a_swinging_box_follows_its_lead_and_eases_back_by_the_far_edge(self):
        self.assertEqual({'Thigh_L': 1.0}, mesh.weights_for('body', (0, 0, 8.0), 10.0, BODY, 'L'))
        self.assertEqual({'Thigh_L': 1.0}, mesh.weights_for('body', (-3, 0, 8.0), 10.0, BODY, 'L'))
        self.assertEqual({'Thigh_L': 0.5, 'Thigh_R': 0.5}, mesh.weights_for('body', (2, 0, 8.0), 10.0, BODY, 'L'))
        self.assertEqual({'Thigh_R': 1.0}, mesh.weights_for('body', (4, 0, 8.0), 10.0, BODY, 'L'))
        self.assertEqual({'Thigh_L': 0.25, 'Thigh_R': 0.75}, mesh.weights_for('body', (-1, 0, 8.0), 10.0, BODY, 'R'))

    def test_a_hem_split_by_depth_runs_from_the_other_thigh_behind_to_the_leader_in_front(self):
        self.assertEqual({'Thigh_L': 1.0}, mesh.weights_for('body', (5, 3.5, 2.0), 10.0, BODY, 'L', True))
        self.assertEqual({'Thigh_R': 1.0}, mesh.weights_for('body', (-5, -3.5, 2.0), 10.0, BODY, 'L', True))
        self.assertEqual({'Thigh_L': 0.25, 'Thigh_R': 0.75}, mesh.weights_for('body', (0, 1.75, 8.0), 10.0, BODY,
                                                                               'R', True))
        self.assertEqual({'Torso': 0.5, 'Thigh_L': 0.5}, mesh.weights_for('body', (-3, 3.5, 10.5), 10.0, (11.0, 24.0),
                                                                           'L', True))

    def test_below_the_knee_the_hem_moves_from_thigh_to_shin(self):
        self.assertEqual({'Thigh_L': 1.0}, mesh.weights_for('body', (-3, 0, 7.0), 10.0, BODY))
        self.assertEqual({'Thigh_R': 0.5, 'Leg_R': 0.5}, mesh.weights_for('body', (3, 0, 4.75), 10.0, BODY))
        self.assertEqual({'Leg_L': 1.0}, mesh.weights_for('body', (-3, 0, 2.0), 10.0, BODY))

    def test_sleeves_bend_at_the_elbow_ring_behind_the_arm(self):
        self.assertEqual({'Arm_L': 1.0}, mesh.weights_for('arm_L', (-7, 0, 20.0), 10.0, BODY))
        self.assertEqual({'Hand_L': 1.0}, mesh.weights_for('arm_L', (-7, 0, 15.0), 10.0, BODY))
        self.assertEqual({'Elbow_R': 1.0}, mesh.weights_for('arm_R', (7, -1, 18.0), 10.0, BODY))
        self.assertEqual({'Arm_R': 1.0}, mesh.weights_for('arm_R', (7, 1, 18.0), 10.0, BODY))

    def test_trousers_bend_at_the_knee_ring_in_front_of_the_leg(self):
        self.assertEqual({'Thigh_L': 1.0}, mesh.weights_for('leg_L', (-2, 0, 9.0), 10.0, BODY))
        self.assertEqual({'Leg_L': 1.0}, mesh.weights_for('leg_L', (-2, 0, 3.0), 10.0, BODY))
        self.assertEqual({'Knee_R': 1.0}, mesh.weights_for('leg_R', (2, 1, 6.0), 10.0, BODY))
        self.assertEqual({'Thigh_R': 1.0}, mesh.weights_for('leg_R', (2, -1, 6.0), 10.0, BODY))

    def test_shoes_follow_the_shin(self):
        self.assertEqual({'Leg_R': 1.0}, mesh.weights_for('boot_R', (2, 0, 1.0), 10.0, BODY))


class Geometry(unittest.TestCase):

    def test_blockbench_space_turns_into_z_up_with_the_front_on_plus_y(self):
        self.assertEqual((1, 3, 2), mesh.to_ef((1, 2, -3)))

    def test_a_cut_splits_a_square_into_halves_with_the_uv_carried_along(self):
        square = [((0, 0, 0), (0, 0)), ((2, 0, 0), (1, 0)), ((2, 0, 2), (1, 1)), ((0, 0, 2), (0, 1))]
        below, above = mesh.split(square, 2, 1.0)
        self.assertEqual(4, len(below))
        self.assertEqual(4, len(above))
        self.assertIn(((2, 0, 1.0), (1, 0.5)), below)
        self.assertEqual(([], square), mesh.split(square, 2, -1.0))

    def test_a_flipped_triangle_is_refused(self):
        pos = [((0, 0, 0), {}), ((1, 0, 0), {}), ((0, 1, 0), {})]
        self.assertTrue(mesh.area_ok(pos, 0, 1, 2, (0, 0, 1)))
        with self.assertRaises(ValueError):
            mesh.area_ok(pos, 0, 2, 1, (0, 0, 1))


if __name__ == '__main__':
    unittest.main()
