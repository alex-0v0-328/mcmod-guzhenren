package net.alex.guzhenren.compat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 服饰[Clothing]的 Epic Fight 蒙皮网格：EF 按物品 id 读 {@code animmodels/armor/<id>.json}，缺失时退回自动转换
 * （衣身只挂 Torso、下摆被大腿穿过）。坐标为 EF Blender 系（单位为格，Z 向上，−X 为左）。
 * 袖子在 EF 网格与 GeckoLib geo 中各有配 4 像素宽、3 像素宽皮肤手臂的两份：贴臂层（学堂制服内袖与腕绷带、短打单层袖）
 * 与手臂同宽，学堂制服直筒外袖与大氅喇叭袖每侧宽出 0.5 像素（geo 左臂在 +X，EF 左臂在 −X）。大氅垂袖低于 10 像素，
 * 下摆随腿只看随腿的那个部件（学堂制服衣身、大氅 {@code hemDrape}）：膝下由大腿交给小腿。短打下摆另做两份（前片跟一条
 * 大腿、后片跟另一条），客户端按哪条腿在前选一份；大氅下摆同样两份，但按前后深度分（正面跟一条大腿、背面跟另一条，
 * 侧面在 ±3.5 像素间混合，膝下不交给小腿），客户端只在打坐时换随腿那份。
 */

class ClothingMeshTest {

    private static final String MESHES = "assets/guzhenren/animmodels/armor/";
    private static final String ARMATURE = "assets/epicfight/animmodels/entity/biped.json";
    private static final List<String> PIECES = List.of(
            "school_uniform_chestplate", "school_uniform_leggings", "school_uniform_boots", "duanda", "dachang");
    private static final List<String> CHESTS = List.of("school_uniform_chestplate", "duanda", "dachang");
    private static final Map<String, String> LEG_HEMS =
            Map.of("school_uniform_chestplate", "torso", "dachang", "hemDrape");
    private static final List<String> SWINGING = List.of("duanda");
    private static final Map<String, String[]> SWING_PARTS = Map.of(
            "hemLeftForward", new String[] {"Thigh_L", "Thigh_R"},
            "hemRightForward", new String[] {"Thigh_R", "Thigh_L"});
    private static final Map<String, Integer> SLEEVE_CUBES = Map.of("school_uniform", 3, "duanda", 1, "dachang", 4);
    private static final double PIXEL = 1.0D / 16.0D;
    private static final double DACHANG_BODY_BOTTOM = 11.1D * PIXEL;
    private static final double DACHANG_DEPTH = 3.5D * PIXEL;
    private static final double HEM_FULL_Z = 10.0D * PIXEL;
    private static final double SHIN_TOP_Z = 6.5D * PIXEL;
    private static final double SHIN_FULL_Z = 3.0D * PIXEL;
    private static final List<Double> SHIN_ROWS = List.of(6.5D, 5.5D, 4.5D, 3.75D, 3.0D);
    private static final double HUG = 0.4D;

    @Test
    @DisplayName("each clothing piece ships a mesh whose vertices sum to one weight over at most three biped joints")
    void everyPieceShipsAWellFormedMesh() throws IOException {
        List<String> joints = readJoints();
        for (String piece : PIECES) {
            JsonObject vertices = read(MESHES + piece + ".json").getAsJsonObject("vertices");
            int positions = vertices.getAsJsonObject("positions").get("count").getAsInt();
            int uvs = vertices.getAsJsonObject("uvs").get("count").getAsInt();
            int normals = vertices.getAsJsonObject("normals").get("count").getAsInt();
            List<Vertex> mesh = vertices(vertices);
            assertEquals(positions, mesh.size(), piece);
            for (Vertex vertex : mesh) {
                assertTrue(vertex.joints.size() <= 3, piece + " vertex " + vertex.index);
                assertEquals(1.0D, vertex.weights.stream().mapToDouble(Double::doubleValue).sum(), 1.0E-4D,
                        piece + " vertex " + vertex.index);
                vertex.joints.forEach(joint -> assertTrue(joint < joints.size(), piece + " joint " + joint));
            }
            for (var part : vertices.getAsJsonObject("parts").entrySet()) {
                JsonArray corners = part.getValue().getAsJsonObject().getAsJsonArray("array");
                assertEquals(0, corners.size() % 9, piece + " " + part.getKey() + " is made of triangles");
                for (int i = 0; i < corners.size(); i += 3) {
                    assertTrue(corners.get(i).getAsInt() < positions, piece + " " + part.getKey());
                    assertTrue(corners.get(i + 1).getAsInt() < uvs, piece + " " + part.getKey());
                    assertTrue(corners.get(i + 2).getAsInt() < normals, piece + " " + part.getKey());
                }
            }
        }
    }

