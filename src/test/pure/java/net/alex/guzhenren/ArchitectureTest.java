package net.alex.guzhenren;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaEnumConstant;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.dependencies.SliceAssignment;
import com.tngtech.archunit.library.dependencies.SliceIdentifier;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * 主代码架构规则：分层向下、两端隔离、各包无环。
 * <ul>
 *   <li>分层向下见 {@link #LAYERS_ABOVE}；字节码看不见的内联常量由 {@code SourceLayersTest} 按 import 补查。</li>
 *   <li>仅客户端专用代码引用客户端代码，{@code client} 包事件订阅者只在客户端注册（{@code value = Dist.CLIENT}）；仅 mixin
 *       引用 mixin。</li>
 *   <li>共用蛊物品基类低于凡蛊；空窍[Aperture]压力爆炸坑低于空窍其余部分。</li>
 *   <li>蛊物品栈记录（{@code item.gu.stack}）低于其余蛊包；共用行为（{@code item.gu.mortal.behavior}）低于各流派包，仅按类
 *       反查蛊虫的三个行为类（{@link #BEHAVIOR_LOOKUP_CLASSES}）除外。</li>
 *   <li>仙窍[Immortal Aperture]自下而上为状态、地图管线、占地规则、功能、管理面板、组装（根包），各层只依赖更低的层、
 *       子包无环；客户端不读服务端运行类，地图纯渲染不认地图页与面板外壳。</li>
 *   <li>顶层包无环，不计注册枢纽（{@code registry} 与根包类）；二级包亦无环，另不计记录门面 {@code gameplay.data}。</li>
 *   <li>本命蛊[Vital Gu]绑定唯一读写入口。</li>
 *   <li>蛊虫重建过渡期（整合时删）：新框架 {@code item.gunext} 与旧框架 {@code item.gu} 互不依赖，本命绑定入口两边各一；
 *       新框架各包自下而上为标签、物品栈记录、形态基包、行声明、真元补给、各引擎（子包无环）、跨形态效果管线，只依赖
 *       更低的层；各分类包（{@code form.<分类>} 与 {@code wild}）彼此不依赖，形态各包不认根包宿主，根包宿主不点名分类包
 *       也不碰跨形态效果管线。分类包尚无类，其规则允许为空。</li>
 * </ul>
 */
@AnalyzeClasses(packages = "net.alex.guzhenren", importOptions = ArchitectureTest.MainOutputOnly.class)
class ArchitectureTest {

    private static final String ROOT = "net.alex.guzhenren.";
    // Each layer and the top-level packages above it, shared with SourceLayersTest.
    static final Map<String, List<String>> LAYERS_ABOVE = Map.of(
            "gameplay", List.of("item", "command", "lifecycle", "refinement", "vault", "network"),
            "item", List.of("command", "vault"),
            "lifecycle", List.of("compat"));
    // Client-only classes outside the client package; the mixins come from the "client" list of guzhenren.mixins.json.
    private static final Set<String> CLIENT_CLASSES = Stream.concat(
            Stream.of(ROOT + "GuzhenrenClient", ROOT + "compat.EpicFightClientIntegration"),
            readClientMixins().stream()).collect(Collectors.toUnmodifiableSet());
    private static final DescribedPredicate<JavaClass> CLIENT_ONLY = resideInAPackage(ROOT + "client..")
            .or(DescribedPredicate.describe("are listed client classes",
                    c -> CLIENT_CLASSES.contains(c.getName().split("\\$")[0])))
            .as("are client-only");
    // Data generation runs only under runData, whose providers may read client model classes.
    private static final DescribedPredicate<JavaClass> RUN_DATA_ONLY = resideInAPackage(ROOT + "datagen..");
    private static final DescribedPredicate<JavaClass> REGISTRATION_HUB = resideInAPackage(ROOT + "registry..")
            .or(resideInAPackage("net.alex.guzhenren")).as("are registration hubs");
    private static final SliceAssignment SECOND_LEVEL_PACKAGES = new SliceAssignment() {

        @Override
        public SliceIdentifier getIdentifierOf(JavaClass javaClass) {
            String packageName = javaClass.getPackageName();
            if (!packageName.startsWith(ROOT)) return SliceIdentifier.ignore();

            String[] parts = packageName.substring(ROOT.length()).split("\\.");
            String first = parts[0];
            if (first.equals("registry") || first.equals("gameplay") && parts.length > 1 && parts[1].equals("data")) {
                return SliceIdentifier.ignore();
            }
            String strength = ROOT + "gameplay.path.strength";
            int depth = packageName.equals(strength) || packageName.startsWith(strength + ".") ? 3 : 2;
            return SliceIdentifier.of(String.join(".", Arrays.copyOf(parts, Math.min(depth, parts.length))));
        }

        @Override
        public String getDescription() { return "second-level packages, gameplay.path.strength apart"; }
    };
    // The aperture's feature packages; the server runtime its screens must not read (imports: SourceLayersTest).
    static final String[] IMMORTAL_APERTURE_FEATURES = Stream.of("farm", "herd", "gu", "storage", "territory",
            "soulsundermountain").map(feature -> ROOT + "gameplay.immortalaperture." + feature + "..")
            .toArray(String[]::new);
    private static final DescribedPredicate<JavaClass> IMMORTAL_APERTURE_SERVER_RUNTIME = DescribedPredicate.describe(
            "are the aperture's server workers, map pipeline entry, land save or assembly",
            c -> c.getPackageName().startsWith(ROOT + "gameplay.immortalaperture")
                    && (c.getSimpleName().endsWith("Work") || c.getSimpleName().equals("LandMaps")
                    || c.getSimpleName().equals("BlissfulLandData")
                    || c.getPackageName().equals(ROOT + "gameplay.immortalaperture")));
    private static final String VITAL_GU_STATE = ROOT + "item.gu.stack.VitalGuState";
    // The Gu rebuild's copy of VitalGuState; goes when item.gunext replaces item.gu.
    private static final String NEXT_VITAL_GU_STATE = ROOT + "item.gunext.stack.VitalGuState";
    private static final String NEXT = ROOT + "item.gunext";
    // The rebuilt Gu's category packages: each form.<category> but form.shared, and wild; one slice each.
    private static final SliceAssignment NEXT_GU_CATEGORIES = new SliceAssignment() {

        @Override
        public SliceIdentifier getIdentifierOf(JavaClass javaClass) {
            String category = getNextGuCategory(javaClass.getPackageName());
            return category.isEmpty() ? SliceIdentifier.ignore() : SliceIdentifier.of(category);
        }

        @Override
        public String getDescription() { return "the rebuilt Gu's category packages"; }
    };
    private static final DescribedPredicate<JavaClass> NEXT_GU_CATEGORY = DescribedPredicate.describe(
            "are in a rebuilt Gu category package", c -> !getNextGuCategory(c.getPackageName()).isEmpty());
    private static final String DATA_COMPONENTS = ROOT + "registry.item.ModDataComponents";
    private static final Set<String> BEHAVIOR_LOOKUP_CLASSES = Set.of(ROOT + "item.gu.mortal.path.earth.PetrifyBehavior",
            ROOT + "item.gu.mortal.path.transformation.ZombieBehavior",
            ROOT + "item.gu.mortal.path.water.ShieldBehavior");
    private static final DescribedPredicate<JavaClass> BEHAVIOR_LOOKUPS = DescribedPredicate.describe(
            "are the path behaviors looked up by class", c -> BEHAVIOR_LOOKUP_CLASSES.contains(c.getName().split("\\$")[0]));
    private static final DescribedPredicate<JavaFieldAccess> VITAL_COMPONENT = DescribedPredicate.describe(
            "a Vital Gu component", access -> access.getTargetOwner().getName().equals(DATA_COMPONENTS)
                    && access.getTarget().getName().startsWith("VITAL_"));

    @ArchTest
    static final ArchRule gameplayStaysBelowTheLayersAboveIt = staysBelow("gameplay");
    @ArchTest
    static final ArchRule itemStaysBelowCommandsAndTheVault = staysBelow("item");
    @ArchTest
    static final ArchRule sharedItemsStayBelowMortalGu = noClasses()
            .that().haveFullyQualifiedName(ROOT + "item.GuItem").or().resideInAPackage(ROOT + "item.material..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + "item.gu..")
            .because("GuItem holds only what Gu and Gu material share; the Vital Gu and rank pacing are mortal Gu's");
    @ArchTest
    static final ArchRule onlyVitalGuStateTouchesVitalComponents = noClasses()
            .that().doNotHaveFullyQualifiedName(VITAL_GU_STATE).and().doNotHaveFullyQualifiedName(NEXT_VITAL_GU_STATE)
            .and().doNotHaveFullyQualifiedName(DATA_COMPONENTS)
            .should().accessFieldWhere(VITAL_COMPONENT)
            .because("the Vital Gu binding is read and written only through VitalGuState");
    @ArchTest
    static final ArchRule guStackDataStaysBelowTheGuPackages = noClasses()
            .that().resideInAPackage(ROOT + "item.gu.stack..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "item.gu..").and(not(resideInAPackage(ROOT + "item.gu.stack.."))))
            .because("the stack records are what the Gu classes read and write on an item stack; the second-level "
                    + "slice puts every item.gu package together, so a call back up would close a cycle unseen");
    @ArchTest
    static final ArchRule mortalBehaviorsStayBelowThePaths = noClasses()
            .that().resideInAPackage(ROOT + "item.gu.mortal.behavior..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "item.gu.mortal.path..").and(not(BEHAVIOR_LOOKUPS)))
            .because("the path packages call the shared behaviors; the behaviors name a path class only to look "
                    + "up the Gu that carries it, and those lookups are the whole exception list");
    @ArchTest
    static final ArchRule nextGuFrameworkStaysApartFromTheOldOne = noClasses()
            .that().resideInAPackage(NEXT + "..").should().dependOnClassesThat().resideInAPackage(ROOT + "item.gu..")
            .because("the Gu rebuild grows beside the old framework and replaces it in one step; temporary");
    @ArchTest
    static final ArchRule oldGuFrameworkStaysApartFromTheNextOne = noClasses()
            .that().resideInAPackage(ROOT + "item.gu..").should().dependOnClassesThat().resideInAPackage(NEXT + "..")
            .because("the old framework keeps running untouched until the rebuild replaces it; temporary");
    @ArchTest
    static final ArchRule nextGuTagsSitAtTheBottom = nextGuDependsOnlyOn("tag..", "tag..");
    @ArchTest
    static final ArchRule nextGuStackRecordsSitOnTheTags = nextGuDependsOnlyOn("stack..", "stack..", "tag..");
    @ArchTest
    static final ArchRule nextGuFormBaseSitsOnTheStackRecords = nextGuDependsOnlyOn("form", "form", "stack..",
            "tag..");
    @ArchTest
    static final ArchRule nextGuRowsSitOnTheFormBase = nextGuDependsOnlyOn("row..", "row..", "form", "stack..",
            "tag..");
    @ArchTest
    static final ArchRule nextGuSupplySitsOnTheRows = nextGuDependsOnlyOn("supply..", "supply..", "row..", "form",
            "stack..", "tag..");
    @ArchTest
    static final ArchRule nextGuEnginesSitOnTheSupply = nextGuDependsOnlyOn("engine..", "engine..", "supply..",
            "row..", "form", "stack..", "tag..");
    @ArchTest
    static final ArchRule nextGuEnginesFormNoCycle = slices().matching(NEXT + ".engine.(*)..").should()
            .beFreeOfCycles()
            .because("an engine may call another engine, never one that calls it back");
    @ArchTest
    static final ArchRule nextGuSharedEffectsSitOnTheEngines = nextGuDependsOnlyOn("form.shared..", "form.shared..",
            "engine..", "supply..", "row..", "form", "stack..", "tag..");
    @ArchTest
    static final ArchRule nextGuCategoriesStayApart = slices().assignedFrom(NEXT_GU_CATEGORIES).should()
            .notDependOnEachOther()
            .because("a category reaches another Gu only through GuRow.of(ItemStack) and the shared pipelines")
            .allowEmptyShould(true);
    @ArchTest
    static final ArchRule nextGuFormsNeverReachTheHost = noClasses()
            .that().resideInAnyPackage(NEXT + ".form..", NEXT + ".wild..").should().dependOnClassesThat()
            .resideInAPackage(NEXT)
            .because("a form takes its Gu through GuRow.of(ItemStack), never through the host class");
    @ArchTest
    static final ArchRule nextGuHostNeverNamesACategory = noClasses()
            .that().resideInAPackage(NEXT).should().dependOnClassesThat(NEXT_GU_CATEGORY)
            .because("the host dispatches through the row's sub-form, never by naming a category class");
    @ArchTest
    static final ArchRule nextGuHostLeavesTheSharedEffectsToTheForms = noClasses()
            .that().resideInAPackage(NEXT).should().dependOnClassesThat().resideInAPackage(NEXT + ".form.shared..")
            .because("the host only dispatches; granting path effects is a form's work");
    @ArchTest
    static final ArchRule lifecycleStaysBelowIntegrations = staysBelow("lifecycle");
    @ArchTest
    static final ArchRule recipesStayBelowTheRestOfRefinement = noClasses()
            .that().resideInAPackage(ROOT + "refinement.recipe..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "refinement..").and(not(resideInAPackage(ROOT + "refinement.recipe.."))));
    @ArchTest
    static final ArchRule pressureCratersStayBelowTheRestOfTheAperture = noClasses()
            .that().resideInAPackage(ROOT + "gameplay.aperture.pressure..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "gameplay.aperture..")
                            .and(not(resideInAPackage(ROOT + "gameplay.aperture.pressure.."))))
            .because("the aperture calls down into the crater runtime; a call back up would close a cycle");
    @ArchTest
    static final ArchRule immortalApertureStateStaysBelowTheRestOfTheAperture = noClasses()
            .that().resideInAPackage(ROOT + "gameplay.immortalaperture.state..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "gameplay.immortalaperture..")
                            .and(not(resideInAPackage(ROOT + "gameplay.immortalaperture.state.."))))
            .because("features, the map pipeline, the panel and the assembly sit on the land's state; the state "
                    + "tells them through events");
    @ArchTest
    static final ArchRule immortalApertureMapPipelineStaysOnTheState = noClasses()
            .that().resideInAPackage(ROOT + "gameplay.immortalaperture.mappipeline..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "gameplay.immortalaperture..")
                            .and(not(resideInAnyPackage(ROOT + "gameplay.immortalaperture.mappipeline..",
                                    ROOT + "gameplay.immortalaperture.state.."))))
            .because("the map pipeline scans, caches and sends terrain for whoever the gate lets in; who may view "
                    + "and which creatures show come in from the assembly");
    @ArchTest
    static final ArchRule immortalAperturePlotStaysOnThePipelineAndState = noClasses()
            .that().resideInAPackage(ROOT + "gameplay.immortalaperture.plot..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "gameplay.immortalaperture..")
                            .and(not(resideInAnyPackage(ROOT + "gameplay.immortalaperture.plot..",
                                    ROOT + "gameplay.immortalaperture.mappipeline..",
                                    ROOT + "gameplay.immortalaperture.state.."))))
            .because("the siting rules are shared by the client map and the server checks, so they read only map "
                    + "tiles and the territory");
    @ArchTest
    static final ArchRule immortalAperturePackagesFormNoCycle = slices()
            .matching(ROOT + "gameplay.immortalaperture.(*)..").should().beFreeOfCycles()
            .because("the aperture's layers only call down; a call back up would close a cycle");
    @ArchTest
    static final ArchRule immortalApertureFeaturesStayBelowThePanel = noClasses()
            .that().resideInAnyPackage(IMMORTAL_APERTURE_FEATURES).should().dependOnClassesThat(
                    resideInAPackage(ROOT + "gameplay.immortalaperture.managementpanel..")
                            .or(resideInAPackage(ROOT + "gameplay.immortalaperture")))
            .because("the panel reads and drives the features; the assembly wires them, so neither is below them");
    @ArchTest
    static final ArchRule immortalAperturePanelStaysBelowTheAssembly = noClasses()
            .that().resideInAPackage(ROOT + "gameplay.immortalaperture.managementpanel..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + "gameplay.immortalaperture")
            .because("the assembly opens the panel and routes events into it");
    @ArchTest
    static final ArchRule immortalApertureScreensReadNoServerRuntime = noClasses()
            .that().resideInAPackage(ROOT + "client.screen.immortalaperture..").should().dependOnClassesThat(
                    IMMORTAL_APERTURE_SERVER_RUNTIME)
            .because("the screens read the panel protocol and the shared rules, never the server workers");
    @ArchTest
    static final ArchRule immortalApertureMapRenderStaysPure = noClasses()
            .that().resideInAPackage(ROOT + "client.screen.immortalaperture.map.render..").should().dependOnClassesThat(
                    resideInAPackage(ROOT + "client.screen.immortalaperture..")
                            .and(not(resideInAPackage(ROOT + "client.screen.immortalaperture.map.render.."))))
            .because("the map art is drawn from tiles and a camera alone, so the page and the panel can change "
                    + "around it");
    @ArchTest
    static final ArchRule topLevelPackagesFormNoCycle = slices().matching(ROOT + "(*)..")
            .should().beFreeOfCycles()
            .ignoreDependency(REGISTRATION_HUB, DescribedPredicate.alwaysTrue())
            .ignoreDependency(DescribedPredicate.alwaysTrue(), REGISTRATION_HUB)
            .as("top-level packages form no cycle")
            .because("registry and the root package classes are the registration hubs and are left out; a lower layer "
                    + "tells a higher one through ModEvents.post");
    @ArchTest
    static final ArchRule secondLevelPackagesFormNoCycle = slices().assignedFrom(SECOND_LEVEL_PACKAGES)
            .should().beFreeOfCycles()
            .because("registry and the root package classes are the registration hubs and gameplay.data is the "
                    + "facade over every record, so each is left out; gameplay.path.strength sits above the "
                    + "attribute, aperture and body packages that the base path package sits below");
    @ArchTest
    static final ArchRule commonCodeNeverReachesClientClasses = noClasses().that(not(CLIENT_ONLY).as("are common"))
            .should().dependOnClassesThat(CLIENT_ONLY)
            .because("a dedicated server must load every common class without client classes");
    @ArchTest
    static final ArchRule clientSubscribersListenOnTheClientOnly = classes()
            .that().resideInAPackage(ROOT + "client..").and().areAnnotatedWith(EventBusSubscriber.class)
            .should().beAnnotatedWith(DescribedPredicate.describe("@EventBusSubscriber(value = Dist.CLIENT)",
                    ArchitectureTest::listensOnTheClientOnly))
            .because("the default subscribes on a dedicated server too, which then loads client classes");
    @ArchTest
    static final ArchRule onlyClientClassesReachGameClientCode = noClasses()
            .that(not(CLIENT_ONLY).and(not(RUN_DATA_ONLY)).as("are common")).should().dependOnClassesThat()
            .resideInAnyPackage("net.minecraft.client..", "com.mojang.blaze3d..", "net.neoforged.neoforge.client..",
                    "com.lowdragmc.photon.client..");
    @ArchTest
    static final ArchRule onlyMixinsReachMixins = noClasses().that().resideOutsideOfPackage(ROOT + "mixin..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + "mixin..");

    private static ArchRule staysBelow(String layer) {
        return noClasses().that().resideInAPackage(ROOT + layer + "..").should().dependOnClassesThat()
                .resideInAnyPackage(LAYERS_ABOVE.get(layer).stream().map(above -> ROOT + above + "..")
                        .toArray(String[]::new));
    }

    private static ArchRule nextGuDependsOnlyOn(String layer, String... allowed) {
        return noClasses().that().resideInAPackage(NEXT + "." + layer).should().dependOnClassesThat(
                        resideInAPackage(NEXT + "..").and(not(resideInAnyPackage(Arrays.stream(allowed)
                                .map(below -> NEXT + "." + below).toArray(String[]::new)))))
                .because("the rebuilt Gu packages call only down: tag, stack, the form base, rows, supply, the "
                        + "engines, then the shared effects");
    }

    /** 新框架分类包名（{@code form.<分类>} 或 {@code wild}），不是分类包为空串。 */
    private static String getNextGuCategory(String packageName) {
        String wild = NEXT + ".wild";
        if (packageName.equals(wild) || packageName.startsWith(wild + ".")) return "wild";

        String form = NEXT + ".form.";
        if (!packageName.startsWith(form)) return "";
        String category = packageName.substring(form.length()).split("\\.")[0];
        return category.equals("shared") ? "" : category;
    }

    private static boolean listensOnTheClientOnly(JavaAnnotation<?> annotation) {
        return annotation.getRawType().isEquivalentTo(EventBusSubscriber.class)
                && annotation.get("value").orElse(null) instanceof JavaEnumConstant[] sides
                && sides.length == 1 && sides[0].name().equals(Dist.CLIENT.name());
    }

    /** 只导入主输出：pureTest 类路径还带同包的 gametest 与 pureTest 类。 */
    static final class MainOutputOnly implements ImportOption {

        @Override
        public boolean includes(Location location) {
            return location.contains("/classes/java/main/");
        }
    }

    private static List<String> readClientMixins() {
        try (InputStream input = Objects.requireNonNull(ArchitectureTest.class.getResourceAsStream(
                "/guzhenren.mixins.json"), "guzhenren.mixins.json is missing");
             Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            JsonObject config = JsonParser.parseReader(reader).getAsJsonObject();
            String mixinPackage = config.get("package").getAsString();
            return config.getAsJsonArray("client").asList().stream().map(JsonElement::getAsString)
                    .map(name -> mixinPackage + "." + name).toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