    @Test
    @DisplayName("cloth more than a pixel off the middle follows only its own side's limbs")
    void eachSideFollowsItsOwnLimbs() throws IOException {
        List<String> joints = readJoints();
        for (String piece : PIECES) {
            JsonObject mesh = read(MESHES + piece + ".json").getAsJsonObject("vertices");
            Set<Integer> swing = new HashSet<>();
            SWING_PARTS.keySet().forEach(part -> swing.addAll(partVertices(mesh, part)));
            for (Vertex vertex : vertices(mesh)) {
                String wrongSide = vertex.x < -PIXEL ? "_R" : vertex.x > PIXEL ? "_L" : null;
                if (wrongSide == null || swing.contains(vertex.index)) continue;
                for (int joint : vertex.joints) {
                    assertFalse(joints.get(joint).endsWith(wrongSide),
                            piece + " vertex " + vertex.index + " at x " + vertex.x + " hangs on " + joints.get(joint));
                }
            }
        }
    }

    @Test
    @DisplayName("below 10 px the hem moves with the legs: each half on its thigh, then shin; the seam on both thighs")
    void theHemFollowsTheLegs() throws IOException {
        List<String> joints = readJoints();
        int left = joints.indexOf("Thigh_L");
        int right = joints.indexOf("Thigh_R");
        Set<Integer> leftLeg = Set.of(left, joints.indexOf("Leg_L"));
        Set<Integer> rightLeg = Set.of(right, joints.indexOf("Leg_R"));
        for (String piece : CHESTS) {
            int hem = 0;
            boolean low = false;
            boolean knee = false;
            double bottom = HEM_FULL_Z;
            Set<Long> heights = new HashSet<>();
            JsonObject chest = read(MESHES + piece + ".json").getAsJsonObject("vertices");
            Set<Integer> legHem = partVertices(chest, LEG_HEMS.getOrDefault(piece, "torso"));
            for (Vertex vertex : vertices(chest)) {
                if (!legHem.contains(vertex.index) || vertex.z >= HEM_FULL_Z - 1.0E-6D) continue;
                hem++;
                String label = piece + " vertex " + vertex.index;
                if (vertex.x <= -PIXEL || vertex.x >= PIXEL) {
                    Set<Integer> side = vertex.x < 0 ? leftLeg : rightLeg;
                    assertTrue(side.containsAll(vertex.joints), label);
                    low |= vertex.z < SHIN_TOP_Z - 1.0E-6D;
                    knee |= vertex.joints.size() == 2;
                    bottom = Math.min(bottom, vertex.z);
                    heights.add(Math.round(vertex.z / PIXEL * 1.0E4D));
                    if (vertex.z < SHIN_FULL_Z - 1.0E-6D) {
                        assertEquals(List.of(vertex.x < 0 ? joints.indexOf("Leg_L") : joints.indexOf("Leg_R")),
                                vertex.joints, label + " hangs on its shin");
                    }
                } else {
                    assertEquals(2, vertex.joints.size(), label);
                    assertTrue(vertex.joints.containsAll(List.of(left, right)), label);
                }
            }
            if (SWINGING.contains(piece)) {
                assertEquals(0, hem, piece + " hem hangs only in its swinging parts");
                continue;
            }
            assertTrue(hem > 0, piece + " hem hangs below 10 px");
            assertEquals(low, knee, piece + " a hem below the knee bends there");
            for (double row : SHIN_ROWS) {
                if (row * PIXEL < bottom) continue;
                assertTrue(heights.contains(Math.round(row * 1.0E4D)), piece + " cut at " + row + " px");
            }
        }
    }

    @Test
    @DisplayName("a swinging hem ships twice: front on one thigh, back on the other, each side's own thigh by 4 px")
    void aSwingingHemShipsTwice() throws IOException {
        List<String> joints = readJoints();
        for (String piece : SWINGING) {
            JsonObject mesh = read(MESHES + piece + ".json").getAsJsonObject("vertices");
            List<Vertex> all = vertices(mesh);
            Map<String, Set<List<Long>>> shapes = new HashMap<>();
            for (var swing : SWING_PARTS.entrySet()) {
                String label = piece + " " + swing.getKey();
                int front = joints.indexOf(swing.getValue()[0]);
                int back = joints.indexOf(swing.getValue()[1]);
                Set<Integer> part = partVertices(mesh, swing.getKey());
                assertFalse(part.isEmpty(), label + " ships");
                int middles = 0;
                for (int index : part) {
                    Vertex vertex = all.get(index);
                    if (vertex.z >= HEM_FULL_Z - 1.0E-6D) continue;
                    String at = label + " vertex " + index;
                    assertTrue(List.of(front, back).containsAll(vertex.joints), at + " hangs on the thighs alone");
                    if (Math.abs(vertex.x) >= 4.0D * PIXEL - 1.0E-6D) {
                        int own = joints.indexOf(vertex.x < 0 ? "Thigh_L" : "Thigh_R");
                        assertEquals(List.of(own), vertex.joints, at + " at the side hangs on its own thigh");
                    } else if (Math.abs(vertex.x) < 1.0E-6D && Math.abs(vertex.y) > PIXEL) {
                        middles++;
                        String where = vertex.y > 0 ? " front middle on the leader" : " back middle on the other";
                        assertEquals(List.of(vertex.y > 0 ? front : back), vertex.joints, at + where);
                    }
                }
                assertTrue(middles > 0, label + " has a middle column below 10 px");
                shapes.put(swing.getKey(), shape(all, part));
            }
            assertEquals(shapes.get("hemLeftForward"), shapes.get("hemRightForward"),
                    piece + " both hems share one shape");
        }
    }

    @Test
    @DisplayName("the dachang hem ships three times: two open front to back on the thighs alone, one follows the legs")
    void theDachangHemOpensFrontToBack() throws IOException {
        List<String> joints = readJoints();
        JsonObject mesh = read(MESHES + "dachang.json").getAsJsonObject("vertices");
        List<Vertex> all = vertices(mesh);
        for (int index : partVertices(mesh, "torso")) {
            assertTrue(all.get(index).z >= DACHANG_BODY_BOTTOM - 1.0E-6D,
                    "dachang tunic vertex " + index + " reaches into the hem");
        }
        double[] drape = outline(mesh, "hemDrape");
        for (var swing : SWING_PARTS.entrySet()) {
            String label = "dachang " + swing.getKey();
            int front = joints.indexOf(swing.getValue()[0]);
            int back = joints.indexOf(swing.getValue()[1]);
            Set<Integer> part = partVertices(mesh, swing.getKey());
            int fronts = 0;
            int backs = 0;
            for (int index : part) {
                Vertex vertex = all.get(index);
                if (vertex.z >= HEM_FULL_Z - 1.0E-6D) continue;
                String at = label + " vertex " + index;
                assertTrue(List.of(front, back).containsAll(vertex.joints), at + " hangs on the thighs alone");
                if (vertex.y >= DACHANG_DEPTH - 1.0E-6D) {
                    fronts++;
                    assertEquals(List.of(front), vertex.joints, at + " in front hangs on the leader");
                } else if (vertex.y <= -DACHANG_DEPTH + 1.0E-6D) {
                    backs++;
                    assertEquals(List.of(back), vertex.joints, at + " behind hangs on the other thigh");
                }
            }
            assertTrue(fronts > 0 && backs > 0, label + " reaches past 3.5 px in front and behind below 10 px");
            assertArrayEquals(drape, outline(mesh, swing.getKey()), 1.0E-2D,
                    label + " shares the draped hem's outline");
        }
    }

    @Test
    @DisplayName("each skin arm width gets its own sleeves: hugging layers on the arm, outer sleeve half a pixel past each side")
    void eachArmWidthGetsItsOwnSleeves() throws IOException {
        Map<String, double[]> arms = Map.of("left_arm_wide", new double[] {4, 8}, "left_arm_slim", new double[] {4, 7},
                "right_arm_wide", new double[] {-8, -4}, "right_arm_slim", new double[] {-7, -4});
        for (var outfit : SLEEVE_CUBES.entrySet()) {
            Map<String, JsonObject> bones = new HashMap<>();
            read("assets/guzhenren/geo/armor/" + outfit.getKey() + ".geo.json").getAsJsonArray("minecraft:geometry")
                    .get(0).getAsJsonObject().getAsJsonArray("bones")
                    .forEach(bone -> bones.put(bone.getAsJsonObject().get("name").getAsString(), bone.getAsJsonObject()));
            for (var arm : arms.entrySet()) {
                String label = outfit.getKey() + " " + arm.getKey();
                JsonObject bone = bones.get(arm.getKey());
                assertNotNull(bone, label + " ships");
                double[] skin = arm.getValue();
                assertEquals((int) outfit.getValue(), bone.getAsJsonArray("cubes").size(), label);
                for (var element : bone.getAsJsonArray("cubes")) {
                    JsonObject cube = element.getAsJsonObject();
                    double x0 = cube.getAsJsonArray("origin").get(0).getAsDouble();
                    double width = cube.getAsJsonArray("size").get(0).getAsDouble();
                    double inflate = cube.get("inflate").getAsDouble();
                    boolean inner = cube.getAsJsonArray("size").get(2).getAsDouble() == 4.0D;
                    double margin = inner ? 0.0D : 0.5D;
                    assertEquals(skin[1] - skin[0] + 2.0D * margin, width, 1.0E-6D,
                            label + (inner ? " inner layer as wide as the arm" : " outer sleeve a pixel wider than the arm"));
                    assertEquals(skin[0] - margin, x0, 1.0E-6D,
                            label + (inner ? " inner layer on the arm" : " outer sleeve half a pixel past each side"));
                    if (inner) assertTrue(inflate <= HUG, label + " inner layer stands " + inflate + " px off");
                }
            }
        }
        for (String piece : CHESTS) {
            JsonObject chest = read(MESHES + piece + ".json").getAsJsonObject("vertices");
            for (String side : List.of("left", "right")) {
                double[] wide = xRange(chest, side + "Arm");
                double[] slim = xRange(chest, side + "ArmSlim");
                boolean left = side.equals("left");
                assertEquals(wide[left ? 0 : 1] + (left ? 1.0D : -1.0D), slim[left ? 0 : 1], 1.0E-3D,
                        piece + " " + side + " slim sleeves end a pixel further in on the outer side");
                assertEquals(wide[left ? 1 : 0], slim[left ? 1 : 0], 1.0E-3D,
                        piece + " " + side + " sleeves share the inner edge");
            }
        }
    }

    private static double[] xRange(JsonObject vertices, String part) {
        JsonObject parts = vertices.getAsJsonObject("parts");
        assertTrue(parts.has(part), part + " ships");
        JsonArray positions = vertices.getAsJsonObject("positions").getAsJsonArray("array");
        JsonArray corners = parts.getAsJsonObject(part).getAsJsonArray("array");
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (int i = 0; i < corners.size(); i += 3) {
            double x = positions.get(corners.get(i).getAsInt() * 3).getAsDouble() / PIXEL;
            min = Math.min(min, x);
            max = Math.max(max, x);
        }
        return new double[] {min, max};
    }

    /** 包围盒与面积（像素）：随步与随腿的下摆切分平面不同，只有外形一致。 */
    private static double[] outline(JsonObject vertices, String part) {
        JsonArray positions = vertices.getAsJsonObject("positions").getAsJsonArray("array");
        JsonArray corners = vertices.getAsJsonObject("parts").getAsJsonObject(part).getAsJsonArray("array");
        double[] box = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE,
                -Double.MAX_VALUE};
        double area = 0.0D;
        for (int i = 0; i < corners.size(); i += 9) {
            double[][] p = new double[3][3];
            for (int k = 0; k < 3; k++) {
                int index = corners.get(i + k * 3).getAsInt();
                for (int axis = 0; axis < 3; axis++) {
                    p[k][axis] = positions.get(index * 3 + axis).getAsDouble() / PIXEL;
                    box[axis * 2] = Math.min(box[axis * 2], p[k][axis]);
                    box[axis * 2 + 1] = Math.max(box[axis * 2 + 1], p[k][axis]);
                }
            }
            double[] u = {p[1][0] - p[0][0], p[1][1] - p[0][1], p[1][2] - p[0][2]};
            double[] w = {p[2][0] - p[0][0], p[2][1] - p[0][1], p[2][2] - p[0][2]};
            area += Math.sqrt(Math.pow(u[1] * w[2] - u[2] * w[1], 2) + Math.pow(u[2] * w[0] - u[0] * w[2], 2)
                    + Math.pow(u[0] * w[1] - u[1] * w[0], 2)) / 2.0D;
        }
        return new double[] {box[0], box[1], box[2], box[3], box[4], box[5], area};
    }

    private static Set<List<Long>> shape(List<Vertex> all, Set<Integer> part) {
        Set<List<Long>> shape = new HashSet<>();
        for (int index : part) {
            Vertex vertex = all.get(index);
            shape.add(List.of(Math.round(vertex.x / PIXEL * 1.0E3D), Math.round(vertex.y / PIXEL * 1.0E3D),
                    Math.round(vertex.z / PIXEL * 1.0E3D)));
        }
        return shape;
    }

    private static Set<Integer> partVertices(JsonObject vertices, String part) {
        Set<Integer> out = new HashSet<>();
        JsonObject parts = vertices.getAsJsonObject("parts");
        if (!parts.has(part)) return out;
        JsonArray corners = parts.getAsJsonObject(part).getAsJsonArray("array");
        for (int i = 0; i < corners.size(); i += 3) out.add(corners.get(i).getAsInt());
        return out;
    }

    private record Vertex(int index, double x, double y, double z, List<Integer> joints, List<Double> weights) {}

    private static List<Vertex> vertices(JsonObject vertices) {
        JsonArray positions = vertices.getAsJsonObject("positions").getAsJsonArray("array");
        JsonArray counts = vertices.getAsJsonObject("vcounts").getAsJsonArray("array");
        JsonArray indices = vertices.getAsJsonObject("vindices").getAsJsonArray("array");
        JsonArray weights = vertices.getAsJsonObject("weights").getAsJsonArray("array");
        List<Vertex> mesh = new ArrayList<>();
        int cursor = 0;
        for (int i = 0; i < counts.size(); i++) {
            List<Integer> joints = new ArrayList<>();
            List<Double> shares = new ArrayList<>();
            for (int k = 0; k < counts.get(i).getAsInt(); k++) {
                joints.add(indices.get(cursor++).getAsInt());
                shares.add(weights.get(indices.get(cursor++).getAsInt()).getAsDouble());
            }
            mesh.add(new Vertex(i, positions.get(i * 3).getAsDouble(), positions.get(i * 3 + 1).getAsDouble(),
                    positions.get(i * 3 + 2).getAsDouble(), joints, shares));
        }
        return mesh;
    }

    private static List<String> readJoints() throws IOException {
        List<String> joints = new ArrayList<>();
        read(ARMATURE).getAsJsonObject("armature").getAsJsonArray("joints")
                .forEach(joint -> joints.add(joint.getAsString()));
        return joints;
    }

    private static JsonObject read(String path) throws IOException {
        try (InputStream in = ClothingMeshTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, path + " ships");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
